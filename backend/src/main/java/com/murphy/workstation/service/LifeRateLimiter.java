package com.murphy.workstation.service;

import com.murphy.workstation.common.BizException;
import com.murphy.workstation.common.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 场景分析按用户限流（FR-AUTH-102：如每分钟 ≤20 次），纯内存单机实现。
 *
 * <p>不用于每日配额（每日配额按数据库计数）。</p>
 */
@Component
public class LifeRateLimiter {

    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    /**
     * @return true 表示窗口内仍可继续；false 表示已超限
     */
    public boolean tryAcquire(String clientKey, int limitPerMinute) {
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
        return window.count.get() <= limitPerMinute;
    }

    public void check(String clientKey, int limitPerMinute) {
        if (limitPerMinute <= 0) {
            return;
        }
        if (!tryAcquire(clientKey, limitPerMinute)) {
            throw new BizException(429, "操作过于频繁，请稍后再试", ErrorCode.RATE_LIMITED);
        }
    }

    private void purgeExpired(long now) {
        Iterator<Map.Entry<String, Window>> it = windows.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue().start >= WINDOW_MILLIS) {
                it.remove();
            }
        }
    }

    private static final class Window {
        private final long start;
        private final AtomicInteger count = new AtomicInteger(1);

        private Window(long start) {
            this.start = start;
        }
    }
}
