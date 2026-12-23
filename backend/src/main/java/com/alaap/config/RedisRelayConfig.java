package com.alaap.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Enables cross-instance WebSocket fan-out over Redis Pub/Sub when deploying multiple
 * Alaap backend replicas behind a load balancer.
 * Enable via: alaap.realtime.redis-relay.enabled=true
 */
@Slf4j
@Configuration
@ConditionalOnProperty(prefix = "alaap.realtime.redis-relay", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisRelayConfig {

    public static final String RELAY_TOPIC = "alaap:ws:relay";

    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    @Bean
    public ChannelTopic alaapRelayTopic() {
        return new ChannelTopic(RELAY_TOPIC);
    }

    @Bean
    public RedisMessageListenerContainer redisRelayContainer(RedisConnectionFactory factory,
                                                             ChannelTopic alaapRelayTopic) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        container.addMessageListener(new RelayMessageListener(), alaapRelayTopic);
        return container;
    }

    private class RelayMessageListener implements MessageListener {
        @Override
        @SuppressWarnings("unchecked")
        public void onMessage(Message message, byte[] pattern) {
            try {
                String json = new String(message.getBody(), StandardCharsets.UTF_8);
                Map<String, Object> envelope = objectMapper.readValue(json, Map.class);
                String userId = (String) envelope.get("userId");
                String destination = (String) envelope.get("destination");
                Object payload = envelope.get("payload");
                if (userId != null && destination != null && payload != null) {
                    messagingTemplate.convertAndSendToUser(userId, destination, payload);
                }
            } catch (Exception ex) {
                log.warn("Failed to process Redis WS relay message: {}", ex.getMessage());
            }
        }
    }
}
