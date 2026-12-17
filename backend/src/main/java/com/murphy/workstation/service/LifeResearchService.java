package com.murphy.workstation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.murphy.workstation.entity.LifeExploration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 联网检索编排（FR-RESEARCH-001~007）。
 *
 * <p>流程：{@code life-research-v1} 生成 3–5 条查询（失败时用关注领域/选项/年份兜底）→
 * 逐条调用搜索服务（每条取前 3 条）→ URL 去重、过滤非 http/https、总量 ≤ maxResults →
 * 生成内存中的证据源（含摘录）。查询词会去除邮箱/长数字等身份信息，且<b>从不</b>携带补充材料原文；
 * 检索失败只把 {@code researchStatus} 置为 FAILED，不阻断主推演。</p>
 *
 * <p>隐私：不记录查询词、搜索响应正文、检索摘录；{@code research_json} 只保存来源元信息，不含摘录。</p>
 */
@Service
public class LifeResearchService {

    private static final Logger log = LoggerFactory.getLogger(LifeResearchService.class);

    public static final String RESEARCH_PROVIDER_DEEPSEEK = "DEEPSEEK";

    private static final long RESEARCH_BUDGET_MILLIS = 60_000L;
    private static final int MAX_EXCERPT_CHARS = 400;
    private static final int MAX_QUERY_CHARS = 40;
    private static final int QUERIES_MIN = 3;
    private static final int QUERIES_MAX = 5;
    private static final int HITS_PER_QUERY = 3;

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO_SECONDS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final java.util.regex.Pattern EMAIL_PATTERN =
            java.util.regex.Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final java.util.regex.Pattern LONG_DIGITS_PATTERN =
            java.util.regex.Pattern.compile("\\d{7,}");
    private static final java.util.regex.Pattern SCRIPT_STYLE_PATTERN =
            java.util.regex.Pattern.compile("(?is)<(script|style)[^>]*>.*?</\\1>");
    private static final java.util.regex.Pattern TAG_PATTERN =
            java.util.regex.Pattern.compile("<[^>]*>");

    private final LlmService llmService;
    private final PromptService promptService;
    private final WebSearchClient webSearchClient;
    private final ObjectMapper objectMapper;
    private final int maxResults;

    public LifeResearchService(LlmService llmService, PromptService promptService,
                               WebSearchClient webSearchClient, ObjectMapper objectMapper,
                               @Value("${app.research.max-results:8}") int maxResults) {
        this.llmService = llmService;
        this.promptService = promptService;
        this.webSearchClient = webSearchClient;
        this.objectMapper = objectMapper;
        this.maxResults = maxResults > 0 ? Math.min(maxResults, 20) : 8;
    }

