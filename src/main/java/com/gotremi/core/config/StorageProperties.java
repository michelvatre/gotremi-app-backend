package com.gotremi.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Configuration
@ConfigurationProperties(prefix = "cloud.r2")
public class StorageProperties {

    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucketName;
    private String region = "auto";
    private String publicUrlBase;
    private int presignedUrlDurationMinutes = 60;
    private int presignedUploadDurationMinutes = 15;
    private Map<String, CategoryProperties> categories = new HashMap<>();

    @Data
    public static class CategoryProperties {
        private List<String> allowedMimes;
        private long maxSizeMb = 10;
        private boolean forcePrivate = false;
    }
}
