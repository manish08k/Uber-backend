package com.uber.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator routeLocator(RouteLocatorBuilder builder) {
        return builder.routes()
            .route("driver-service", r -> r
                .path("/api/drivers/**")
                .filters(f -> f
                    .circuitBreaker(c -> c.setName("driver-cb").setFallbackUri("forward:/fallback/drivers"))
                    .retry(config -> config.setRetries(2))
                    .addResponseHeader("X-Service", "driver-service"))
                .uri("lb://driver-service"))

            .route("rider-service", r -> r
                .path("/api/riders/**")
                .filters(f -> f
                    .circuitBreaker(c -> c.setName("rider-cb").setFallbackUri("forward:/fallback/riders"))
                    .retry(config -> config.setRetries(2))
                    .addResponseHeader("X-Service", "rider-service"))
                .uri("lb://rider-service"))

            .route("trip-service", r -> r
                .path("/api/trips/**")
                .filters(f -> f
                    .circuitBreaker(c -> c.setName("trip-cb").setFallbackUri("forward:/fallback/trips"))
                    .addResponseHeader("X-Service", "trip-service"))
                .uri("lb://trip-service"))

            .route("location-service", r -> r
                .path("/api/location/**")
                .filters(f -> f
                    .circuitBreaker(c -> c.setName("location-cb"))
                    .addResponseHeader("X-Service", "location-service"))
                .uri("lb://location-service"))

            .route("location-ws", r -> r
                .path("/ws/location/**")
                .uri("lb://location-service"))

            .route("eta-service", r -> r
                .path("/api/eta/**")
                .filters(f -> f
                    .circuitBreaker(c -> c.setName("eta-cb"))
                    .addResponseHeader("X-Service", "eta-service"))
                .uri("lb://eta-service"))

            .route("payment-service", r -> r
                .path("/api/payments/**")
                .filters(f -> f
                    .circuitBreaker(c -> c.setName("payment-cb").setFallbackUri("forward:/fallback/payments"))
                    .addResponseHeader("X-Service", "payment-service"))
                .uri("lb://payment-service"))

            .route("auth-service", r -> r
                .path("/api/auth/**")
                .filters(f -> f.addResponseHeader("X-Service", "auth-service"))
                .uri("lb://auth-service"))

            .build();
    }
}
