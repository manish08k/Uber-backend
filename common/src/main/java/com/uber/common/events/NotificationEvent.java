package com.uber.common.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class NotificationEvent {
    private String notificationId;
    private String recipientId;
    private RecipientType recipientType;
    private NotificationType type;
    private String title;
    private String body;
    private Map<String, String> data;
    private NotificationChannel channel;
    private Instant createdAt;

    public enum RecipientType { DRIVER, RIDER }

    public enum NotificationType {
        TRIP_REQUEST, DRIVER_MATCHED, DRIVER_ARRIVING, TRIP_STARTED,
        TRIP_COMPLETED, PAYMENT_PROCESSED, TRIP_CANCELLED, RATING_REQUEST
    }

    public enum NotificationChannel {
        PUSH, SMS, EMAIL, WEBSOCKET
    }
}
