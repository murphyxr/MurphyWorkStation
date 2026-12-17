package com.murphy.workstation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.entity.LlmProvider;
import com.murphy.workstation.mapper.LlmProviderMapper;
import com.murphy.workstation.security.LlmKeyCipher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 大模型调用（MWS-SPEC-003 §4.4 OpenAI 兼容协议）。
 *
 * <p>Provider 调用顺序（FR-LIFE-033）：启用的默认配置优先，其后按 {@code sort_order, id} 升序；
 * 单个 provider 超时 / HTTP 错误 / 无法解析响应时自动尝试下一个；全部失败返回
 * {@code 502 LLM_UPSTREAM_ERROR}，没有启用配置返回 {@code 503 LLM_NOT_CONFIGURED}。</p>
 *
 * <p><b>安全</b>：Authorization 头、API Key、提示词正文与模型响应正文都不写日志；
 * 失败日志只记 provider 名称与错误类别。</p>
 */
@Service
public class LlmService {

    private static final Logger log = LoggerFactory.getLogger(LlmService.class);

    private static final int MAX_RESPONSE_BYTES = 4 * 1024 * 1024;
    private static final int MAX_CONNECT_TIMEOUT_MILLIS = 10000;

    private final LlmProviderMapper providerMapper;
    private final LlmKeyCipher cipher;
    private final ObjectMapper objectMapper;

    public LlmService(LlmProviderMapper providerMapper, LlmKeyCipher cipher, ObjectMapper objectMapper) {
        this.providerMapper = providerMapper;
        this.cipher = cipher;
        this.objectMapper = objectMapper;
    }

    /**
     * 启用的 provider，调用顺序：默认优先，其后 sort_order ASC、id ASC。
     */
    public List<LlmProvider> listEnabledInCallOrder() {
        return providerMapper.selectList(Wrappers.<LlmProvider>lambdaQuery()
                .eq(LlmProvider::getEnabled, 1)
                .orderByDesc(LlmProvider::getIsDefault)
                .orderByAsc(LlmProvider::getSortOrder)
                .orderByAsc(LlmProvider::getId));
    }

    public boolean hasEnabledProvider() {
        Long count = providerMapper.selectCount(Wrappers.<LlmProvider>lambdaQuery()
                .eq(LlmProvider::getEnabled, 1));
        return count != null && count > 0;
    }

