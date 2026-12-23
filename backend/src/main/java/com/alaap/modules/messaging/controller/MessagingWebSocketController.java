package com.alaap.modules.messaging.controller;

import com.alaap.modules.messaging.dto.MessagingDtos.*;
import com.alaap.modules.messaging.service.MessagingService;
import com.alaap.modules.presence.PresenceService;
import com.alaap.security.AlaapPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class MessagingWebSocketController {

    private final MessagingService messagingService;
    private final PresenceService presenceService;

    @MessageMapping("/chat.send")
    public void handleSend(@Payload SendMessageRequest request, Authentication auth) {
        AlaapPrincipal principal = (AlaapPrincipal) auth.getPrincipal();
        messagingService.sendMessage(principal.id(), request);
    }

    @MessageMapping("/chat.receipt")
    public void handleReceipt(@Payload ReceiptRequest request, Authentication auth) {
        AlaapPrincipal principal = (AlaapPrincipal) auth.getPrincipal();
        messagingService.updateReceipt(principal.id(), request);
    }

    @MessageMapping("/chat.typing")
    public void handleTyping(@Payload TypingEvent event, Authentication auth) {
        AlaapPrincipal principal = (AlaapPrincipal) auth.getPrincipal();
        messagingService.sendTypingIndicator(principal.id(), event);
    }

    @MessageMapping("/presence.heartbeat")
    public void handleHeartbeat(Authentication auth) {
        AlaapPrincipal principal = (AlaapPrincipal) auth.getPrincipal();
        presenceService.heartbeat(principal.id());
    }
}
