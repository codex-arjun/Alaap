package com.alaap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "alaap.webrtc")
public record WebRtcProperties(
        String stunUrls,
        String turnUrls,
        String turnSharedSecret,
        long turnCredentialTtlSeconds
) {
}
