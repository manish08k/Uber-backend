package com.uber.matching.service;

import com.uber.common.dto.LocationDto;
import com.uber.location.service.GeoSpatialService;
import com.uber.matching.algorithm.HungarianMatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BatchMatchingScheduler {

    private static final String PENDING_REQUESTS_KEY = "matching:pending:requests";
    private static final int BATCH_SIZE = 50;
    private static final double BATCH_RADIUS_KM = 8.0;

    private final GeoSpatialService geoSpatialService;
    private final DriverMatchingService driverMatchingService;
    private final RedisTemplate<String, Object> redisTemplate;

    @Scheduled(fixedDelay = 2000)
    public void runBatchMatching() {
        Set<Object> pendingRiders = redisTemplate.opsForZSet()
            .range(PENDING_REQUESTS_KEY, 0, BATCH_SIZE - 1);

        if (pendingRiders == null || pendingRiders.isEmpty()) return;

        List<String> riderIds = new ArrayList<>();
        List<LocationDto> riderLocations = new ArrayList<>();

        for (Object rider : pendingRiders) {
            String[] parts = rider.toString().split(":");
            if (parts.length < 3) continue;
            riderIds.add(parts[0]);
            riderLocations.add(LocationDto.builder()
                .latitude(Double.parseDouble(parts[1]))
                .longitude(Double.parseDouble(parts[2]))
                .build());
        }

        if (riderIds.isEmpty()) return;

        LocationDto centroid = computeCentroid(riderLocations);
        List<GeoSpatialService.NearbyDriver> allDrivers =
            geoSpatialService.findNearbyDrivers(centroid, BATCH_RADIUS_KM, BATCH_SIZE * 2);

        if (allDrivers.isEmpty()) return;

        List<String> driverIds = allDrivers.stream()
            .map(GeoSpatialService.NearbyDriver::driverId).toList();

        double[][] costMatrix = buildCostMatrix(riderLocations, allDrivers);
        List<HungarianMatcher.MatchPair> pairs = HungarianMatcher.batchMatch(riderIds, driverIds, costMatrix);

        for (HungarianMatcher.MatchPair pair : pairs) {
            log.info("Batch match: rider {} -> driver {}, cost={:.2f}", pair.riderId(), pair.driverId(), pair.cost());
            removePendingRider(pair.riderId());
        }
    }

    private double[][] buildCostMatrix(List<LocationDto> riderLocations, List<GeoSpatialService.NearbyDriver> drivers) {
        int rows = riderLocations.size();
        int cols = drivers.size();
        double[][] matrix = new double[rows][cols];

        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                matrix[i][j] = riderLocations.get(i).distanceTo(drivers.get(j).location());
            }
        }
        return matrix;
    }

    private LocationDto computeCentroid(List<LocationDto> locations) {
        double sumLat = 0, sumLon = 0;
        for (LocationDto loc : locations) { sumLat += loc.getLatitude(); sumLon += loc.getLongitude(); }
        return LocationDto.builder()
            .latitude(sumLat / locations.size())
            .longitude(sumLon / locations.size())
            .build();
    }

    public void addPendingRider(String riderId, LocationDto location) {
        String value = riderId + ":" + location.getLatitude() + ":" + location.getLongitude();
        redisTemplate.opsForZSet().add(PENDING_REQUESTS_KEY, value, System.currentTimeMillis());
    }

    private void removePendingRider(String riderId) {
        Set<Object> members = redisTemplate.opsForZSet().range(PENDING_REQUESTS_KEY, 0, -1);
        if (members == null) return;
        members.stream()
            .filter(m -> m.toString().startsWith(riderId + ":"))
            .forEach(m -> redisTemplate.opsForZSet().remove(PENDING_REQUESTS_KEY, m));
    }
}
