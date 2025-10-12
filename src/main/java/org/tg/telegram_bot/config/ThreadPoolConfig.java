package org.tg.telegram_bot.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
public class ThreadPoolConfig {
    @Value("${bot.pool.core-size:4}")
    private int corePoolSize;
    @Value("${bot.pool.max-size:16}")
    private int maxPoolSize;
    @Value("${bot.pool.queue-capacity:50}")
    private int queueCapacity;
    @Value("${bot.pool.thread-name-prefix:bot-exec-}")
    private String threadPoolNamePrefix;

    @Bean
    public Executor botExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix(threadPoolNamePrefix);
        executor.initialize();
        return executor;
    }
}
