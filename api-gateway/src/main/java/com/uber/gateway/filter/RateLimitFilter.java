package com.uber.gateway.filter;

import lombok.RequiredArgsConstructor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RateLimitFilter implements GlobalFilter, Ordered {

    private static final int MAX_REQUESTS_PER_MINUTE = 120;
    private static final int LOCATION_UPDATE_MAX = 60;

    private final ReactiveRedisTemplate<String, String> reactiveRedisTemplate;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
        if (userId == null) return chain.filter(exchange);

        String path = exchange.getRequest().getPath().toString();
        int limit = path.contains("/location") ? LOCATION_UPDATE_MAX : MAX_REQUESTS_PER_MINUTE;
        String key = "rate:" + userId + ":" + (System.currentTimeMillis() / 60000);

        return reactiveRedisTemplate.opsForValue()
            .increment(key)
            .flatMap(count -> {
                if (count == 1) {
                    reactiveRedisTemplate.expire(key, Duration.ofMinutes(2)).subscribe();
                }
                if (count > limit) {
                    exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                    exchange.getResponse().getHeaders().set("X-RateLimit-Limit", String.valueOf(limit));
                    exchange.getResponse().getHeaders().set("X-RateLimit-Remaining", "0");
                    return exchange.getResponse().setComplete();
                }
                exchange.getResponse().getHeaders().set("X-RateLimit-Remaining",
                    String.valueOf(Math.max(0, limit - count)));
                return chain.filter(exchange);
            });
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
