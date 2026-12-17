package com.murphy.workstation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.murphy.workstation.entity.LlmProvider;
import com.murphy.workstation.security.LlmKeyCipher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * PDF 整份交给 Qwen PDF 理解模型解析（不复用本地 OCR；扫描件也能读）。
 *
 * <p>Provider 选择：按 {@link LlmService#listEnabledInCallOrder()} 的顺序取第一个 host 属于
 * Qwen（百炼）域（aliyuncs / maas）且 API Key 可解密的已启用 provider；复用其 baseUrl 与
 * 解密后的 Key，POST {@code {baseUrl}/chat/completions}。默认依次尝试
 * {@code qwen3.8-flash → qwen3.8-max → qwen4-max}，第一个成功即用；均失败/不可用返回 null，
 * 由调用方回退到 PDFBox 文本层（仍为空则 ATTACHMENT_INVALID）。</p>
 *
 * <p>请求：单条 user message，content 数组含一个 {@code type=file} 的 PDF（
 * {@code file_data = "data:application/pdf;base64,..."} 与 filename）和一个 {@code type=text}
 * 的提取指令；max_tokens=4000，temperature=0。PDF 字节只在内存中编码为 base64 传输，不落盘；
 * filename 只放进请求体，不写日志、不入库。API Key 仅在内存中解密使用，不写日志、不经接口返回。</p>
 *
 * <p>超时：单次模型调用受 {@code attemptTimeoutSeconds}（默认 120s）约束，connect 超时 10s；
 * 整次附件解析的 PDF 模型总预算由调用方传入的 deadline 限制（默认 300s，见
 * {@code app.attachment.pdf.total-budget-seconds}）。超时/失败自动尝试下一个模型。</p>
 */
@Service
public class QwenPdfExtractor {

    private static final Logger log = LoggerFactory.getLogger(QwenPdfExtractor.class);

    private static final int MAX_RESPONSE_BYTES = 8 * 1024 * 1024;
    private static final int CONNECT_TIMEOUT_MILLIS = 10_000;
    private static final int MAX_TOKENS = 4000;
    private static final long MIN_ATTEMPT_MILLIS = 5_000L;
    private static final List<String> DEFAULT_MODELS =
            Arrays.asList("qwen3.8-flash", "qwen3.8-max", "qwen4-max");

    private static final String EXTRACT_INSTRUCTION =
            "请按原文顺序完整提取这份 PDF 中的所有文字，保留标题、段落、列表、时间与经历等信息；"
                    + "不要总结、不要解释、不要改写，只输出提取到的文字内容，不要使用 Markdown 代码块。";

    private final LlmService llmService;
    private final LlmKeyCipher cipher;
    private final ObjectMapper objectMapper;
    private final List<String> models;
    private final int attemptTimeoutSeconds;

    public QwenPdfExtractor(
            LlmService llmService,
            LlmKeyCipher cipher,
            ObjectMapper objectMapper,
            @Value("${app.attachment.pdf.models:qwen3.8-flash,qwen3.8-max,qwen4-max}") String models,
            @Value("${app.attachment.pdf.attempt-timeout-seconds:120}") int attemptTimeoutSeconds) {
        this.llmService = llmService;
        this.cipher = cipher;
        this.objectMapper = objectMapper;
        this.models = parseModels(models);
        this.attemptTimeoutSeconds = attemptTimeoutSeconds > 0 ? attemptTimeoutSeconds : 120;
    }

    /**
     * 用 Qwen PDF 理解模型解析整份 PDF。
     *
     * @param pdfBytes       PDF 原始字节（仅内存）
     * @param fileName       原始文件名（仅放进请求体，不写日志/不落库）
     * @param deadlineMillis 本次请求 PDF 模型解析的总截止时间（epoch millis；含所有模型尝试）
     * @return 提取的文本；Qwen 不可用 / 全部模型失败 / 返回空文本时返回 null（调用方回退 PDFBox）
     */
    public String extract(byte[] pdfBytes, String fileName, long deadlineMillis) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            return null;
        }
        if (deadlineMillis <= System.currentTimeMillis()) {
            return null;
        }
        QwenTarget target = currentQwenTarget();
        if (target == null) {
            // 没有可用的 Qwen provider（Qwen-only 场景才会命中；仅有 DeepSeek provider 时无 PDF 模型可用）
            return null;
        }

        String dataUrl = "data:application/pdf;base64," + Base64.getEncoder().encodeToString(pdfBytes);
        String safeFileName = sanitizeFileName(fileName);

        for (String model : models) {
            long remaining = deadlineMillis - System.currentTimeMillis();
            if (remaining < MIN_ATTEMPT_MILLIS) {
                return null;
            }
            int timeoutMillis = (int) Math.min(remaining, attemptTimeoutSeconds * 1000L);
            try {
                String text = call(target, model, dataUrl, safeFileName, timeoutMillis);
                if (text != null && !text.trim().isEmpty()) {
                    // 只记录模型名与字符数，不记录文件名、PDF 内容或 Key
                    log.info("PDF 已由 Qwen 模型解析: model={}, chars={}", model, text.trim().length());
                    return text;
                }
            } catch (Exception e) {
                // 单个模型失败（超时 / HTTP / 解析）→ 尝试下一个模型；不记录文件名、PDF 内容或 Key
                log.debug("PDF 模型解析失败: model={}, type={}", model, e.getClass().getSimpleName());
            }
        }
        return null;
    }

    /** 当前可用的 Qwen provider：启用顺序中第一个 host 为 aliyuncs/maas 且 Key 可解密的。 */
    private QwenTarget currentQwenTarget() {
        List<LlmProvider> providers;
        try {
            providers = llmService.listEnabledInCallOrder();
        } catch (RuntimeException e) {
            return null;
        }
        if (providers == null) {
            return null;
        }
        for (LlmProvider provider : providers) {
            if (!isQwenBaseUrl(provider.getBaseUrl())) {
                continue;
            }
            try {
                String apiKey = cipher.decrypt(provider.getApiKeyCipher());
                if (apiKey == null || apiKey.isEmpty()) {
                    continue;
                }
                return new QwenTarget(provider, apiKey);
            } catch (RuntimeException e) {
                // 解密失败：跳过，不记录；继续看下一个 Qwen provider
            }
        }
        return null;
    }

    /** host 属于 Qwen/百炼（aliyuncs 域名或 maas 端点）。 */
    static boolean isQwenBaseUrl(String baseUrl) {
        if (baseUrl == null) {
            return false;
        }
        try {
            String host = new URI(baseUrl.trim()).getHost();
            if (host == null) {
                return false;
            }
            host = host.toLowerCase(Locale.ROOT);
            // 域名后缀必须带点边界，避免 notaliyuncs.com 之类的伪装域
            return host.equals("aliyuncs.com") || host.endsWith(".aliyuncs.com")
                    || host.equals("aliyuncs.com.cn") || host.endsWith(".aliyuncs.com.cn")
                    || host.contains("maas");
        } catch (Exception e) {
            return false;
        }
    }

    private String call(QwenTarget target, String model, String dataUrl, String fileName,
                        int timeoutMillis) throws IOException {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", model);
        root.put("temperature", 0);
        root.put("max_tokens", MAX_TOKENS);
        root.put("stream", false);
        ArrayNode messages = root.putArray("messages");
        ObjectNode message = messages.addObject();
        message.put("role", "user");
        ArrayNode content = message.putArray("content");
        ObjectNode filePart = content.addObject();
        filePart.put("type", "file");
        ObjectNode file = filePart.putObject("file");
        file.put("file_data", dataUrl);
        file.put("filename", fileName);
        ObjectNode textPart = content.addObject();
        textPart.put("type", "text");
        textPart.put("text", EXTRACT_INSTRUCTION);
        byte[] payload = objectMapper.writeValueAsBytes(root);

        String endpoint = target.provider.getBaseUrl() == null ? ""
                : target.provider.getBaseUrl().trim();
        while (endpoint.endsWith("/")) {
            endpoint = endpoint.substring(0, endpoint.length() - 1);
        }
        endpoint = endpoint + "/chat/completions";

        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(Math.min(CONNECT_TIMEOUT_MILLIS, timeoutMillis));
            connection.setReadTimeout(timeoutMillis);
            connection.setDoOutput(true);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + target.apiKey);
            connection.setFixedLengthStreamingMode(payload.length);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(payload);
            }
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                consumeQuietly(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
                throw new IOException("HTTP " + status);
            }
            byte[] response = readLimited(connection.getInputStream());
            if (response == null || response.length == 0) {
                return null;
            }
            JsonNode responseRoot;
            try {
                responseRoot = objectMapper.readTree(response);
            } catch (Exception e) {
                return null;
            }
            JsonNode contentNode = responseRoot.path("choices").path(0).path("message").get("content");
            return extractContent(contentNode);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** choices[0].message.content 兼容字符串与内容分片数组。 */
    private static String extractContent(JsonNode contentNode) {
        if (contentNode == null || contentNode.isNull() || contentNode.isMissingNode()) {
            return null;
        }
        if (contentNode.isTextual()) {
            return contentNode.asText();
        }
        if (contentNode.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode item : contentNode) {
                if (item == null) {
                    continue;
                }
                if (item.isTextual()) {
                    sb.append(item.asText());
                    continue;
                }
                JsonNode textNode = item.get("text");
                if (textNode != null && textNode.isTextual()) {
                    sb.append(textNode.asText());
                    continue;
                }
                JsonNode nested = item.get("content");
                if (nested != null && nested.isTextual()) {
                    sb.append(nested.asText());
                }
            }
            return sb.toString();
        }
        return null;
    }

    /** 清理文件名供请求体使用：去掉路径、控制字符并限长；不写日志、不落库。 */
    static String sanitizeFileName(String fileName) {
        String name = fileName == null ? "" : fileName.trim();
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\r\\n\\t\\u0000-\\u001F\\u007F]", "").trim();
        if (name.isEmpty()) {
            name = "attachment.pdf";
        }
        if (name.length() > 120) {
            name = name.substring(name.length() - 120);
        }
        return name;
    }

    private static List<String> parseModels(String value) {
        List<String> list = new ArrayList<>();
        if (value != null) {
            for (String part : value.split(",")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty() && !list.contains(trimmed)) {
                    list.add(trimmed);
                }
            }
        }
        if (list.isEmpty()) {
            list.addAll(DEFAULT_MODELS);
        }
        return list;
    }

    private static byte[] readLimited(InputStream in) throws IOException {
        if (in == null) {
            return null;
        }
        try (InputStream input = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            int n;
            while ((n = input.read(buffer)) > 0) {
                total += n;
                if (total > MAX_RESPONSE_BYTES) {
                    throw new IOException("响应过大");
                }
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        }
    }

    private static void consumeQuietly(InputStream in) {
        if (in == null) {
            return;
        }
        try (InputStream input = in) {
            byte[] buffer = new byte[2048];
            int total = 0;
            int n;
            while ((n = input.read(buffer)) > 0) {
                total += n;
                if (total > MAX_RESPONSE_BYTES) {
                    break;
                }
            }
        } catch (IOException ignored) {
            // 丢弃上游错误响应体
        }
    }

    private static final class QwenTarget {
        private final LlmProvider provider;
        private final String apiKey;

        private QwenTarget(LlmProvider provider, String apiKey) {
            this.provider = provider;
            this.apiKey = apiKey;
        }
    }
}
