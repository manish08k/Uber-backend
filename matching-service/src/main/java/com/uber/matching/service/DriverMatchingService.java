package com.uber.matching.service;

import com.uber.common.config.KafkaTopics;
import com.uber.common.dto.LocationDto;
import com.uber.common.events.DriverMatchedEvent;
import com.uber.common.events.TripRequestEvent;
import com.uber.location.service.GeoSpatialService;
import com.uber.matching.algorithm.DriverScoringAlgorithm;
import com.uber.matching.algorithm.SurgePricingEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DriverMatchingService {

    private static final int SEARCH_RADIUS_KM = 5;
    private static final int MAX_CANDIDATES = 20;
    private static final int DRIVER_RESPONSE_TIMEOUT_SEC = 30;
    private static final int MAX_RETRY_ATTEMPTS = 3;
    private static final String PENDING_MATCH_PREFIX = "match:pending:";
    private static final String DRIVER_ACTIVE_PREFIX = "driver:active:";

    private final GeoSpatialService geoSpatialService;
    private final DriverScoringAlgorithm scoringAlgorithm;
    private final SurgePricingEngine surgePricingEngine;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(10);

    @KafkaListener(topics = KafkaTopics.TRIP_REQUESTS, groupId = "matching-service", concurrency = "5")
    public void handleTripRequest(TripRequestEvent event) {
        surgePricingEngine.recordRideRequest(
            event.getPickupLocation().getLatitude(),
            event.getPickupLocation().getLongitude()
        );
        initiateMatching(event, 0);
    }

    private void initiateMatching(TripRequestEvent event, int attempt) {
        if (attempt >= MAX_RETRY_ATTEMPTS) {
            handleMatchingFailure(event);
            return;
        }

        double searchRadius = SEARCH_RADIUS_KM * (1 + attempt * 0.5);
        List<GeoSpatialService.NearbyDriver> nearbyDrivers = geoSpatialService.findNearbyDrivers(
            event.getPickupLocation(), searchRadius, MAX_CANDIDATES
        );

        List<GeoSpatialService.NearbyDriver> availableDrivers = nearbyDrivers.stream()
            .filter(d -> isDriverAvailable(d.driverId()))
            .toList();

        if (availableDrivers.isEmpty()) {
            log.info("No drivers available for trip {}, attempt {}", event.getTripId(), attempt);
            scheduler.schedule(() -> initiateMatching(event, attempt + 1),
                5, TimeUnit.SECONDS);
            return;
        }

        Map<String, DriverScoringAlgorithm.DriverMetrics> metricsMap = fetchDriverMetrics(
            availableDrivers.stream().map(GeoSpatialService.NearbyDriver::driverId).toList()
        );

        List<DriverScoringAlgorithm.ScoredDriver> scored = scoringAlgorithm.scoreDrivers(
            availableDrivers, event.getPickupLocation(), metricsMap
        );

        offerTripToDrivers(event, scored, 0, attempt);
    }

    private void offerTripToDrivers(
        TripRequestEvent event,
        List<DriverScoringAlgorithm.ScoredDriver> candidates,
        int candidateIndex,
        int searchAttempt
    ) {
        if (candidateIndex >= candidates.size()) {
            initiateMatching(event, searchAttempt + 1);
            return;
        }

        DriverScoringAlgorithm.ScoredDriver driver = candidates.get(candidateIndex);

        if (!lockDriver(driver.driverId(), event.getTripId())) {
            offerTripToDrivers(event, candidates, candidateIndex + 1, searchAttempt);
            return;
        }

        storePendingMatch(event.getTripId(), driver.driverId());
        sendDriverOffer(event, driver);

        scheduler.schedule(() -> {
            if (isPendingMatch(event.getTripId())) {
                unlockDriver(driver.driverId());
                offerTripToDrivers(event, candidates, candidateIndex + 1, searchAttempt);
            }
        }, DRIVER_RESPONSE_TIMEOUT_SEC, TimeUnit.SECONDS);
    }

    public void confirmMatch(String tripId, String driverId) {
        if (!isPendingMatch(tripId)) return;

        clearPendingMatch(tripId);
        setDriverOnTrip(driverId, tripId);

        Object pendingData = redisTemplate.opsForHash().get(PENDING_MATCH_PREFIX + tripId, "event");
        if (pendingData == null) return;

        LocationDto driverLocation = geoSpatialService.getDriverLocation(driverId).orElse(null);
        if (driverLocation == null) return;

        DriverMatchedEvent matchedEvent = DriverMatchedEvent.builder()
            .tripId(tripId)
            .driverId(driverId)
            .matchedAt(Instant.now())
            .driverLocation(driverLocation)
            .build();

        kafkaTemplate.send(KafkaTopics.DRIVER_MATCHED, tripId, matchedEvent);
        log.info("Driver {} matched to trip {}", driverId, tripId);
    }

    private void sendDriverOffer(TripRequestEvent event, DriverScoringAlgorithm.ScoredDriver driver) {
        double surge = surgePricingEngine.calculateSurgeMultiplier(
            event.getPickupLocation().getLatitude(),
            event.getPickupLocation().getLongitude()
        );

        Map<String, Object> offer = new HashMap<>();
        offer.put("tripId", event.getTripId());
        offer.put("riderId", event.getRiderId());
        offer.put("pickupLocation", event.getPickupLocation());
        offer.put("dropoffLocation", event.getDropoffLocation());
        offer.put("surgeMultiplier", surge);
        offer.put("estimatedEarnings", calculateEstimatedEarnings(event, surge));

        kafkaTemplate.send("driver.offers." + driver.driverId(), event.getTripId(), offer);
    }

    private double calculateEstimatedEarnings(TripRequestEvent event, double surgeMultiplier) {
        double distanceKm = event.getPickupLocation().distanceTo(event.getDropoffLocation()) / 1000.0;
        double baseRate = 2.50;
        double perKmRate = 1.20;
        return (baseRate + (distanceKm * perKmRate)) * surgeMultiplier * 0.80;
    }

    private boolean isDriverAvailable(String driverId) {
        return Boolean.FALSE.equals(redisTemplate.hasKey(DRIVER_ACTIVE_PREFIX + driverId));
    }

    private boolean lockDriver(String driverId, String tripId) {
        Boolean result = redisTemplate.opsForValue().setIfAbsent(
            DRIVER_ACTIVE_PREFIX + driverId, tripId, Duration.ofSeconds(DRIVER_RESPONSE_TIMEOUT_SEC + 5)
        );
        return Boolean.TRUE.equals(result);
    }

    private void unlockDriver(String driverId) {
        redisTemplate.delete(DRIVER_ACTIVE_PREFIX + driverId);
    }

    private void setDriverOnTrip(String driverId, String tripId) {
        redisTemplate.opsForValue().set(DRIVER_ACTIVE_PREFIX + driverId, tripId, Duration.ofHours(4));
    }

    private void storePendingMatch(String tripId, String driverId) {
        redisTemplate.opsForHash().put(PENDING_MATCH_PREFIX + tripId, "driverId", driverId);
        redisTemplate.expire(PENDING_MATCH_PREFIX + tripId, Duration.ofMinutes(5));
    }

    private boolean isPendingMatch(String tripId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(PENDING_MATCH_PREFIX + tripId));
    }

    private void clearPendingMatch(String tripId) {
        redisTemplate.delete(PENDING_MATCH_PREFIX + tripId);
    }

    private void handleMatchingFailure(TripRequestEvent event) {
        log.error("Failed to match driver for trip {}", event.getTripId());
        Map<String, String> failEvent = Map.of(
            "tripId", event.getTripId(),
            "riderId", event.getRiderId(),
            "reason", "NO_DRIVERS_AVAILABLE"
        );
        kafkaTemplate.send("trip.matching.failed", event.getTripId(), failEvent);
    }

    private Map<String, DriverScoringAlgorithm.DriverMetrics> fetchDriverMetrics(List<String> driverIds) {
        Map<String, DriverScoringAlgorithm.DriverMetrics> metricsMap = new HashMap<>();
        for (String driverId : driverIds) {
            Map<Object, Object> data = redisTemplate.opsForHash().entries("driver:metrics:" + driverId);
            if (!data.isEmpty()) {
                metricsMap.put(driverId, new DriverScoringAlgorithm.DriverMetrics(
                    parseDouble(data.get("rating"), 4.5),
                    parseDouble(data.get("acceptanceRate"), 0.85),
                    parseInt(data.get("completedTrips"), 100),
                    parseDouble(data.get("waitMinutes"), 0.0),
                    false
                ));
            } else {
                metricsMap.put(driverId, DriverScoringAlgorithm.DriverMetrics.defaultMetrics());
            }
        }
        return metricsMap;
    }

    private double parseDouble(Object val, double def) {
        try { return val == null ? def : Double.parseDouble(val.toString()); } catch (Exception e) { return def; }
    }

    private int parseInt(Object val, int def) {
        try { return val == null ? def : Integer.parseInt(val.toString()); } catch (Exception e) { return def; }
    }
}
