package com.alaap.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;

    @Value("${alaap.security.rate-limit.auth-requests-per-minute:20}")
    private int authLimitPerMinute;

    @Value("${alaap.security.rate-limit.api-requests-per-minute:120}")
    private int apiLimitPerMinute;

    // In-memory fallback window when Redis is temporarily unavailable (e.g., local tests)
    private final Map<String, WindowCounter> fallbackCounters = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator/")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/ws");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean isAuth = path.startsWith("/api/v1/auth/") || path.startsWith("/api/v1/admin/auth/");
        int limit = isAuth ? authLimitPerMinute : apiLimitPerMinute;
        String bucket = isAuth ? "auth" : "api";
        String clientIp = extractClientIp(request);
        String key = "rl:" + bucket + ":" + clientIp;

        if (!isAllowed(key, limit)) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(),
                    ApiResponse.error("RATE_LIMIT_EXCEEDED", "Too many requests. Please slow down."));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isAllowed(String key, int limit) {
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, Duration.ofMinutes(1));
            }
            return count == null || count <= limit;
        } catch (Exception ex) {
            long nowMinute = System.currentTimeMillis() / 60_000L;
            WindowCounter counter = fallbackCounters.compute(key, (k, existing) -> {
                if (existing == null || existing.minute != nowMinute) {
                    return new WindowCounter(nowMinute, new AtomicInteger(1));
                }
                existing.count.incrementAndGet();
                return existing;
            });
            return counter.count.get() <= limit;
        }
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }

    private record WindowCounter(long minute, AtomicInteger count) {}
}