    /**
     * 单 provider 调用（不抛业务异常；失败以 {@link ChatResult} 返回，便于回退与测试连接）。
     */
    public ChatResult callProvider(LlmProvider provider, List<ChatMessage> messages,
                                   double temperature, int maxTokens, int timeoutSeconds) {
        long start = System.currentTimeMillis();

        String apiKey;
        try {
            apiKey = cipher.decrypt(provider.getApiKeyCipher());
        } catch (RuntimeException e) {
            return ChatResult.failure("API Key 无法解密，请重新填写", 0L);
        }

        HttpURLConnection connection = null;
        try {
            String endpoint = provider.getBaseUrl() == null ? "" : provider.getBaseUrl().trim();
            while (endpoint.endsWith("/")) {
                endpoint = endpoint.substring(0, endpoint.length() - 1);
            }
            endpoint = endpoint + "/chat/completions";
            URL url = new URL(endpoint);

            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(Math.min(Math.max(timeoutSeconds, 1), 10) * 1000);
            connection.setReadTimeout(Math.max(timeoutSeconds, 1) * 1000);
            connection.setDoOutput(true);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + apiKey);

            byte[] body = buildRequestBody(provider, messages, temperature, maxTokens);
            connection.setFixedLengthStreamingMode(body.length);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body);
            }

            int status = connection.getResponseCode();
            long latency = System.currentTimeMillis() - start;
            if (status < 200 || status >= 300) {
                consumeQuietly(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
                return ChatResult.failure("上游返回 HTTP " + status, latency);
            }

            byte[] responseBytes = readLimited(connection.getInputStream());
            if (responseBytes == null || responseBytes.length == 0) {
                return ChatResult.failure("响应为空", System.currentTimeMillis() - start);
            }
            JsonNode root;
            try {
                root = objectMapper.readTree(responseBytes);
            } catch (Exception e) {
                return ChatResult.failure("响应格式不正确", System.currentTimeMillis() - start);
            }
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (!contentNode.isTextual()) {
                return ChatResult.failure("响应格式不正确", System.currentTimeMillis() - start);
            }
            return ChatResult.success(contentNode.asText(""), System.currentTimeMillis() - start);
        } catch (SocketTimeoutException e) {
            return ChatResult.failure("连接超时", System.currentTimeMillis() - start);
        } catch (UnknownHostException | ConnectException e) {
            return ChatResult.failure("无法连接到服务", System.currentTimeMillis() - start);
        } catch (IOException e) {
            return ChatResult.failure("网络错误", System.currentTimeMillis() - start);
        } catch (RuntimeException e) {
            return ChatResult.failure("调用失败", System.currentTimeMillis() - start);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * 按回退链调用：首个成功的 provider 即返回；全部失败抛 {@code 502 LLM_UPSTREAM_ERROR}，
     * 无启用配置抛 {@code 503 LLM_NOT_CONFIGURED}。
     *
     * @param timeoutCapSeconds 可选超时上限（场景分析 / 检索规划为 20s），null 表示使用 provider 配置
     */
    public ChatOutcome chatWithFallback(List<ChatMessage> messages, double temperature,
                                        int maxTokens, Integer timeoutCapSeconds) {
        List<LlmProvider> providers = listEnabledInCallOrder();
        if (providers.isEmpty()) {
            throw new BizException(503, "尚未配置可用的大模型", ErrorCode.LLM_NOT_CONFIGURED);
        }
        // timeoutCapSeconds 为整条回退链的总预算（场景分析 / 检索规划 ≤20s），不是单个 provider 的超时
        long deadline = timeoutCapSeconds == null ? Long.MAX_VALUE
                : System.currentTimeMillis() + timeoutCapSeconds * 1000L;
        for (LlmProvider provider : providers) {
            int providerTimeout = provider.getTimeoutSeconds() == null ? 90 : provider.getTimeoutSeconds();
            int timeout = providerTimeout;
            if (timeoutCapSeconds != null) {
                long remainingSeconds = (deadline - System.currentTimeMillis()) / 1000L;
                if (remainingSeconds < 1) {
                    break;
                }
                timeout = (int) Math.min(providerTimeout, remainingSeconds);
            }
            ChatResult result = callProvider(provider, messages, temperature, maxTokens, timeout);
            if (result.isSuccess()) {
                return new ChatOutcome(provider, result.getContent());
            }
            // 只记录 provider 名称与错误类别，不记录密钥、提示词或响应正文
            log.warn("大模型调用失败: provider={}, reason={}", provider.getName(), result.getErrorMessage());
        }
        throw new BizException(502, "大模型服务暂时不可用", ErrorCode.LLM_UPSTREAM_ERROR);
    }

    private byte[] buildRequestBody(LlmProvider provider, List<ChatMessage> messages,
                                    double temperature, int maxTokens) throws IOException {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", provider.getModel());
        root.put("temperature", temperature);
        root.put("max_tokens", maxTokens);
        ArrayNode array = root.putArray("messages");
        for (ChatMessage message : messages) {
            ObjectNode item = array.addObject();
            item.put("role", message.getRole());
            item.put("content", message.getContent());
        }
        return objectMapper.writeValueAsBytes(root);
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

    /** 一条对话消息。 */
    public static final class ChatMessage {
        private final String role;
        private final String content;

        public ChatMessage(String role, String content) {
            this.role = role;
            this.content = content == null ? "" : content;
        }

        public String getRole() {
            return role;
        }

        public String getContent() {
            return content;
        }
    }

    /** 单次 provider 调用的结果。 */
    public static final class ChatResult {
        private final boolean success;
        private final String content;
        private final String errorMessage;
        private final long latencyMs;

        private ChatResult(boolean success, String content, String errorMessage, long latencyMs) {
            this.success = success;
            this.content = content;
            this.errorMessage = errorMessage;
            this.latencyMs = latencyMs;
        }

        public static ChatResult success(String content, long latencyMs) {
            return new ChatResult(true, content, null, latencyMs);
        }

        public static ChatResult failure(String errorMessage, long latencyMs) {
            return new ChatResult(false, null, errorMessage, latencyMs);
        }

        public boolean isSuccess() {
            return success;
        }

        public String getContent() {
            return content;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public long getLatencyMs() {
            return latencyMs;
        }
    }

    /** 回退链成功的结果（携带实际使用的 provider）。 */
    public static final class ChatOutcome {
        private final LlmProvider provider;
        private final String content;

        public ChatOutcome(LlmProvider provider, String content) {
            this.provider = provider;
            this.content = content;
        }

        public LlmProvider getProvider() {
            return provider;
        }

        public String getContent() {
            return content;
        }
    }
}
