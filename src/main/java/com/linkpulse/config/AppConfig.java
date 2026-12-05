package com.linkpulse.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import java.time.Clock;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class AppConfig {

    /** One clock for the whole app, so tests can replace it with a fixed time. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Thread pool used by @Async click recording. If the queue is full we drop the click
     * (DiscardPolicy) instead of slowing the redirect: a redirect must never wait for analytics.
     */
    @Bean(name = "clickExecutor")
    public ThreadPoolTaskExecutor clickExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(2);
        ex.setMaxPoolSize(4);
        ex.setQueueCapacity(10_000);
        ex.setThreadNamePrefix("click-");
        ex.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        ex.setWaitForTasksToCompleteOnShutdown(true);
        ex.setAwaitTerminationSeconds(10);
        return ex;
    }

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI().info(new Info()
                .title("LinkPulse API")
                .version("1.0.0")
                .description("URL shortener with Redis caching, token-bucket rate limiting and click analytics."));
    }
}
