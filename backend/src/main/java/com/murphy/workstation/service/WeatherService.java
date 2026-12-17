package com.murphy.workstation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import com.murphy.workstation.dto.GeoLocation;
import com.murphy.workstation.dto.WeatherView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 天气（§4.2.3 / FR-WTH-004）：数据源 Open-Meteo，服务端按城市分别缓存 10 分钟。
 *
 * <p>位置来自访问者 IP 归属地（{@link GeoLocationService}）；内网/回环地址或定位失败时
 * 回退到配置的默认城市，并通过 {@code locationSource} 标记来源。</p>
 *
 * <p>任何第三方异常都转换为非 0 code 的响应（HTTP 仍为 200），
 * 由前端按 FR-WTH-003 降级为 {@code --}。</p>
 *
 * <p><b>实现限制（部署前必读）</b>：{@link #fetch(GeoLocation)} 在进程内的
 * {@code refreshLock} 监视器锁下执行网络 I/O（连接 3s + 读 8s，外加一次空气质量请求），
 * 因此同一时刻只有一个请求线程真正回源，其余请求在锁上排队。这只适合<b>单实例、低流量</b>
 * 部署：上游变慢时请求线程会被拖住，靠失败退避（{@link #FAILURE_BACKOFF_MILLIS}）兜底。
 * 该锁是进程级的，不跨实例协调——多实例部署时每个实例各自回源。若将来要水平扩展
 * 或面向高并发，应改为「异步刷新 + 立即返回旧值/降级值」的非阻塞模型，并引入共享缓存。</p>
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO_OFFSET =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");
    /** 第三方失败时允许回退到的最长陈旧缓存时间 */
    private static final long STALE_TOLERANCE_MILLIS = 60L * 60L * 1000L;

    /** 上游失败后的退避窗口：窗口内不再回源，直接返回陈旧缓存或快速失败 */
    private static final long FAILURE_BACKOFF_MILLIS = 60_000L;

    /** 城市缓存条目上限的默认值（FR-WTH-004 建议 ≤200） */
    private static final int DEFAULT_MAX_CITY_ENTRIES = 200;

    private static final Map<Integer, String> WEATHER_TEXT = new HashMap<>();

    static {
        WEATHER_TEXT.put(0, "晴");
        WEATHER_TEXT.put(1, "晴间多云");
        WEATHER_TEXT.put(2, "多云");
        WEATHER_TEXT.put(3, "阴");
        WEATHER_TEXT.put(45, "雾");
        WEATHER_TEXT.put(48, "雾凇");
        WEATHER_TEXT.put(51, "小毛毛雨");
        WEATHER_TEXT.put(53, "毛毛雨");
        WEATHER_TEXT.put(55, "大毛毛雨");
        WEATHER_TEXT.put(56, "冻毛毛雨");
        WEATHER_TEXT.put(57, "强冻毛毛雨");
        WEATHER_TEXT.put(61, "小雨");
        WEATHER_TEXT.put(63, "中雨");
        WEATHER_TEXT.put(65, "大雨");
        WEATHER_TEXT.put(66, "冻雨");
        WEATHER_TEXT.put(67, "强冻雨");
        WEATHER_TEXT.put(71, "小雪");
        WEATHER_TEXT.put(73, "中雪");
        WEATHER_TEXT.put(75, "大雪");
        WEATHER_TEXT.put(77, "米雪");
        WEATHER_TEXT.put(80, "阵雨");
        WEATHER_TEXT.put(81, "强阵雨");
        WEATHER_TEXT.put(82, "暴雨");
        WEATHER_TEXT.put(85, "阵雪");
        WEATHER_TEXT.put(86, "强阵雪");
        WEATHER_TEXT.put(95, "雷阵雨");
        WEATHER_TEXT.put(96, "雷阵雨伴冰雹");
        WEATHER_TEXT.put(99, "强雷阵雨伴冰雹");
    }

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final GeoLocationService geoLocationService;

    private final String forecastUrl;
    private final String airQualityUrl;
    private final long cacheMillis;
    private final int maxCityEntries;

    private final GeoLocation defaultLocation;

    private final Object refreshLock = new Object();
    /** 按「城市 + 坐标」分别缓存；条目数有上限，防止恶意 IP 撑爆内存 */
    private final ConcurrentHashMap<String, CachedWeather> weatherCache = new ConcurrentHashMap<>();

    /**
     * 下一次允许回源的时间戳（epoch millis），0 表示无退避。
     *
     * <p>退避是上游级别的（Open-Meteo 故障影响所有城市），因此不随城市区分。
     * 语义上独立于 {@code cache.expireAt}：expireAt 表达「数据是否新鲜」，
     * nextRetryAt 表达「是否允许再打第三方」。该字段只在 {@code refreshLock} 内写入，
     * volatile 保证无锁快路径能读到最新值。</p>
     */
    private volatile long nextRetryAt;

    public WeatherService(
            @Value("${app.weather.forecast-url:https://api.open-meteo.com/v1/forecast}")
            String forecastUrl,
            @Value("${app.weather.air-quality-url:https://air-quality-api.open-meteo.com/v1/air-quality}")
            String airQualityUrl,
            @Value("${app.weather.latitude:31.2304}") double defaultLatitude,
            @Value("${app.weather.longitude:121.4737}") double defaultLongitude,
            @Value("${app.weather.city-name:上海 · 浦东新区}") String defaultCityName,
            @Value("${app.weather.cache-minutes:10}") long cacheMinutes,
            @Value("${app.weather.max-cities:200}") int maxCityEntries,
            GeoLocationService geoLocationService,
            ObjectMapper objectMapper) {
        this.forecastUrl = forecastUrl;
        this.airQualityUrl = airQualityUrl;
        this.cacheMillis = Math.max(cacheMinutes, 10L) * 60_000L;
        this.maxCityEntries = maxCityEntries > 0 ? maxCityEntries : DEFAULT_MAX_CITY_ENTRIES;
        this.geoLocationService = geoLocationService;
        this.objectMapper = objectMapper;
        this.defaultLocation = new GeoLocation(defaultCityName, defaultLatitude,
                defaultLongitude, GeoLocation.SOURCE_DEFAULT);

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        // 跨境访问 Open-Meteo 时 RTT 可能达数秒，过短的读超时会导致误判失败
        factory.setReadTimeout(8000);
        this.restTemplate = new RestTemplate(factory);
    }

    /**
     * 启动后在后台预热默认城市，避免首个页面访问承担第三方 RTT。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    WeatherView view = getWeather();
                    log.info("天气缓存预热完成: {}°C", view.getTemp());
                } catch (Exception e) {
                    // 预热失败不影响启动，接口会按 FR-WTH-003 降级
                    log.warn("天气缓存预热失败（不影响启动）: {}", e.getClass().getSimpleName());
                }
            }
        }, "weather-warmup");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * 按配置的默认城市取天气（预热与无 IP 场景）。
     */
    public WeatherView getWeather() {
        return getWeatherFor(defaultLocation);
    }

    /**
     * 按访问者 IP 取天气（FR-WTH-004）。
     *
     * @param clientIp 已由 {@code ClientIpResolver} 解析出的客户端 IP，可为 {@code null}
     */
    public WeatherView getWeather(String clientIp) {
        GeoLocation located = null;
        try {
            located = geoLocationService.locate(clientIp);
        } catch (Exception e) {
            // 定位服务任何意外都不得影响天气接口可用性
            log.warn("IP 定位异常，回退默认城市: {}", e.getClass().getSimpleName());
        }
        return getWeatherFor(located != null && located.isUsable() ? located : defaultLocation);
    }

    /**
     * 按指定位置取天气；命中该城市的缓存直接返回，过期时刷新一次。
     *
     * <p>刷新失败后进入 {@link #FAILURE_BACKOFF_MILLIS} 退避窗口：窗口内所有请求
     * 都不再回源，有陈旧缓存则返回陈旧缓存，没有则立即失败，避免上游故障时
     * 每个访问者都承担一次「3s 连接 + 8s 读 + 一次 AQI」的阻塞。</p>
     */
    private WeatherView getWeatherFor(GeoLocation location) {
        String key = location.cacheKey();
        long now = System.currentTimeMillis();
        CachedWeather current = weatherCache.get(key);
        if (current != null && now < current.expireAt) {
            return current.view;
        }
        if (now < nextRetryAt) {
            return serveStale(current, now);
        }

        synchronized (refreshLock) {
            current = weatherCache.get(key);
            long nowInside = System.currentTimeMillis();
            if (current != null && nowInside < current.expireAt) {
                return current.view;
            }
            // 等锁期间可能已有别的线程刷新失败并设置了退避
            if (nowInside < nextRetryAt) {
                return serveStale(current, nowInside);
            }
            try {
                WeatherView fresh = fetch(location);
                weatherCache.put(key, new CachedWeather(fresh, nowInside + cacheMillis));
                trimCityCache();
                this.nextRetryAt = 0L;
                log.info("天气数据已刷新: {} {}°C {}（位置来源: {}）",
                        fresh.getCity(), fresh.getTemp(), fresh.getCondition(), fresh.getLocationSource());
                return fresh;
            } catch (Exception e) {
                this.nextRetryAt = nowInside + FAILURE_BACKOFF_MILLIS;
                log.warn("天气数据获取失败，进入 {} 秒退避（期间不重试上游）: {}",
                        FAILURE_BACKOFF_MILLIS / 1000, e.toString());
                return serveStale(current, nowInside);
            }
        }
    }

    /**
     * 返回陈旧快照；无快照或快照已超出容忍时长时快速失败，<b>不发起上游请求</b>。
     */
    private WeatherView serveStale(CachedWeather snapshot, long now) {
        if (snapshot != null && now - snapshot.fetchedAt <= STALE_TOLERANCE_MILLIS) {
            log.debug("退避窗口内返回 {} 秒前的陈旧天气缓存", (now - snapshot.fetchedAt) / 1000);
            return snapshot.view;
        }
        throw new BizException(500, "天气服务暂时不可用，请稍后再试",
                ErrorCode.WEATHER_UNAVAILABLE);
    }

    private WeatherView fetch(GeoLocation location) throws Exception {
        String lat = String.format(Locale.ROOT, "%.4f", location.getLatitude());
        String lon = String.format(Locale.ROOT, "%.4f", location.getLongitude());

        URI uri = URI.create(forecastUrl
                + "?latitude=" + urlEncode(lat)
                + "&longitude=" + urlEncode(lon)
                + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min"
                + "&timezone=" + urlEncode("Asia/Shanghai")
                + "&forecast_days=1");

        JsonNode root = readJson(uri);
        JsonNode current = root.path("current");
        JsonNode daily = root.path("daily");

        Integer temp = intOf(current, "temperature_2m");
        if (temp == null) {
            throw new IllegalStateException("天气响应缺少 temperature_2m");
        }
        Integer feelsLike = intOf(current, "apparent_temperature");
        Integer humidity = intOf(current, "relative_humidity_2m");

        Integer code = intOf(current, "weather_code");
        if (code == null) {
            code = firstIntOf(daily, "weather_code");
        }
        Integer high = firstIntOf(daily, "temperature_2m_max");
        Integer low = firstIntOf(daily, "temperature_2m_min");

        int highValue = high == null ? temp : high;
        int lowValue = low == null ? temp : low;

        WeatherView view = new WeatherView();
        view.setCity(location.getCity());
        view.setCondition(conditionText(code));
        view.setTemp(temp);
        view.setHigh(highValue);
        view.setLow(lowValue);
        view.setFeelsLike(feelsLike == null ? temp : feelsLike);
        view.setHumidity(humidity);
        view.setAqi(fetchAqi(lat, lon));
        view.setClothingTip(buildClothingTip(temp, lowValue, highValue));
        view.setUpdatedAt(OffsetDateTime.now(ZONE).format(ISO_OFFSET));
        view.setLocationSource(location.getSource());
        view.setLatitude(location.getLatitude());
        view.setLongitude(location.getLongitude());
        return view;
    }

    /**
     * 空气质量为锦上添花，失败时返回 {@code --}，不影响主流程。
     */
    private String fetchAqi(String lat, String lon) {
        try {
            URI uri = URI.create(airQualityUrl
                    + "?latitude=" + urlEncode(lat)
                    + "&longitude=" + urlEncode(lon)
                    + "&current=european_aqi"
                    + "&timezone=" + urlEncode("Asia/Shanghai"));
            JsonNode root = readJson(uri);
            Integer aqi = intOf(root.path("current"), "european_aqi");
            return aqiText(aqi);
        } catch (Exception e) {
            log.warn("空气质量获取失败，降级为 --: {}", e.getClass().getSimpleName());
            return "--";
        }
    }

    /**
     * 城市缓存条目超限时先清过期条目，再按过期时间淘汰最旧的一条。
     */
    private void trimCityCache() {
        if (weatherCache.size() <= maxCityEntries) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, CachedWeather>> it = weatherCache.entrySet().iterator();
        while (it.hasNext()) {
            if (now >= it.next().getValue().expireAt) {
                it.remove();
            }
        }
        while (weatherCache.size() > maxCityEntries) {
            String oldestKey = null;
            long oldest = Long.MAX_VALUE;
            for (Map.Entry<String, CachedWeather> entry : weatherCache.entrySet()) {
                if (entry.getValue().expireAt < oldest) {
                    oldest = entry.getValue().expireAt;
                    oldestKey = entry.getKey();
                }
            }
            if (oldestKey == null) {
                break;
            }
            weatherCache.remove(oldestKey);
        }
    }

    /**
     * 传入已编码的 URI 对象，避免 RestTemplate 把 {@code %2F} 二次编码成 {@code %252F}。
     */
    private JsonNode readJson(URI uri) throws Exception {
        byte[] body = restTemplate.getForObject(uri, byte[].class);
        if (body == null || body.length == 0) {
            throw new IllegalStateException("天气响应为空");
        }
        return objectMapper.readTree(new String(body, StandardCharsets.UTF_8));
    }

    private static String conditionText(Integer code) {
        if (code == null) {
            return "未知";
        }
        String text = WEATHER_TEXT.get(code);
        return text == null ? "未知" : text;
    }

    private static String aqiText(Integer aqi) {
        if (aqi == null) {
            return "--";
        }
        if (aqi <= 20) {
            return "优";
        }
        if (aqi <= 40) {
            return "良";
        }
        if (aqi <= 60) {
            return "轻度污染";
        }
        if (aqi <= 80) {
            return "中度污染";
        }
        if (aqi <= 100) {
            return "重度污染";
        }
        return "严重污染";
    }

    /**
     * 穿衣建议：温度区间 + 当日温差。
     */
    static String buildClothingTip(int temp, int low, int high) {
        String base;
        if (temp < 5) {
            base = "羽绒服、厚毛衣加保暖内衣，外出建议戴围巾手套。";
        } else if (temp < 12) {
            base = "厚外套或大衣搭配毛衣，注意防风保暖。";
        } else if (temp < 18) {
            base = "薄外套或长袖衬衫，体感偏凉。";
        } else if (temp < 26) {
            base = "单层长袖或薄针织衫即可，体感舒适。";
        } else {
            base = "短袖、薄裙等清凉着装，注意防晒补水。";
        }

        int diff = high - low;
        String extra;
        if (diff >= 8) {
            extra = "早晚温差较大，建议随身带一件外套。";
        } else if (diff >= 5) {
            extra = "早晚微凉，可备一件薄外套。";
        } else {
            extra = "全天温差不大，按当前温度穿着即可。";
        }
        return base + extra;
    }

    private static Integer intOf(JsonNode parent, String field) {
        if (parent == null || parent.isMissingNode()) {
            return null;
        }
        JsonNode value = parent.get(field);
        if (value == null || value.isNull() || !value.isNumber()) {
            return null;
        }
        return (int) Math.round(value.asDouble());
    }

    private static Integer firstIntOf(JsonNode parent, String field) {
        if (parent == null || parent.isMissingNode()) {
            return null;
        }
        JsonNode array = parent.get(field);
        if (array == null || !array.isArray() || array.size() == 0) {
            return null;
        }
        JsonNode first = array.get(0);
        if (first == null || first.isNull() || !first.isNumber()) {
            return null;
        }
        return (int) Math.round(first.asDouble());
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 仅供自测/排障：当前城市缓存条目数。 */
    int cityCacheSize() {
        return weatherCache.size();
    }

    private static final class CachedWeather {
        private final WeatherView view;
        private final long expireAt;
        private final long fetchedAt;

        private CachedWeather(WeatherView view, long expireAt) {
            this.view = view;
            this.expireAt = expireAt;
            this.fetchedAt = System.currentTimeMillis();
        }
    }
}
