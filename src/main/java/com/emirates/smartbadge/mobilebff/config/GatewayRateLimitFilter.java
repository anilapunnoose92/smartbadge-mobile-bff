package com.emirates.smartbadge.mobilebff.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class GatewayRateLimitFilter implements WebFilter {
    private final GatewayProperties gatewayProperties;
    private final ObjectMapper objectMapper;
    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    public GatewayRateLimitFilter(GatewayProperties gatewayProperties, ObjectMapper objectMapper) {
        this.gatewayProperties = gatewayProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        GatewayProperties.RateLimit config = gatewayProperties.getRateLimit();
        if (!config.isEnabled() || !exchange.getRequest().getPath().pathWithinApplication().value().equals(config.getPath())) {
            return chain.filter(exchange);
        }

        String key = clientKey(exchange);
        TokenBucket bucket = buckets.computeIfAbsent(key, ignored -> new TokenBucket(config.getCapacity()));
        int remaining = bucket.tryConsume(config);
        if (remaining < 0) {
            return reject(exchange.getResponse(), config);
        }

        exchange.getResponse().getHeaders().add("X-RateLimit-Limit", String.valueOf(config.getCapacity()));
        exchange.getResponse().getHeaders().add("X-RateLimit-Remaining", String.valueOf(remaining));
        return chain.filter(exchange);
    }

    private Mono<Void> reject(ServerHttpResponse response, GatewayProperties.RateLimit config) {
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().add("X-RateLimit-Limit", String.valueOf(config.getCapacity()));
        response.getHeaders().add("X-RateLimit-Remaining", "0");

        String body = "{\"error\":{\"errorCode\":\"RATE_LIMIT_EXCEEDED\",\"errorMessage\":\"Too many requests\"},\"success\":false,\"data\":null}";
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(bytes)));
    }

    private String clientKey(ServerWebExchange exchange) {
        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        String oid = oidFromBearerToken(authorization);
        if (oid != null) {
            return "oid:" + oid;
        }
        if (exchange.getRequest().getRemoteAddress() != null) {
            return "ip:" + exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
        }
        return "anonymous";
    }

    private String oidFromBearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        String[] parts = authorization.substring(7).split("\\.");
        if (parts.length < 2) {
            return null;
        }
        try {
            byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode claims = objectMapper.readTree(payload);
            String oid = claims.path("oid").asText(null);
            return oid != null ? oid : claims.path("sub").asText(null);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static class TokenBucket {
        private int tokens;
        private Instant lastRefill = Instant.now();

        private TokenBucket(int capacity) {
            this.tokens = capacity;
        }

        private synchronized int tryConsume(GatewayProperties.RateLimit config) {
            refill(config);
            if (tokens <= 0) {
                return -1;
            }
            tokens--;
            return tokens;
        }

        private void refill(GatewayProperties.RateLimit config) {
            Instant now = Instant.now();
            long periods = java.time.Duration.between(lastRefill, now).dividedBy(config.getRefillPeriod());
            if (periods <= 0) {
                return;
            }
            long newTokens = (long) tokens + periods * config.getRefillTokens();
            tokens = (int) Math.min(config.getCapacity(), newTokens);
            lastRefill = lastRefill.plus(config.getRefillPeriod().multipliedBy(periods));
        }
    }
}
