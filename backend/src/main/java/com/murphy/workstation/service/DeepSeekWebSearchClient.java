package com.murphy.workstation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.murphy.workstation.entity.LlmProvider;
import com.murphy.workstation.security.LlmKeyCipher;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * DeepSeek 官方 Search API 客户端（联网检索统一复用已配置的 DeepSeek provider 的 API Key）。
 *
 * <p>Provider 选择：复用 {@link LlmService#listEnabledInCallOrder()} 的排序（默认优先，
 * 其后 sort_order, id），取第一个 host 属于 DeepSeek 官方域（{@code deepseek.com} 或其子域）
 * 且 API Key 可解密的已启用 provider。因此：</p>
 * <ul>
 *   <li>没有已启用的 DeepSeek provider（例如只配置了 Qwen）→ 检索不可用，researchStatus=FAILED，主推演继续；</li>
 *   <li>API Key 解密失败 → 视为不可用；不会回退到 Qwen 的 Key。</li>
 * </ul>
 *
 * <p>Search URL：baseUrl 以 {@code /v1} 结尾 → {@code ${base}/tools/search}，
 * 否则 → {@code ${base}/v1/tools/search}（先去掉尾部斜杠）。</p>
 *
 * <p>请求：{@code POST} JSON {@code {"query":"…","count":N,"need_content":true,"ori_question":"…"(可选)}}，
 * Authorization: Bearer 同一个 DeepSeek API Key。响应 {@code results[]} 取
 * title / url / content（为空依次回退 summary、snippet）/ date / site_name。</p>
 *
 * <p>重试与超时：单次调用 20s 上限，并受调用方总预算约束；HTTP 408 / 429 / 5xx 或网络超时最多重试一次，
 * 其它 4xx 不重试；失败返回 null。API Key 只在内存中解密使用，不写日志、不入库、不经接口返回；
 * 不记录查询词与搜索响应正文。</p>
 */
@Component
public class DeepSeekWebSearchClient implements WebSearchClient {

    private static final int MAX_RESPONSE_BYTES = 4 * 1024 * 1024;
    private static final int MAX_ATTEMPT_TIMEOUT_MILLIS = 20000;
    private static final long MIN_ATTEMPT_MILLIS = 1000L;
    private static final String DEEPSEEK_DOMAIN = "deepseek.com";

    private final LlmService llmService;
    private final LlmKeyCipher cipher;
    private final ObjectMapper objectMapper;

    public DeepSeekWebSearchClient(LlmService llmService, LlmKeyCipher cipher,
                                   ObjectMapper objectMapper) {
        this.llmService = llmService;
        this.cipher = cipher;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean isConfigured() {
        return currentTarget() != null;
    }

    @Override
    public List<SearchHit> search(String query, int maxResults, long timeoutMillis, String oriQuestion) {
        if (query == null || query.trim().isEmpty()) {
            return null;
        }
        DeepSeekTarget target = currentTarget();
        if (target == null) {
            return null;
        }
        long deadline = System.currentTimeMillis() + Math.max(timeoutMillis, MIN_ATTEMPT_MILLIS);
        for (int attempt = 0; attempt < 2; attempt++) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining < MIN_ATTEMPT_MILLIS) {
                return null;
            }
            int attemptTimeout = (int) Math.min(remaining, MAX_ATTEMPT_TIMEOUT_MILLIS);
            try {
                return doSearch(target, query, maxResults, oriQuestion, attemptTimeout);
            } catch (SearchHttpException e) {
                // 仅 408 / 429 / 5xx 可重试一次；其它 4xx 直接失败
                if (!isRetryableStatus(e.getStatus()) || attempt == 1) {
                    return null;
                }
            } catch (ParseFailure e) {
                return null;
            } catch (IOException e) {
                // 网络错误 / 超时：总预算内重试一次
                if (attempt == 1) {
                    return null;
                }
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * 当前可用的 DeepSeek 检索目标：按启用 provider 的调用顺序取第一个
     * DeepSeek 官方域且可解密的 provider。
     */
    private DeepSeekTarget currentTarget() {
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
            if (!isDeepSeekBaseUrl(provider.getBaseUrl())) {
                continue;
            }
            try {
                String apiKey = cipher.decrypt(provider.getApiKeyCipher());
                if (apiKey == null || apiKey.isEmpty()) {
                    continue;
                }
                return new DeepSeekTarget(provider, apiKey);
            } catch (RuntimeException e) {
                // 解密失败：视为不可用；不记录密文、密钥或异常信息
            }
        }
        return null;
    }

    /** host 为 deepseek.com 或其子域（如 api.deepseek.com、platform.deepseek.com）。 */
    static boolean isDeepSeekBaseUrl(String baseUrl) {
        if (baseUrl == null) {
            return false;
        }
        try {
            String host = new URI(baseUrl.trim()).getHost();
            if (host == null) {
                return false;
            }
            host = host.toLowerCase(Locale.ROOT);
            return DEEPSEEK_DOMAIN.equals(host) || host.endsWith("." + DEEPSEEK_DOMAIN);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Search URL 构造：去掉尾部斜杠；以 {@code /v1} 结尾 → {@code ${base}/tools/search}，
     * 否则 → {@code ${base}/v1/tools/search}。
     */
    static String searchUrl(String baseUrl) {
        String base = baseUrl == null ? "" : baseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.endsWith("/v1")) {
            return base + "/tools/search";
        }
        return base + "/v1/tools/search";
    }

    /** 408 / 429 / 5xx 可重试；其它状态不重试。 */
    static boolean isRetryableStatus(int status) {
        return status == 408 || status == 429 || status >= 500;
    }

    private List<SearchHit> doSearch(DeepSeekTarget target, String query, int maxResults,
                                     String oriQuestion, int timeoutMillis) throws IOException {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("query", query);
        body.put("count", Math.max(1, maxResults));
        body.put("need_content", true);
        if (oriQuestion != null && !oriQuestion.trim().isEmpty()) {
            body.put("ori_question", oriQuestion);
        }
        byte[] payload = objectMapper.writeValueAsBytes(body);

        String endpoint = searchUrl(target.provider.getBaseUrl());
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(Math.min(timeoutMillis, 10000));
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
                throw new SearchHttpException(status);
            }
            byte[] response = readLimited(connection.getInputStream());
            if (response == null || response.length == 0) {
                throw new ParseFailure();
            }
            JsonNode root;
            try {
                root = objectMapper.readTree(response);
            } catch (Exception e) {
                throw new ParseFailure();
            }
            if (root == null || !root.isObject()) {
                throw new ParseFailure();
            }
            List<SearchHit> hits = new ArrayList<>();
            JsonNode results = root.get("results");
            if (results != null && results.isArray()) {
                for (JsonNode item : results) {
                    if (item == null || !item.isObject()) {
                        continue;
                    }
                    String title = textOf(item, "title");
                    String url = textOf(item, "url");
                    String content = textOf(item, "content");
                    if (content == null || content.isEmpty()) {
                        content = textOf(item, "summary");
                    }
                    if (content == null || content.isEmpty()) {
                        content = textOf(item, "snippet");
                    }
                    String date = textOf(item, "date");
                    String siteName = textOf(item, "site_name");
                    hits.add(new SearchHit(title, url, content, date, siteName));
                }
            }
            return hits;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String textOf(JsonNode parent, String field) {
        JsonNode node = parent.get(field);
        if (node == null || node.isNull() || !node.isTextual()) {
            return null;
        }
        return node.asText();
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

    private static final class DeepSeekTarget {
        private final LlmProvider provider;
        private final String apiKey;

        private DeepSeekTarget(LlmProvider provider, String apiKey) {
            this.provider = provider;
            this.apiKey = apiKey;
        }
    }

    /** 非 2xx HTTP 状态。 */
    private static final class SearchHttpException extends IOException {
        private final int status;

        private SearchHttpException(int status) {
            super("HTTP " + status);
            this.status = status;
        }

        private int getStatus() {
            return status;
        }
    }

    /** 2xx 但响应无法解析为 JSON 对象。 */
    private static final class ParseFailure extends RuntimeException {
        private ParseFailure() {
            super("search response parse failure");
        }
    }
}
