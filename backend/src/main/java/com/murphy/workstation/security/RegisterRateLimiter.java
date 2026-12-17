package com.murphy.workstation.security;

import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpServletRequest;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 注册接口内存级频率限制（NFR-SEC-003）：同 IP 每分钟 ≤ {@code app.rate-limit.register-per-minute} 次。
 *
 * <p>单机单窗口计数，未引入 Redis；集群部署时需换成共享存储（见遗留问题）。</p>
 */
@Component
public class RegisterRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RegisterRateLimiter.class);

    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_KEYS = 20_000;

    private final int limit;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RegisterRateLimiter(@Value("${app.rate-limit.register-per-minute:5}") int limit) {
        this.limit = limit > 0 ? limit : 5;
    }

    /** 超过阈值时抛出 429 业务异常。 */
    public void check(String clientKey) {
        if (!tryAcquire(clientKey)) {
            // NFR-PRIV-001：完整 IP 不写日志，只保留前两段便于运维定位
            log.warn("注册请求触发频率限制: ip={}", ClientIpResolver.mask(clientKey));
            throw new BizException(429, "操作过于频繁，请稍后再试", ErrorCode.RATE_LIMITED);
        }
    }

    /**
     * @return true 表示本窗口内仍可继续；false 表示已超限
     */
    public boolean tryAcquire(String clientKey) {
        long now = System.currentTimeMillis();
        if (windows.size() > MAX_TRACKED_KEYS) {
            purgeExpired(now);
        }
        Window window = windows.compute(clientKey, (key, existing) -> {
            if (existing == null || now - existing.start >= WINDOW_MILLIS) {
                return new Window(now);
            }
            existing.count.incrementAndGet();
            return existing;
        });
        return window.count.get() <= limit;
    }

    private void purgeExpired(long now) {
        Iterator<Map.Entry<String, Window>> it = windows.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Window> entry = it.next();
            if (now - entry.getValue().start >= WINDOW_MILLIS) {
                it.remove();
            }
        }
    }

    /**
     * 解析客户端 IP（与天气定位共用同一套规则，见 FR-WTH-004）。
     *
     * @return 无法取得时返回 {@code "unknown"}
     */
    public static String clientKey(HttpServletRequest request) {
        String ip = ClientIpResolver.resolve(request);
        return ip == null ? "unknown" : ip;
    }

    private static final class Window {
        private final long start;
        private final AtomicInteger count = new AtomicInteger(1);

        private Window(long start) {
            this.start = start;
        }
    }
}
