package com.murphy.workstation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 推演异步执行线程池。
 *
 * <p>服务器为 2 核 1.6G，线程数上限固定为 2（建议 core/max ≤2）。任务内部自行把任何异常
 * 落到 FAILED 终态；线程池拒绝时由提交方兜底标记 FAILED。</p>
 */
@Component
public class LifeAsyncExecutor {

    private final ExecutorService executor;

    public LifeAsyncExecutor(@Value("${app.life.async-threads:2}") int threads) {
        int size = Math.max(1, Math.min(threads, 2));
        this.executor = Executors.newFixedThreadPool(size, new ThreadFactory() {
            private final AtomicInteger seq = new AtomicInteger();

            @Override
            public Thread newThread(Runnable task) {
                Thread thread = new Thread(task, "life-worker-" + seq.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            }
        });
    }

    public void submit(Runnable task) {
        executor.execute(task);
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
