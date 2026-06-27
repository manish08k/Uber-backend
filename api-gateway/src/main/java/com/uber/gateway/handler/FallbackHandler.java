package com.uber.gateway.handler;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/fallback")
public class FallbackHandler {

    @RequestMapping("/drivers")
    public ResponseEntity<Map<String, String>> driverFallback() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of("error", "Driver service temporarily unavailable", "code", "DRIVER_SERVICE_DOWN"));
    }

    @RequestMapping("/riders")
    public ResponseEntity<Map<String, String>> riderFallback() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of("error", "Rider service temporarily unavailable", "code", "RIDER_SERVICE_DOWN"));
    }

    @RequestMapping("/trips")
    public ResponseEntity<Map<String, String>> tripFallback() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of("error", "Trip service temporarily unavailable", "code", "TRIP_SERVICE_DOWN"));
    }

    @RequestMapping("/payments")
    public ResponseEntity<Map<String, String>> paymentFallback() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of("error", "Payment service temporarily unavailable. Your payment will be processed shortly.", "code", "PAYMENT_SERVICE_DOWN"));
    }
}
