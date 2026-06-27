package com.uber.driver.controller;

import com.uber.common.dto.LocationDto;
import com.uber.driver.entity.Driver;
import com.uber.driver.service.DriverService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/drivers")
@RequiredArgsConstructor
public class DriverController {

    private final DriverService driverService;

    @PostMapping
    public ResponseEntity<Driver> register(@RequestBody Driver driver) {
        return ResponseEntity.ok(driverService.register(driver));
    }

    @PatchMapping("/{driverId}/online")
    public ResponseEntity<Driver> goOnline(@PathVariable String driverId) {
        return ResponseEntity.ok(driverService.goOnline(driverId));
    }

    @PatchMapping("/{driverId}/offline")
    public ResponseEntity<Driver> goOffline(@PathVariable String driverId) {
        return ResponseEntity.ok(driverService.goOffline(driverId));
    }

    @PutMapping("/{driverId}/location")
    public ResponseEntity<Void> updateLocation(
        @PathVariable String driverId,
        @RequestBody LocationDto location
    ) {
        driverService.updateLocation(driverId, location);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{driverId}/trips/{tripId}/accept")
    public ResponseEntity<Void> acceptTrip(
        @PathVariable String driverId,
        @PathVariable String tripId
    ) {
        driverService.acceptTrip(driverId, tripId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{driverId}/trips/{tripId}/decline")
    public ResponseEntity<Void> declineTrip(
        @PathVariable String driverId,
        @PathVariable String tripId
    ) {
        driverService.declineTrip(driverId, tripId);
        return ResponseEntity.noContent().build();
    }
}