    /**
     * 执行一次主推演前的联网检索。永不抛异常：失败返回 status=FAILED 的结果。
     */
    public ResearchOutcome research(LifeExploration exploration, List<String> options) {
        ResearchOutcome outcome = new ResearchOutcome();
        long deadline = System.currentTimeMillis() + RESEARCH_BUDGET_MILLIS;

        if (!webSearchClient.isConfigured()) {
            log.info("联网检索未配置凭据，降级为无检索生成");
            return outcome;
        }

        List<String> queries = null;
        try {
            queries = planQueries(exploration, options);
        } catch (Exception e) {
            // 规划失败（LLM 未配置/失败/输出不合法）→ 兜底查询，不阻断
            log.info("检索规划失败，使用兜底查询: type={}", e.getClass().getSimpleName());
        }
        if (queries == null || queries.size() < QUERIES_MIN || queries.size() > QUERIES_MAX) {
            queries = fallbackQueries(exploration.getFocus(), options);
        }
        outcome.queries = queries;

        List<WebSearchClient.SearchHit> collected = new ArrayList<>();
        boolean anySuccess = false;
        for (String query : queries) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining < 1000L) {
                break;
            }
            List<WebSearchClient.SearchHit> hits;
            try {
                hits = webSearchClient.search(query, HITS_PER_QUERY, remaining, exploration.getProblem());
            } catch (Exception e) {
                hits = null;
            }
            if (hits == null) {
                continue;
            }
            anySuccess = true;
            collected.addAll(hits);
        }
        if (!anySuccess) {
            outcome.status = LifeSupport.STATUS_FAILED;
            return outcome;
        }

        Set<String> seenUrls = new HashSet<>();
        List<ResearchSource> sources = new ArrayList<>();
        for (WebSearchClient.SearchHit hit : collected) {
            if (sources.size() >= maxResults) {
                break;
            }
            String url = normalizeUrl(hit.getUrl());
            if (url == null || !seenUrls.add(url)) {
                continue;
            }
            String title = sanitizeText(hit.getTitle(), 120);
            if (title.isEmpty()) {
                continue;
            }
            String excerpt = sanitizeText(hit.getContent(), MAX_EXCERPT_CHARS);
            String publisher = sanitizeText(hit.getSiteName(), 80);
            if (publisher.isEmpty()) {
                publisher = hostOf(url);
            }
            String publishedAt = normalizePublishedAt(hit.getPublishedDate());
            sources.add(new ResearchSource("S" + (sources.size() + 1), title, url,
                    publisher, publishedAt, excerpt));
        }

        if (sources.isEmpty()) {
            outcome.status = LifeSupport.STATUS_FAILED;
            return outcome;
        }

        outcome.status = LifeSupport.STATUS_SUCCEEDED;
        outcome.sources = sources;
        outcome.searchedAt = LocalDateTime.now(ZONE);
        outcome.researchJson = buildResearchJson(outcome);
        log.info("联网检索完成: queries={}, sources={}", queries.size(), sources.size());
        return outcome;
    }

    // ------------------------------------------------------------ 查询规划

    private List<String> planQueries(LifeExploration exploration, List<String> options) {
        LocalDate today = LocalDate.now(ZONE);
        String year = String.valueOf(today.getYear());
        String system = promptService.buildResearchSystem(year);
        String user = promptService.buildResearchUser(exploration.getProblem(),
                exploration.getBackground(), exploration.getFocus(), options,
                LifeSupport.horizonText(exploration.getHorizonValue(), exploration.getHorizonUnit()),
                today.toString());
        List<LlmService.ChatMessage> messages = new ArrayList<>();
        messages.add(new LlmService.ChatMessage("system", system));
        messages.add(new LlmService.ChatMessage("user", user));
        LlmService.ChatOutcome completion = llmService.chatWithFallback(messages, 0.2, 400, 20);
        JsonNode root = LifeOutputParser.extractJsonObject(completion.getContent());
        List<String> raw = LifeOutputParser.parseQueries(root);
        if (raw == null) {
            return null;
        }
        return normalizeQueries(raw);
    }

    /**
     * 查询词校验：去空、去身份信息、每条 ≤40 字、去重；数量必须 3–5，否则返回 null（走兜底）。
     */
    private List<String> normalizeQueries(List<String> raw) {
        List<String> out = new ArrayList<>();
        for (String item : raw) {
            String query = sanitizeQuery(item);
            if (query.isEmpty()) {
                continue;
            }
            boolean duplicate = false;
            for (String existing : out) {
                if (existing.equalsIgnoreCase(query)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                out.add(query);
            }
        }
        if (out.size() < QUERIES_MIN || out.size() > QUERIES_MAX) {
            return null;
        }
        return out;
    }

    List<String> fallbackQueries(String focus, List<String> options) {
        int year = LocalDate.now(ZONE).getYear();
        LinkedHashSet<String> set = new LinkedHashSet<>();
        addQuery(set, focus + " " + year + " 行业趋势");
        for (int i = 0; i < Math.min(2, options.size()); i++) {
            addQuery(set, options.get(i) + " " + year + " 前景");
        }
        if (set.size() < 2) {
            addQuery(set, focus + " " + year + " 政策");
        }
        List<String> out = new ArrayList<>(set);
        if (out.size() > 3) {
            return new ArrayList<>(out.subList(0, 3));
        }
        return out;
    }

    private void addQuery(Set<String> target, String raw) {
        String query = sanitizeQuery(raw);
        if (!query.isEmpty()) {
            target.add(query);
        }
    }

    /**
     * 查询词清洗：折叠空白、去除邮箱与 7 位以上连续数字（电话/证件号样式），截断到 40 字。
     */
    static String sanitizeQuery(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.replaceAll("[\\r\\n\\t]+", " ");
        value = EMAIL_PATTERN.matcher(value).replaceAll("");
        value = LONG_DIGITS_PATTERN.matcher(value).replaceAll("");
        value = value.replaceAll("\\s+", " ").trim();
        if (value.length() > MAX_QUERY_CHARS) {
            value = value.substring(0, MAX_QUERY_CHARS).trim();
        }
        return value;
    }

    // ------------------------------------------------------------ 来源处理

    static String normalizeUrl(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty() || value.length() > 2048) {
            return null;
        }
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            if (scheme == null) {
                return null;
            }
            scheme = scheme.toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                return null;
            }
            String host = uri.getHost();
            if (host == null || host.isEmpty()) {
                return null;
            }
            String path = uri.getPath() == null ? "" : uri.getPath();
            while (path.endsWith("/")) {
                path = path.substring(0, path.length() - 1);
            }
            String query = uri.getQuery();
            StringBuilder sb = new StringBuilder();
            sb.append(scheme).append("://").append(host.toLowerCase(Locale.ROOT)).append(path);
            if (query != null && !query.isEmpty()) {
                sb.append('?').append(query);
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    static String hostOf(String url) {
        try {
            String host = new URI(url).getHost();
            if (host == null) {
                return "";
            }
            host = host.toLowerCase(Locale.ROOT);
            if (host.startsWith("www.")) {
                host = host.substring(4);
            }
            return host;
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 剥离 HTML / script / style，折叠空白并截断（不可信数据）。
     */
    static String sanitizeText(String raw, int maxChars) {
        if (raw == null) {
            return "";
        }
        String value = raw;
        value = SCRIPT_STYLE_PATTERN.matcher(value).replaceAll(" ");
        value = TAG_PATTERN.matcher(value).replaceAll(" ");
        value = value.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'");
        value = value.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
        if (maxChars > 0 && value.length() > maxChars) {
            value = value.substring(0, maxChars).trim();
        }
        return value;
    }

    static String normalizePublishedAt(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() >= 10) {
            try {
                return LocalDate.parse(value.substring(0, 10)).toString();
            } catch (DateTimeParseException ignored) {
                // 继续尝试其它格式
            }
        }
        try {
            return OffsetDateTime.parse(value).toLocalDate().toString();
        } catch (DateTimeParseException ignored) {
            // 继续
        }
        try {
            return LocalDateTime.parse(value).toLocalDate().toString();
        } catch (DateTimeParseException ignored) {
            // 继续
        }
        try {
            return ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toLocalDate().toString();
        } catch (DateTimeParseException ignored) {
            // 继续
        }
        try {
            return Instant.parse(value).atZone(ZONE).toLocalDate().toString();
        } catch (DateTimeParseException ignored) {
            // 放弃
        }
        return null;
    }

    /** research_json：只保存来源元信息（id/title/url/publisher/publishedAt），不含摘录与网页正文。 */
    private String buildResearchJson(ResearchOutcome outcome) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("provider", outcome.provider);
        ArrayNode queries = root.putArray("queries");
        for (String query : outcome.queries) {
            queries.add(query);
        }
        root.put("searchedAt", outcome.searchedAt == null ? null : outcome.searchedAt.format(ISO_SECONDS));
        ArrayNode sources = root.putArray("sources");
        for (ResearchSource source : outcome.sources) {
            ObjectNode item = sources.addObject();
            item.put("id", source.getId());
            item.put("title", source.getTitle());
            item.put("url", source.getUrl());
            item.put("publisher", source.getPublisher());
            if (source.getPublishedAt() == null) {
                item.putNull("publishedAt");
            } else {
                item.put("publishedAt", source.getPublishedAt());
            }
        }
        try {
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            return null;
        }
    }

    /** 检索结果（内存对象）。 */
    public static final class ResearchOutcome {
        private String status = LifeSupport.STATUS_FAILED;
        private String provider = RESEARCH_PROVIDER_DEEPSEEK;
        private List<String> queries = new ArrayList<>();
        private LocalDateTime searchedAt;
        private String researchJson;
        private List<ResearchSource> sources = new ArrayList<>();

        public String getStatus() {
            return status;
        }

        public String getProvider() {
            return provider;
        }

        public List<String> getQueries() {
            return queries;
        }

        public LocalDateTime getSearchedAt() {
            return searchedAt;
        }

        public String getResearchJson() {
            return researchJson;
        }

        public List<ResearchSource> getSources() {
            return sources;
        }

        public boolean isSucceeded() {
            return LifeSupport.STATUS_SUCCEEDED.equals(status);
        }

        public Set<String> sourceIds() {
            Set<String> ids = new LinkedHashSet<>();
            for (ResearchSource source : sources) {
                ids.add(source.getId());
            }
            return ids;
        }
    }

    /** 单条来源（摘录只在本次请求内存中使用）。 */
    public static final class ResearchSource {
        private final String id;
        private final String title;
        private final String url;
        private final String publisher;
        private final String publishedAt;
        private final String excerpt;

        public ResearchSource(String id, String title, String url, String publisher,
                              String publishedAt, String excerpt) {
            this.id = id;
            this.title = title;
            this.url = url;
            this.publisher = publisher;
            this.publishedAt = publishedAt;
            this.excerpt = excerpt;
        }

        public String getId() {
            return id;
        }

        public String getTitle() {
            return title;
        }

        public String getUrl() {
            return url;
        }

        public String getPublisher() {
            return publisher;
        }

        public String getPublishedAt() {
            return publishedAt;
        }

        public String getExcerpt() {
            return excerpt;
        }
    }
}
