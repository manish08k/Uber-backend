package com.uber.common.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.uber.common.dto.LocationDto;
import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class DriverMatchedEvent {
    private String tripId;
    private String driverId;
    private String riderId;
    private LocationDto driverLocation;
    private int etaSeconds;
    private double fareEstimate;
    private Instant matchedAt;
}
