package com.uber.matching.algorithm;

import com.uber.common.dto.GeoHashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class SurgePricingEngine {

    private static final String DEMAND_PREFIX = "surge:demand:";
    private static final String SUPPLY_PREFIX = "surge:supply:";
    private static final String SURGE_PREFIX = "surge:multiplier:";
    private static final int GEOHASH_PRECISION = 5;

    private static final double MIN_MULTIPLIER = 1.0;
    private static final double MAX_MULTIPLIER = 8.0;
    private static final double SURGE_THRESHOLD = 1.5;

    private final RedisTemplate<String, Object> redisTemplate;

    public void recordRideRequest(double latitude, double longitude) {
        String geoHash = GeoHashUtil.encode(latitude, longitude, GEOHASH_PRECISION);
        String key = DEMAND_PREFIX + geoHash;
        redisTemplate.opsForValue().increment(key);
        redisTemplate.expire(key, Duration.ofMinutes(5));
    }

    public void recordAvailableDriver(double latitude, double longitude) {
        String geoHash = GeoHashUtil.encode(latitude, longitude, GEOHASH_PRECISION);
        String key = SUPPLY_PREFIX + geoHash;
        redisTemplate.opsForValue().increment(key);
        redisTemplate.expire(key, Duration.ofMinutes(5));
    }

    public double calculateSurgeMultiplier(double latitude, double longitude) {
        String geoHash = GeoHashUtil.encode(latitude, longitude, GEOHASH_PRECISION);
        String surgeKey = SURGE_PREFIX + geoHash;

        Object cachedMultiplier = redisTemplate.opsForValue().get(surgeKey);
        if (cachedMultiplier != null) {
            return Double.parseDouble(cachedMultiplier.toString());
        }

        long demand = getLongValue(DEMAND_PREFIX + geoHash);
        long supply = getLongValue(SUPPLY_PREFIX + geoHash);

        double ratio = supply == 0 ? demand : (double) demand / supply;
        double multiplier = computeMultiplier(ratio);

        redisTemplate.opsForValue().set(surgeKey, String.valueOf(multiplier));
        redisTemplate.expire(surgeKey, Duration.ofMinutes(2));

        return multiplier;
    }

    private double computeMultiplier(double demandSupplyRatio) {
        if (demandSupplyRatio < SURGE_THRESHOLD) return MIN_MULTIPLIER;
        double surge = 1.0 + Math.log(demandSupplyRatio / SURGE_THRESHOLD) * 2.0;
        return Math.min(MAX_MULTIPLIER, Math.max(MIN_MULTIPLIER, roundToNearest(surge, 0.1)));
    }

    private double roundToNearest(double value, double step) {
        return Math.round(value / step) * step;
    }

    private long getLongValue(String key) {
        Object val = redisTemplate.opsForValue().get(key);
        return val == null ? 0L : Long.parseLong(val.toString());
    }
}
