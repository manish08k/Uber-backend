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
public class LocationUpdateEvent {
    private String entityId;
    private EntityType entityType;
    private LocationDto location;
    private double speedKmh;
    private double bearing;
    private String tripId;
    private Instant timestamp;

    public enum EntityType {
        DRIVER, RIDER
    }
}
