package com.uber.matching.algorithm;

import com.uber.common.dto.LocationDto;
import com.uber.location.service.GeoSpatialService;
import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class DriverScoringAlgorithm {

    private static final double WEIGHT_DISTANCE = 0.40;
    private static final double WEIGHT_RATING = 0.25;
    private static final double WEIGHT_ACCEPTANCE_RATE = 0.15;
    private static final double WEIGHT_TRIP_COUNT = 0.10;
    private static final double WEIGHT_WAIT_TIME = 0.10;

    private static final double MAX_DISTANCE_KM = 10.0;
    private static final double MAX_WAIT_TIME_MINUTES = 30.0;

    public List<ScoredDriver> scoreDrivers(
        List<GeoSpatialService.NearbyDriver> candidates,
        LocationDto riderLocation,
        Map<String, DriverMetrics> metricsMap
    ) {
        return candidates.stream()
            .map(candidate -> {
                DriverMetrics metrics = metricsMap.getOrDefault(
                    candidate.driverId(), DriverMetrics.defaultMetrics()
                );
                double score = computeScore(candidate, metrics);
                return new ScoredDriver(candidate.driverId(), candidate.location(), candidate.distanceKm(), score, metrics);
            })
            .sorted(Comparator.comparingDouble(ScoredDriver::score).reversed())
            .collect(Collectors.toList());
    }

    private double computeScore(GeoSpatialService.NearbyDriver driver, DriverMetrics metrics) {
        double distanceScore = Math.max(0, 1.0 - (driver.distanceKm() / MAX_DISTANCE_KM));
        double ratingScore = (metrics.rating() - 1.0) / 4.0;
        double acceptanceScore = metrics.acceptanceRate();
        double tripCountScore = Math.min(1.0, metrics.completedTrips() / 1000.0);
        double waitTimeScore = Math.max(0, 1.0 - (metrics.currentWaitMinutes() / MAX_WAIT_TIME_MINUTES));

        return (WEIGHT_DISTANCE * distanceScore)
            + (WEIGHT_RATING * ratingScore)
            + (WEIGHT_ACCEPTANCE_RATE * acceptanceScore)
            + (WEIGHT_TRIP_COUNT * tripCountScore)
            + (WEIGHT_WAIT_TIME * waitTimeScore);
    }

    public record ScoredDriver(
        String driverId,
        LocationDto location,
        double distanceKm,
        double score,
        DriverMetrics metrics
    ) {}

    public record DriverMetrics(
        double rating,
        double acceptanceRate,
        int completedTrips,
        double currentWaitMinutes,
        boolean isPreferred
    ) {
        public static DriverMetrics defaultMetrics() {
            return new DriverMetrics(4.5, 0.85, 100, 0.0, false);
        }
    }
}
