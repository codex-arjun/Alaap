package com.alaap.modules.presence;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class PresenceService {

    private static final String ONLINE_PREFIX = "presence:online:";
    private static final String ONLINE_SET = "presence:online_users";
    private static final Duration ONLINE_TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;

    // Fallback in-memory set when Redis is unavailable (e.g., tests)
    private final Set<UUID> localOnline = ConcurrentHashMap.newKeySet();

    public void markOnline(UUID userId) {
        try {
            redisTemplate.opsForValue().set(ONLINE_PREFIX + userId, Instant.now().toString(), ONLINE_TTL);
            redisTemplate.opsForSet().add(ONLINE_SET, userId.toString());
        } catch (Exception ex) {
            localOnline.add(userId);
        }
    }

    public void heartbeat(UUID userId) {
        markOnline(userId);
    }

    public void markOffline(UUID userId) {
        try {
            redisTemplate.delete(ONLINE_PREFIX + userId);
            redisTemplate.opsForSet().remove(ONLINE_SET, userId.toString());
        } catch (Exception ex) {
            localOnline.remove(userId);
        }
    }

    public boolean isOnline(UUID userId) {
        try {
            Boolean exists = redisTemplate.hasKey(ONLINE_PREFIX + userId);
            return Boolean.TRUE.equals(exists);
        } catch (Exception ex) {
            return localOnline.contains(userId);
        }
    }

    public long countOnlineUsers() {
        try {
            Set<String> members = redisTemplate.opsForSet().members(ONLINE_SET);
            if (members == null || members.isEmpty()) {
                return 0;
            }
            long active = 0;
            for (String m : members) {
                if (Boolean.TRUE.equals(redisTemplate.hasKey(ONLINE_PREFIX + m))) {
                    active++;
                } else {
                    redisTemplate.opsForSet().remove(ONLINE_SET, m);
                }
            }
            return active;
        } catch (Exception ex) {
            return localOnline.size();
        }
    }

    public void broadcastPresence(UUID userId, boolean online, Set<UUID> recipientIds) {
        Map<String, Object> payload = Map.of(
                "userId", userId.toString(),
                "online", online,
                "timestamp", Instant.now().toString()
        );
        for (UUID recipientId : recipientIds) {
            messagingTemplate.convertAndSendToUser(recipientId.toString(), "/queue/presence", payload);
        }
    }
}
