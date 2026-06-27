package com.uber.common.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentEvent {
    private String paymentId;
    private String tripId;
    private String riderId;
    private String driverId;
    private BigDecimal amount;
    private PaymentStatus status;
    private String paymentMethod;
    private Instant processedAt;

    public enum PaymentStatus {
        INITIATED, AUTHORIZED, CAPTURED, FAILED, REFUNDED
    }
}
