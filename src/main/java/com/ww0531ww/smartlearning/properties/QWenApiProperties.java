package com.ww0531ww.smartlearning.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "qwen-api")
public class QWenApiProperties {
    private String apiKey;
    private String baseUrl;
    private String modelName;
    private Double temperature;
}
