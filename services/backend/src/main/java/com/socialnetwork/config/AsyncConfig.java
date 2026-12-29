package com.socialnetwork.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bật @Async: @ApplicationModuleListener chạy listener ở thread riêng,
 * sau khi transaction phát event đã commit.
 *
 * <p>Khai báo rõ executor tên "taskExecutor": WebSocket cũng tạo vài executor riêng,
 * nếu không có bean này Spring không biết chọn cái nào và rơi về SimpleAsyncTaskExecutor
 * (mỗi event một thread mới, không giới hạn) → listener lúc nhanh lúc chậm, test chờ event dễ fail.
 *
 * <p>Hàng đợi đầy (tải cao, hoặc lúc khởi động gửi lại hàng nghìn event chưa xong) thì tác vụ
 * bị từ chối, nhưng event KHÔNG mất: nó vẫn nằm trong bảng event_publication ở trạng thái
 * chưa xong và được {@link EventPublicationMaintenance} gửi lại sau vài phút.
 * Không dùng CallerRunsPolicy: khi đó thread của request phải tự chạy listener, giữ thêm
 * kết nối DB, cả hệ thống chậm theo (đã thử: 1000 người, p95 tăng từ ~1s lên ~9s).
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    @Value("${app.async.core-size:2}")
    private int coreSize;                     // 2 là đủ cho Render free (512MB RAM)

    @Value("${app.async.max-size:4}")
    private int maxSize;

    @Value("${app.async.queue-capacity:5000}")
    private int queueCapacity;

    private final AtomicLong lastRejectLog = new AtomicLong();

    @Bean(name = "taskExecutor")
    public ThreadPoolTaskExecutor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueCapacity); // hàng đợi đầy mới tạo thêm thread tới max
        executor.setRejectedExecutionHandler((task, pool) -> {
            long now = System.currentTimeMillis();
            long last = lastRejectLog.get();
            // Ghi log tối đa 10 giây một lần, tránh hàng nghìn dòng log lúc tải cao
            if (now - last > 10_000 && lastRejectLog.compareAndSet(last, now)) {
                log.warn("Hàng đợi event đầy ({} việc), event sẽ được gửi lại sau", pool.getQueue().size());
            }
            throw new RejectedExecutionException("Hàng đợi event đầy");
        });
        executor.setThreadNamePrefix("async-");
        // Tắt app (deploy mới): chờ các event đang xử lý chạy xong tối đa 20 giây
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        executor.initialize();
        return executor;
    }

    @Override
    public Executor getAsyncExecutor() {
        return taskExecutor();
    }

    /** Lỗi trong hàm @Async trả về void không có ai bắt: ghi log để còn biết (Sentry cũng nhận được) */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) -> log.error("Lỗi trong tác vụ bất đồng bộ {}", method.toGenericString(), ex);
    }
}