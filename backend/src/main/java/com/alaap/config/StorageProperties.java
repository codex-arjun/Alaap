package com.alaap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "alaap.storage")
public record StorageProperties(
        String endpoint,
        String publicUrl,
        String accessKey,
        String secretKey,
        String bucket,
        String region
) {
}
