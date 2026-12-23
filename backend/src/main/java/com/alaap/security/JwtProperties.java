package com.alaap.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "alaap.security.jwt")
public record JwtProperties(
        String userSecret,
        String adminSecret,
        long accessTtlSeconds,
        long refreshTtlSeconds
) {
}
