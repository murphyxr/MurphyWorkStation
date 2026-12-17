package com.murphy.workstation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.murphy.workstation.dto.GeoLocation;
import com.murphy.workstation.security.ClientIpResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PreDestroy;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * IPv4 归属地定位（FR-WTH-004，v1.3.0 双源并行 + 主备）。
 *
 * <p>实测单源不可靠（ip-api 「TCP 通但 HTTP 无响应」约占 1/5），因此：</p>
 * <ul>
 *   <li>主源 {@code http://ip-api.com/json/{ip}} 与备源 {@code https://api.vore.top/api/IPdata?ip={ip}}
 *       用 {@link CompletableFuture} <b>并行</b>发起，各自使用独立线程池；</li>
 *   <li>总预算 3.5 秒；主源成功即采用，主源失败/超时则采用备源；两源都失败才回退默认城市；</li>
 *   <li>每个源连接 1.5s / 读 2.0s，避免最坏情况被两段串行超时拖长；</li>
 *   <li>只有两源均失败才进入 60 秒全局退避，任一成功都清零退避。</li>
 * </ul>
 *
 * <p>缓存策略：成功结果按 IP 缓存 24 小时；「两源均未给出结果」负缓存 5 分钟；
 * 内存缓存条目有上限，不落盘。</p>
 *
 * <p><b>隐私（NFR-PRIV-001）</b>：IP 只作为内存缓存的 key 与请求参数使用，
 * <b>不写日志、不落盘</b>；日志中只出现城市名或脱敏后的 IP 前两段，异常只记录类型
 * （异常 message/堆栈可能带含 IP 的请求 URL）。</p>
 *
 * <p><b>实现限制</b>：定位发生在请求线程内（缓存未命中时最多阻塞 3.5 秒），
 * 线程池固定 8 线程；高并发或水平扩容时应改为异步预取 + 共享缓存。</p>
 */
@Service
public class GeoLocationService {

    private static final Logger log = LoggerFactory.getLogger(GeoLocationService.class);

    /** 契约要求 ≥24 小时 */
    private static final long SUCCESS_TTL_MILLIS = 24L * 60L * 60L * 1000L;
    /** 两源均失败的负缓存，防止同一 IP 反复请求 */
    private static final long FAILURE_TTL_MILLIS = 5L * 60L * 1000L;
    /** 两源均失败后的全局退避窗口 */
    private static final long UPSTREAM_BACKOFF_MILLIS = 60_000L;
    /** 双源并行总预算（FR-WTH-004：≤3.5 秒） */
    private static final long TOTAL_BUDGET_MILLIS = 3500L;

    /** 备源（vore.top）的防护层会拒绝 Java 默认 UA，统一改用浏览器标识 */
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";

    private static final int CONNECT_TIMEOUT_MILLIS = 1500;
    private static final int READ_TIMEOUT_MILLIS = 2000;

    /** 定位线程池大小：每次定位占用 2 个线程（主/备并行） */
    private static final int LOOKUP_THREADS = 8;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String primaryBaseUrl;
    private final String fallbackUrl;
    private final long cacheTtlMillis;
    private final int maxEntries;

    private final ExecutorService geoExecutor;

    private final ConcurrentHashMap<String, GeoEntry> cache = new ConcurrentHashMap<>();
    private volatile long nextRetryAt;

    public GeoLocationService(
            @Value("${app.weather.geo-api-url:http://ip-api.com/json/}") String primaryBaseUrl,
            @Value("${app.weather.geo-fallback-url:https://api.vore.top/api/IPdata}") String fallbackUrl,
            @Value("${app.weather.geo-cache-hours:24}") long cacheHours,
            @Value("${app.weather.geo-max-entries:2000}") int maxEntries,
            ObjectMapper objectMapper) {
        this.primaryBaseUrl = primaryBaseUrl.endsWith("/") ? primaryBaseUrl : primaryBaseUrl + "/";
        this.fallbackUrl = fallbackUrl;
        // 契约下限 24 小时，配置更小也不低于此值
        this.cacheTtlMillis = Math.max(cacheHours, 24L) * 60L * 60L * 1000L;
        this.maxEntries = maxEntries > 0 ? maxEntries : 2000;
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
        factory.setReadTimeout(READ_TIMEOUT_MILLIS);
        this.restTemplate = new RestTemplate(factory);

        this.geoExecutor = Executors.newFixedThreadPool(LOOKUP_THREADS, new ThreadFactory() {
            private final AtomicInteger seq = new AtomicInteger();

            @Override
            public Thread newThread(Runnable task) {
                Thread thread = new Thread(task, "geo-lookup-" + seq.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            }
        });
    }

    @PreDestroy
    public void shutdown() {
        geoExecutor.shutdownNow();
    }

    /**
     * 解析客户端 IP 的归属地。
     *
     * @return 可用的 {@link GeoLocation}；内网/回环、两源均失败、退避窗口内返回 {@code null}
     *         （由调用方回退默认城市）
     */
    public GeoLocation locate(String clientIp) {
        if (clientIp == null || clientIp.isEmpty()) {
            return null;
        }
        if (ClientIpResolver.isPrivateOrLoopback(clientIp)) {
            log.debug("客户端地址属于内网/回环/非法，使用默认城市");
            return null;
        }

        long now = System.currentTimeMillis();
        GeoEntry cached = cache.get(clientIp);
        if (cached != null) {
            if (now < cached.expireAt) {
                return cached.location;
            }
            cache.remove(clientIp);
        }
        if (now < nextRetryAt) {
            log.debug("定位服务处于退避窗口，使用默认城市");
            return null;
        }

        GeoLocation located = resolveInParallel(clientIp);

        if (located == null) {
            this.nextRetryAt = System.currentTimeMillis() + UPSTREAM_BACKOFF_MILLIS;
            log.warn("IP 定位双源均失败，{} 秒内回退默认城市", UPSTREAM_BACKOFF_MILLIS / 1000);
            put(clientIp, null, now + FAILURE_TTL_MILLIS);
            return null;
        }

        // 任一源成功即清零退避
        this.nextRetryAt = 0L;
        put(clientIp, located, now + cacheTtlMillis);
        // 只记录城市名，不记录 IP
        log.info("IP 定位成功，城市: {}", located.getCity());
        return located;
    }

    /**
     * 并行发起主/备两源，主源优先；总耗时不超过 {@link #TOTAL_BUDGET_MILLIS}。
     */
    private GeoLocation resolveInParallel(final String ip) {
        final long deadlineNanos = System.nanoTime() + TOTAL_BUDGET_MILLIS * 1_000_000L;

        CompletableFuture<GeoLocation> primary = CompletableFuture.supplyAsync(
                new Supplier<GeoLocation>() {
                    @Override
                    public GeoLocation get() {
                        return safeLookup(true, ip);
                    }
                }, geoExecutor);

        CompletableFuture<GeoLocation> fallback = CompletableFuture.supplyAsync(
                new Supplier<GeoLocation>() {
                    @Override
                    public GeoLocation get() {
                        return safeLookup(false, ip);
                    }
                }, geoExecutor);

        GeoLocation fromPrimary = await(primary, deadlineNanos);
        if (fromPrimary != null && hasCjk(fromPrimary.getCity())) {
            // 主源成功且城市名是中文，直接采用；备源结果丢弃（cancel(false) 不打断在途请求）
            fallback.cancel(false);
            return fromPrimary;
        }

        GeoLocation fromFallback = await(fallback, deadlineNanos);

        if (fromPrimary == null) {
            if (fromFallback != null) {
                return fromFallback;
            }
            primary.cancel(true);
            fallback.cancel(true);
            return null;
        }

        // 主源有结果但对小地名会返回英文音译（如 "Shizishan"），此时优先采用
        // 备源给出的中文地名，保证中文界面里不出现拼音/英文
        if (fromFallback != null && hasCjk(fromFallback.getCity())) {
            log.info("主源地名非中文「{}」，改用备源中文名「{}」",
                    fromPrimary.getCity(), fromFallback.getCity());
            return fromFallback;
        }
        return fromPrimary;
    }

    /** 判断字符串是否包含中日韩统一表意文字（用于识别中文地名） */
    private static boolean hasCjk(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '\u4E00' && c <= '\u9FFF') {
                return true;
            }
        }
        return false;
    }

    /**
     * 在总预算内等待结果；超时或异常返回 {@code null}。
     */
    private GeoLocation await(CompletableFuture<GeoLocation> future, long deadlineNanos) {
        long remaining = deadlineNanos - System.nanoTime();
        if (remaining <= 0L) {
            return future.getNow(null);
        }
        try {
            return future.get(remaining, TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (ExecutionException e) {
            // safeLookup 已兜住业务异常，这里只可能是意外，按失败处理
            return null;
        }
    }

    /**
     * 单源查询，任何异常都转为 {@code null}；日志只记源名与异常类型（不含 IP）。
     */
    private GeoLocation safeLookup(boolean primarySource, String ip) {
        try {
            return primarySource ? fetchPrimary(ip) : fetchFallback(ip);
        } catch (Exception e) {
            log.warn("IP 定位{}源请求失败: {}", primarySource ? "主" : "备",
                    e.getClass().getSimpleName());
            return null;
        }
    }

    private GeoLocation fetchPrimary(String ip) throws Exception {
        URI uri = URI.create(primaryBaseUrl + urlEncode(ip)
                + "?lang=zh-CN&fields=status,country,regionName,city,lat,lon");
        JsonNode root = readJson(uri);
        if (!"success".equals(root.path("status").asText(""))) {
            return null;
        }
        Double lat = doubleOf(root, "lat");
        Double lon = doubleOf(root, "lon");
        if (!validCoordinate(lat, lon)) {
            return null;
        }
        String city = textOf(root, "city");
        if (city.isEmpty()) {
            city = textOf(root, "regionName");
        }
        if (city.isEmpty()) {
            city = textOf(root, "country");
        }
        if (city.isEmpty()) {
            return null;
        }
        return new GeoLocation(city, lat, lon, GeoLocation.SOURCE_IP);
    }

    /**
     * 备源 api.vore.top：{@code detail.status} 必须为 {@code normal}，
     * 坐标取 {@code detail.latitude/longitude}（**字符串**），
     * 城市取 {@code detail.city} → {@code adcode.c} → {@code ipdata.info2}。
     */
    private GeoLocation fetchFallback(String ip) throws Exception {
        String separator = fallbackUrl.indexOf('?') >= 0 ? "&" : "?";
        URI uri = URI.create(fallbackUrl + separator + "ip=" + urlEncode(ip));
        JsonNode root = readJson(uri);
        JsonNode detail = root.path("detail");
        if (!"normal".equalsIgnoreCase(detail.path("status").asText(""))) {
            return null;
        }
        Double lat = doubleOf(detail, "latitude");
        Double lon = doubleOf(detail, "longitude");
        if (!validCoordinate(lat, lon)) {
            return null;
        }
        String city = textOf(detail, "city");
        if (city.isEmpty()) {
            city = textOf(root.path("adcode"), "c");
        }
        if (city.isEmpty()) {
            city = textOf(root.path("ipdata"), "info2");
        }
        if (city.isEmpty()) {
            return null;
        }
        return new GeoLocation(city, lat, lon, GeoLocation.SOURCE_IP);
    }

    private JsonNode readJson(URI uri) throws Exception {
        // 备源（vore.top，Cloudflare 风格防护）会直接拒绝 Java 默认 UA：
        // "Java/1.8.0_514" → 403 / error 1010，浏览器 UA 或空 UA → 200。
        // 主源 ip-api 对 UA 不敏感，统一带上同一个标识即可。
        HttpHeaders headers = new HttpHeaders();
        headers.set("User-Agent", USER_AGENT);
        headers.setAccept(java.util.Collections.singletonList(MediaType.APPLICATION_JSON));
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<byte[]> response =
                restTemplate.exchange(uri, HttpMethod.GET, entity, byte[].class);
        byte[] body = response.getBody();
        if (body == null || body.length == 0) {
            throw new IllegalStateException("定位响应为空");
        }
        return objectMapper.readTree(new String(body, StandardCharsets.UTF_8));
    }

    private void put(String ip, GeoLocation location, long expireAt) {
        if (cache.size() >= maxEntries) {
            purgeExpired(System.currentTimeMillis());
        }
        if (cache.size() >= maxEntries) {
            evictOldest();
        }
        cache.put(ip, new GeoEntry(location, expireAt));
    }

    private void purgeExpired(long now) {
        Iterator<Map.Entry<String, GeoEntry>> it = cache.entrySet().iterator();
        while (it.hasNext()) {
            if (now >= it.next().getValue().expireAt) {
                it.remove();
            }
        }
    }

    private void evictOldest() {
        String oldestKey = null;
        long oldest = Long.MAX_VALUE;
        for (Map.Entry<String, GeoEntry> entry : cache.entrySet()) {
            if (entry.getValue().expireAt < oldest) {
                oldest = entry.getValue().expireAt;
                oldestKey = entry.getKey();
            }
        }
        if (oldestKey != null) {
            cache.remove(oldestKey);
        }
    }

    /** 仅供自测/排障：当前缓存的 IP 条目数。 */
    int cacheSize() {
        return cache.size();
    }

    private static boolean validCoordinate(Double lat, Double lon) {
        if (lat == null || lon == null) {
            return false;
        }
        if (lat.isNaN() || lon.isNaN() || lat.isInfinite() || lon.isInfinite()) {
            return false;
        }
        return Math.abs(lat) <= 90.0 && Math.abs(lon) <= 180.0;
    }

    /** 接受数字或数字字符串（备源返回的坐标是字符串）。 */
    private static Double doubleOf(JsonNode parent, String field) {
        if (parent == null || parent.isMissingNode()) {
            return null;
        }
        JsonNode node = parent.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.asDouble();
        }
        if (node.isTextual()) {
            String text = node.asText("").trim();
            if (text.isEmpty()) {
                return null;
            }
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static String textOf(JsonNode parent, String field) {
        if (parent == null || parent.isMissingNode()) {
            return "";
        }
        JsonNode node = parent.get(field);
        if (node == null || node.isNull()) {
            return "";
        }
        return node.asText("").trim();
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class GeoEntry {
        private final GeoLocation location;
        private final long expireAt;

        private GeoEntry(GeoLocation location, long expireAt) {
            this.location = location;
            this.expireAt = expireAt;
        }
    }
}
