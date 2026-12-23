package com.alaap.modules.notification.service;

import com.alaap.modules.notification.entity.Notification;
import com.alaap.modules.notification.repository.NotificationRepository;
import com.alaap.modules.user.entity.User;
import com.alaap.modules.user.entity.UserFcmToken;
import com.alaap.modules.user.repository.UserFcmTokenRepository;
import com.alaap.modules.user.repository.UserRepository;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.Message;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.FileInputStream;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final UserFcmTokenRepository fcmTokenRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @Value("${alaap.fcm.enabled:false}")
    private boolean fcmEnabled;

    @Value("${alaap.fcm.credentials-path:}")
    private String fcmCredentialsPath;

    private boolean firebaseInitialized = false;

    @PostConstruct
    void initFirebase() {
        if (!fcmEnabled || fcmCredentialsPath == null || fcmCredentialsPath.isBlank()) {
            log.info("FCM push notifications disabled (set FCM_ENABLED=true and FCM_CREDENTIALS_PATH to enable)");
            return;
        }
        try (FileInputStream stream = new FileInputStream(fcmCredentialsPath)) {
            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseOptions options = FirebaseOptions.builder()
                        .setCredentials(GoogleCredentials.fromStream(stream))
                        .build();
                FirebaseApp.initializeApp(options);
            }
            firebaseInitialized = true;
            log.info("Firebase Cloud Messaging initialized successfully");
        } catch (Exception ex) {
            log.warn("Could not initialize Firebase Cloud Messaging: {}", ex.getMessage());
        }
    }

    public record NotificationDto(
            UUID id,
            String type,
            String title,
            String body,
            Map<String, Object> metadata,
            boolean read,
            Instant createdAt
    ) {}

    @Async
    @Transactional
    public void notifyUser(UUID userId, String type, String title, String body, Map<String, Object> metadata) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || user.getStatus() != User.UserStatus.ACTIVE) {
            return;
        }
        Map<String, Object> safeMeta = metadata != null ? metadata : Map.of();
        Notification saved = notificationRepository.save(Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .body(body)
                .metadata(safeMeta)
                .build());

        NotificationDto dto = toDto(saved);
        messagingTemplate.convertAndSendToUser(userId.toString(), "/queue/notifications", dto);
        sendFcmPush(userId, type, title, body, safeMeta);
    }

    private void sendFcmPush(UUID userId, String type, String title, String body, Map<String, Object> metadata) {
        if (!firebaseInitialized) {
            return;
        }
        List<UserFcmToken> tokens = fcmTokenRepository.findByUserIdAndActiveTrue(userId);
        for (UserFcmToken token : tokens) {
            try {
                Message.Builder builder = Message.builder()
                        .setToken(token.getToken())
                        .setNotification(com.google.firebase.messaging.Notification.builder()
                                .setTitle(title)
                                .setBody(body)
                                .build())
                        .putData("type", type);
                metadata.forEach((k, v) -> {
                    if (v != null) builder.putData(k, v.toString());
                });
                FirebaseMessaging.getInstance().send(builder.build());
            } catch (Exception ex) {
                log.debug("FCM send failed for token {}: {}", token.getId(), ex.getMessage());
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<NotificationDto> list(UUID userId, Pageable pageable) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markRead(UUID userId, UUID notificationId) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            if (n.getUser().getId().equals(userId)) {
                n.setRead(true);
                notificationRepository.save(n);
            }
        });
    }

    @Transactional
    public int markAllRead(UUID userId) {
        return notificationRepository.markAllRead(userId);
    }

    private NotificationDto toDto(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getBody(),
                n.getMetadata(), n.isRead(), n.getCreatedAt());
    }
}
