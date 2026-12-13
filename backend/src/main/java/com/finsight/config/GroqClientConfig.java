package com.finsight.config;

import java.time.Duration;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

/**
 * Configures HTTP timeouts on Spring's {@link org.springframework.web.client.RestClient.Builder}.
 */
@Configuration
public class GroqClientConfig {

    @Bean
    RestClientCustomizer groqTimeoutCustomizer(FinSightProperties properties) {
        return builder -> {
            SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
            Duration timeout = Duration.ofMillis(properties.getAi().getGroq().getTimeoutMs());
            requestFactory.setConnectTimeout(timeout);
            requestFactory.setReadTimeout(timeout);
            builder.requestFactory(requestFactory);
        };
    }
}
