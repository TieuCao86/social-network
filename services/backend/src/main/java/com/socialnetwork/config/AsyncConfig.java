package com.socialnetwork.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Bật @Async: @ApplicationModuleListener chạy listener ở thread riêng,
 * sau khi transaction phát event đã commit.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
