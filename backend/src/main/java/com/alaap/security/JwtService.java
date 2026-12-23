package com.alaap.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey userKey;
    private final SecretKey adminKey;
    private final long accessTtlSeconds;
    private final long refreshTtlSeconds;

    public JwtService(JwtProperties props) {
        this.userKey = buildKey(props.userSecret(), "JWT_USER_SECRET");
        this.adminKey = buildKey(props.adminSecret(), "JWT_ADMIN_SECRET");
        this.accessTtlSeconds = props.accessTtlSeconds() > 0 ? props.accessTtlSeconds() : 900;
        this.refreshTtlSeconds = props.refreshTtlSeconds() > 0 ? props.refreshTtlSeconds() : 2_592_000;
    }

    private SecretKey buildKey(String rawSecret, String name) {
        if (rawSecret == null || rawSecret.length() < 32) {
            throw new IllegalStateException(name + " must be configured and at least 32 characters long");
        }
        return Keys.hmacShaKeyFor(rawSecret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateUserAccessToken(UUID userId, String username, UUID sessionId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer("alaap-api")
                .subject(userId.toString())
                .claim("username", username)
                .claim("role", "USER")
                .claim("type", "USER")
                .claim("sid", sessionId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(accessTtlSeconds)))
                .signWith(userKey)
                .compact();
    }

    public String generateAdminAccessToken(UUID adminId, String username, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer("alaap-admin")
                .subject(adminId.toString())
                .claim("username", username)
                .claim("role", role)
                .claim("type", "ADMIN")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(accessTtlSeconds * 2)))
                .signWith(adminKey)
                .compact();
    }

    public Optional<AlaapPrincipal> parseUserToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(userKey)
                    .requireIssuer("alaap-api")
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(new AlaapPrincipal(
                    UUID.fromString(claims.getSubject()),
                    claims.get("username", String.class),
                    claims.get("role", String.class),
                    "USER"
            ));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public Optional<AlaapPrincipal> parseAdminToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(adminKey)
                    .requireIssuer("alaap-admin")
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(new AlaapPrincipal(
                    UUID.fromString(claims.getSubject()),
                    claims.get("username", String.class),
                    claims.get("role", String.class),
                    "ADMIN"
            ));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public long getAccessTtlSeconds() {
        return accessTtlSeconds;
    }

    public long getRefreshTtlSeconds() {
        return refreshTtlSeconds;
    }
}
