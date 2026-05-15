package com.emirates.smartbadge.mobilebff.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class LeaveService {
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private final ObjectMapper objectMapper;
    private final EnvelopeFactory envelopeFactory;
    private final SecureRandom random = new SecureRandom();

    public LeaveService(ObjectMapper objectMapper, EnvelopeFactory envelopeFactory) {
        this.objectMapper = objectMapper;
        this.envelopeFactory = envelopeFactory;
    }

    public Mono<Map<String, Object>> getLeaveMasterData() {
        return Mono.fromCallable(() -> readJson("test-data/leave-master-data.json"))
                .map(envelopeFactory::success);
    }

    public Mono<Map<String, Object>> submitLeaveRequest(Map<String, Object> request) {
        if (request == null || request.get("leaveId") == null) {
            return Mono.just(envelopeFactory.failure("INVALID_REQUEST", "leaveId is required"));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("referenceId", generateReferenceId());
        return Mono.just(envelopeFactory.success(data));
    }

    public Mono<Map<String, Object>> getLeaveRequests() {
        return Mono.fromCallable(() -> readJson("test-data/leave-requests.json"))
                .map(envelopeFactory::success);
    }

    private Map<String, Object> readJson(String path) throws IOException {
        return objectMapper.readValue(new ClassPathResource(path).getInputStream(), new TypeReference<>() {});
    }

    private String generateReferenceId() {
        StringBuilder builder = new StringBuilder("L");
        for (int i = 0; i < 7; i++) {
            builder.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return builder.toString();
    }
}
