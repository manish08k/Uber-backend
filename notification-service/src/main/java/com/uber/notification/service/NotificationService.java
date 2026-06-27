package com.uber.notification.service;

import com.uber.common.config.KafkaTopics;
import com.uber.common.events.*;
import com.uber.notification.handler.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final PushNotificationHandler pushHandler;
    private final SmsNotificationHandler smsHandler;
    private final SimpMessagingTemplate messagingTemplate;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @KafkaListener(topics = KafkaTopics.DRIVER_MATCHED, groupId = "notification-service")
    public void onDriverMatched(DriverMatchedEvent event) {
        sendToRider(event.getRiderId(), NotificationEvent.NotificationType.DRIVER_MATCHED,
            "Driver Found!",
            "Your driver is on the way. ETA: " + event.getEtaSeconds() / 60 + " min",
            Map.of("tripId", event.getTripId(), "driverId", event.getDriverId(),
                "eta", String.valueOf(event.getEtaSeconds()))
        );
    }

    @KafkaListener(topics = KafkaTopics.TRIP_STATUS, groupId = "notification-service")
    public void onTripStatusChange(TripStatusEvent event) {
        switch (event.getStatus()) {
            case DRIVER_ARRIVED -> sendToRider(event.getRiderId(),
                NotificationEvent.NotificationType.DRIVER_ARRIVING,
                "Driver Arrived", "Your driver is waiting for you",
                Map.of("tripId", event.getTripId()));

            case IN_PROGRESS -> {
                sendToRider(event.getRiderId(),
                    NotificationEvent.NotificationType.TRIP_STARTED,
                    "Trip Started", "Enjoy your ride!",
                    Map.of("tripId", event.getTripId()));
            }

            case COMPLETED -> {
                sendToRider(event.getRiderId(),
                    NotificationEvent.NotificationType.TRIP_COMPLETED,
                    "Trip Completed", "You have arrived at your destination",
                    Map.of("tripId", event.getTripId()));
                sendToDriver(event.getDriverId(),
                    NotificationEvent.NotificationType.RATING_REQUEST,
                    "Rate Your Rider", "How was your rider?",
                    Map.of("tripId", event.getTripId(), "riderId", event.getRiderId()));
            }

            case CANCELLED -> {
                if (event.getRiderId() != null) {
                    sendToRider(event.getRiderId(),
                        NotificationEvent.NotificationType.TRIP_CANCELLED,
                        "Trip Cancelled", "Your trip has been cancelled",
                        Map.of("tripId", event.getTripId()));
                }
            }
            default -> {}
        }
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_EVENTS, groupId = "notification-service")
    public void onPaymentEvent(PaymentEvent event) {
        if (event.getStatus() == PaymentEvent.PaymentStatus.CAPTURED) {
            sendToRider(event.getRiderId(),
                NotificationEvent.NotificationType.PAYMENT_PROCESSED,
                "Payment Successful",
                String.format("₹%.2f charged for your trip", event.getAmount()),
                Map.of("tripId", event.getTripId(), "amount", event.getAmount().toString())
            );
        }
    }

    @KafkaListener(topics = KafkaTopics.NOTIFICATIONS, groupId = "notification-service")
    public void handleDirectNotification(NotificationEvent event) {
        dispatch(event);
    }

    private void sendToRider(String riderId, NotificationEvent.NotificationType type,
                              String title, String body, Map<String, String> data) {
        NotificationEvent event = NotificationEvent.builder()
            .notificationId(UUID.randomUUID().toString())
            .recipientId(riderId)
            .recipientType(NotificationEvent.RecipientType.RIDER)
            .type(type)
            .title(title)
            .body(body)
            .data(data)
            .createdAt(Instant.now())
            .build();
        dispatch(event);
    }

    private void sendToDriver(String driverId, NotificationEvent.NotificationType type,
                               String title, String body, Map<String, String> data) {
        NotificationEvent event = NotificationEvent.builder()
            .notificationId(UUID.randomUUID().toString())
            .recipientId(driverId)
            .recipientType(NotificationEvent.RecipientType.DRIVER)
            .type(type)
            .title(title)
            .body(body)
            .data(data)
            .createdAt(Instant.now())
            .build();
        dispatch(event);
    }

    private void dispatch(NotificationEvent event) {
        messagingTemplate.convertAndSendToUser(
            event.getRecipientId(),
            "/queue/notifications",
            event
        );

        try {
            pushHandler.send(event);
        } catch (Exception e) {
            log.warn("Push notification failed for {}: {}", event.getRecipientId(), e.getMessage());
        }

        if (shouldSendSms(event.getType())) {
            try {
                smsHandler.send(event);
            } catch (Exception e) {
                log.warn("SMS notification failed for {}: {}", event.getRecipientId(), e.getMessage());
            }
        }
    }

    private boolean shouldSendSms(NotificationEvent.NotificationType type) {
        return type == NotificationEvent.NotificationType.DRIVER_MATCHED
            || type == NotificationEvent.NotificationType.TRIP_COMPLETED;
    }
}
