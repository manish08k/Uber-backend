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
public class TripStatusEvent {
    private String tripId;
    private String driverId;
    private String riderId;
    private TripStatus status;
    private LocationDto currentLocation;
    private Instant timestamp;

    public enum TripStatus {
        REQUESTED, DRIVER_ASSIGNED, DRIVER_ARRIVING, DRIVER_ARRIVED,
        IN_PROGRESS, COMPLETED, CANCELLED
    }
}
