package com.uber.notification.handler;

import com.uber.common.events.NotificationEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
public class PushNotificationHandler {

    @Value("${fcm.server.key:fcm_key_placeholder}")
    private String fcmServerKey;

    private static final String FCM_URL = "https://fcm.googleapis.com/fcm/send";
    private final RestTemplate restTemplate = new RestTemplate();

    public void send(NotificationEvent event) {
        String deviceToken = resolveDeviceToken(event.getRecipientId());
        if (deviceToken == null) return;

        Map<String, Object> payload = Map.of(
            "to", deviceToken,
            "notification", Map.of(
                "title", event.getTitle(),
                "body", event.getBody(),
                "sound", "default"
            ),
            "data", event.getData() != null ? event.getData() : Map.of(),
            "priority", "high"
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "key=" + fcmServerKey);

        try {
            restTemplate.exchange(FCM_URL, HttpMethod.POST, new HttpEntity<>(payload, headers), String.class);
            log.debug("Push sent to {}", event.getRecipientId());
        } catch (Exception e) {
            log.error("FCM push failed for {}: {}", event.getRecipientId(), e.getMessage());
            throw e;
        }
    }

    private String resolveDeviceToken(String userId) {
        return null;
    }
}
