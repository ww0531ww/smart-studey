package com.ww0531ww.smartlearning.config;

import com.ww0531ww.smartlearning.properties.QWenApiProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
@EnableConfigurationProperties(QWenApiProperties.class)
public class WebClientConfiguration {

    @Bean
    public WebClient webClient(QWenApiProperties qWenApiProperties) {
        return WebClient.builder()
                .baseUrl(qWenApiProperties.getBaseUrl())
                .defaultHeader("Authorization", "Bearer " + qWenApiProperties.getApiKey())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}
