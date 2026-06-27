package com.uber.driver.service;

import com.uber.common.config.KafkaTopics;
import com.uber.common.dto.LocationDto;
import com.uber.common.events.LocationUpdateEvent;
import com.uber.driver.entity.Driver;
import com.uber.driver.repository.DriverRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DriverService {

    private static final String DRIVER_STATUS_PREFIX = "driver:status:";
    private static final String DRIVER_METRICS_PREFIX = "driver:metrics:";

    private final DriverRepository driverRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final RedisTemplate<String, Object> redisTemplate;

    @Transactional
    public Driver register(Driver driver) {
        driver.setId(UUID.randomUUID().toString());
        driver.setStatus(Driver.DriverStatus.OFFLINE);
        return driverRepository.save(driver);
    }

    @Transactional
    public Driver goOnline(String driverId) {
        Driver driver = getDriver(driverId);
        if (driver.getStatus() == Driver.DriverStatus.SUSPENDED) {
            throw new IllegalStateException("Suspended driver cannot go online");
        }
        driver.setStatus(Driver.DriverStatus.ONLINE);
        driver = driverRepository.save(driver);
        redisTemplate.opsForValue().set(DRIVER_STATUS_PREFIX + driverId, "ONLINE");
        return driver;
    }

    @Transactional
    public Driver goOffline(String driverId) {
        Driver driver = getDriver(driverId);
        driver.setStatus(Driver.DriverStatus.OFFLINE);
        driver = driverRepository.save(driver);
        redisTemplate.delete(DRIVER_STATUS_PREFIX + driverId);
        publishLocationRemoval(driverId);
        return driver;
    }

    public void updateLocation(String driverId, LocationDto location) {
        LocationUpdateEvent event = LocationUpdateEvent.builder()
            .entityId(driverId)
            .entityType(LocationUpdateEvent.EntityType.DRIVER)
            .location(location)
            .timestamp(Instant.now())
            .build();

        kafkaTemplate.send(KafkaTopics.LOCATION_UPDATES, driverId, event);
    }

    public void acceptTrip(String driverId, String tripId) {
        kafkaTemplate.send("driver.trip.accepted", tripId,
            java.util.Map.of("driverId", driverId, "tripId", tripId));
    }

    public void declineTrip(String driverId, String tripId) {
        updateAcceptanceRate(driverId, false);
        kafkaTemplate.send("driver.trip.declined", tripId,
            java.util.Map.of("driverId", driverId, "tripId", tripId));
    }

    @Transactional
    public void updateRating(String driverId, int newRating) {
        Driver driver = getDriver(driverId);
        double currentRating = driver.getAverageRating();
        int totalTrips = driver.getTotalTrips();
        double updatedRating = ((currentRating * totalTrips) + newRating) / (totalTrips + 1);
        driver.setAverageRating(Math.round(updatedRating * 10.0) / 10.0);
        driverRepository.save(driver);
        syncMetricsToRedis(driver);
    }

    @Transactional
    public void incrementTrips(String driverId) {
        Driver driver = getDriver(driverId);
        driver.setTotalTrips(driver.getTotalTrips() + 1);
        driverRepository.save(driver);
        syncMetricsToRedis(driver);
    }

    private void updateAcceptanceRate(String driverId, boolean accepted) {
        String key = "driver:acceptance:" + driverId;
        String totalKey = "driver:offers:" + driverId;
        if (accepted) redisTemplate.opsForValue().increment(key);
        redisTemplate.opsForValue().increment(totalKey);

        Long acceptedCount = getLong(key);
        Long totalCount = getLong(totalKey);

        if (totalCount != null && totalCount > 0) {
            double rate = (double) (acceptedCount == null ? 0 : acceptedCount) / totalCount;
            redisTemplate.opsForHash().put(DRIVER_METRICS_PREFIX + driverId, "acceptanceRate", String.valueOf(rate));
        }
    }

    private void syncMetricsToRedis(Driver driver) {
        String key = DRIVER_METRICS_PREFIX + driver.getId();
        redisTemplate.opsForHash().put(key, "rating", String.valueOf(driver.getAverageRating()));
        redisTemplate.opsForHash().put(key, "completedTrips", String.valueOf(driver.getTotalTrips()));
        redisTemplate.opsForHash().put(key, "acceptanceRate", String.valueOf(driver.getAcceptanceRate()));
        redisTemplate.expire(key, Duration.ofHours(24));
    }

    private void publishLocationRemoval(String driverId) {
        LocationUpdateEvent event = LocationUpdateEvent.builder()
            .entityId(driverId)
            .entityType(LocationUpdateEvent.EntityType.DRIVER)
            .location(LocationDto.builder().latitude(0).longitude(0).timestamp(0).build())
            .timestamp(Instant.now())
            .build();
        kafkaTemplate.send(KafkaTopics.DRIVER_AVAILABILITY, driverId, event);
    }

    private Driver getDriver(String driverId) {
        return driverRepository.findById(driverId)
            .orElseThrow(() -> new RuntimeException("Driver not found: " + driverId));
    }

    private Long getLong(String key) {
        Object val = redisTemplate.opsForValue().get(key);
        return val == null ? null : Long.parseLong(val.toString());
    }
}
