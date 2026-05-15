package com.emirates.smartbadge.mobilebff.client;

import com.emirates.smartbadge.mobilebff.config.BffProfileProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.bulkhead.operator.BulkheadOperator;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.reactor.retry.RetryOperator;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class DownstreamClient {
    private final WebClient.Builder webClientBuilder;
    private final BffProfileProperties profileProperties;
    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;
    private final BulkheadRegistry bulkheadRegistry;
    private final RetryRegistry retryRegistry;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    public DownstreamClient(WebClient.Builder webClientBuilder,
                            BffProfileProperties profileProperties,
                            ResourceLoader resourceLoader,
                            ObjectMapper objectMapper,
                            BulkheadRegistry bulkheadRegistry,
                            RetryRegistry retryRegistry,
                            CircuitBreakerRegistry circuitBreakerRegistry) {
        this.webClientBuilder = webClientBuilder;
        this.profileProperties = profileProperties;
        this.resourceLoader = resourceLoader;
        this.objectMapper = objectMapper;
        this.bulkheadRegistry = bulkheadRegistry;
        this.retryRegistry = retryRegistry;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
    }

    public Mono<JsonNode> get(String serviceName, Map<String, Object> context) {
        BffProfileProperties.DownstreamService service = service(serviceName);
        if (!service.isEnabled()) {
            return Mono.error(new IllegalStateException("Downstream service is disabled: " + serviceName));
        }
        if (!StringUtils.hasText(service.getUri())) {
            return readStaticData(serviceName, service);
        }

        String uri = expandUri(service, context);
        Mono<JsonNode> response = webClientBuilder.clone()
                .build()
                .get()
                .uri(uri)
                .retrieve()
                .bodyToMono(JsonNode.class);

        if (service.getTimeout() != null) {
            response = response.timeout(service.getTimeout());
        }

        response = applyResilience(service, response);

        return response.onErrorResume(error -> readStaticData(serviceName, service));
    }

    private Mono<JsonNode> applyResilience(BffProfileProperties.DownstreamService service, Mono<JsonNode> response) {
        if (StringUtils.hasText(service.getBulkheadInstance())) {
            response = response.transformDeferred(BulkheadOperator.of(bulkheadRegistry.bulkhead(service.getBulkheadInstance())));
        }
        String circuitBreakerInstance = StringUtils.hasText(service.getCircuitBreakerInstance())
                ? service.getCircuitBreakerInstance()
                : service.getRetryInstance();
        if (StringUtils.hasText(circuitBreakerInstance)) {
            response = response.transformDeferred(CircuitBreakerOperator.of(circuitBreakerRegistry.circuitBreaker(circuitBreakerInstance)));
        }
        if (StringUtils.hasText(service.getRetryInstance())) {
            response = response.transformDeferred(RetryOperator.of(retryRegistry.retry(service.getRetryInstance())));
        }
        return response;
    }

    private BffProfileProperties.DownstreamService service(String serviceName) {
        BffProfileProperties.DownstreamService service = profileProperties.getServices().get(serviceName);
        if (service == null) {
            throw new IllegalArgumentException("Unknown downstream service: " + serviceName);
        }
        return service;
    }

    private String expandUri(BffProfileProperties.DownstreamService service, Map<String, Object> context) {
        Map<String, Object> variables = new LinkedHashMap<>();
        service.getUriVariables().forEach((name, expression) -> {
            Object value = resolveExpression(expression, context);
            if (value == null) {
                value = service.getFallbackUriVariables().get(name);
            }
            if (value != null) {
                variables.put(name, value);
            }
        });
        service.getFallbackUriVariables().forEach(variables::putIfAbsent);
        return UriComponentsBuilder.fromUriString(service.getUri())
                .buildAndExpand(variables)
                .toUriString();
    }

    private Object resolveExpression(String expression, Map<String, Object> context) {
        if (!StringUtils.hasText(expression)) {
            return null;
        }
        if (context.containsKey(expression)) {
            return context.get(expression);
        }
        return context.get(expression.replace("jwt.", ""));
    }

    private Mono<JsonNode> readStaticData(String serviceName, BffProfileProperties.DownstreamService service) {
        if (!StringUtils.hasText(service.getStaticDataPath())) {
            return Mono.error(new IllegalStateException("No static data configured for downstream service: " + serviceName));
        }
        return Mono.fromCallable(() -> readJson(service.getStaticDataPath()));
    }

    private JsonNode readJson(String path) throws IOException {
        Resource resource = resourceLoader.getResource(path);
        try (var inputStream = resource.getInputStream()) {
            return objectMapper.readTree(inputStream);
        }
    }
}
