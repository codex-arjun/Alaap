package com.alaap;

import com.alaap.config.StompAuthChannelInterceptor;
import com.alaap.modules.calling.service.SfuMediaService;
import com.alaap.security.JwtProperties;
import com.alaap.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class WebSocketAndSecurityTests {

    @Autowired private StompAuthChannelInterceptor interceptor;
    @Autowired private JwtService jwtService;
    @Autowired private SfuMediaService sfuMediaService;

    @Test
    void stompConnectRejectsMissingToken() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLeaveMutable(true);
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(msg, null))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("Missing Authorization");
    }

    @Test
    void stompConnectRejectsAdminToken() {
        String adminToken = jwtService.generateAdminAccessToken(UUID.randomUUID(), "admin", "SUPER_ADMIN");
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer " + adminToken);
        accessor.setLeaveMutable(true);
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(msg, null))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("Invalid or expired");
    }

    @Test
    void stompConnectAuthenticatesValidUserJwt() {
        UUID userId = UUID.randomUUID();
        String userToken = jwtService.generateUserAccessToken(userId, "stomp_user", UUID.randomUUID());
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", "Bearer " + userToken);
        accessor.setLeaveMutable(true);
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(msg, null);
        assertThat(result).isNotNull();
        StompHeaderAccessor out = StompHeaderAccessor.wrap(result);
        assertThat(out.getUser()).isNotNull();
        assertThat(out.getUser().getName()).isEqualTo(userId.toString());
    }

    @Test
    void sfuExtensionPointDefaultsToDisabledGracefully() {
        assertThat(sfuMediaService.isEnabled()).isFalse();
        assertThatThrownBy(() -> sfuMediaService.createRoomJoinToken(UUID.randomUUID(), UUID.randomUUID(), "Test", true))
                .hasMessageContaining("SFU");
    }
}
