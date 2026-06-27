package com.uber.common.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.uber.common.dto.LocationDto;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TripRequestEvent {
    private String eventId = UUID.randomUUID().toString();
    private String tripId;
    private String riderId;
    private LocationDto pickupLocation;
    private LocationDto dropoffLocation;
    private String vehicleType;
    private Instant requestedAt;
}

