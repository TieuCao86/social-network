package com.socialnetwork.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Bật @Async: @ApplicationModuleListener chạy listener ở thread riêng,
 * sau khi transaction phát event đã commit.
 *
 * <p>Khai báo rõ executor tên "taskExecutor": WebSocket cũng tạo vài executor riêng,
 * nếu không có bean này Spring không biết chọn cái nào và rơi về SimpleAsyncTaskExecutor
 * (mỗi event một thread mới, không giới hạn) → listener lúc nhanh lúc chậm, test chờ event dễ fail.
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    @Bean(name = "taskExecutor")
    public ThreadPoolTaskExecutor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);          // đủ cho Render free (512MB RAM)
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(500);       // hàng đợi đầy mới tạo thêm thread tới max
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