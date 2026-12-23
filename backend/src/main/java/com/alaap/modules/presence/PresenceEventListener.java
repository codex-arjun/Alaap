package com.alaap.modules.presence;

import com.alaap.modules.connection.service.ConnectionService;
import com.alaap.modules.user.repository.UserRepository;
import com.alaap.security.AlaapPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PresenceEventListener {

    private final PresenceService presenceService;
    private final ConnectionService connectionService;
    private final UserRepository userRepository;

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        extractPrincipal(event.getUser()).ifPresent(p -> {
            presenceService.markOnline(p.id());
            updateLastActive(p.id());
            Set<UUID> contacts = connectionService.getConnectedUserIds(p.id());
            presenceService.broadcastPresence(p.id(), true, contacts);
        });
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        extractPrincipal(event.getUser()).ifPresent(p -> {
            presenceService.markOffline(p.id());
            updateLastActive(p.id());
            Set<UUID> contacts = connectionService.getConnectedUserIds(p.id());
            presenceService.broadcastPresence(p.id(), false, contacts);
        });
    }

    private void updateLastActive(UUID userId) {
        userRepository.findById(userId).ifPresent(u -> {
            u.setLastActiveAt(Instant.now());
            userRepository.save(u);
        });
    }

    private java.util.Optional<AlaapPrincipal> extractPrincipal(java.security.Principal user) {
        if (user instanceof Authentication auth && auth.getPrincipal() instanceof AlaapPrincipal p) {
            return java.util.Optional.of(p);
        }
        return java.util.Optional.empty();
    }
}
