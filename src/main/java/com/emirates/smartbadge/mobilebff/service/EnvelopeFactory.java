package com.emirates.smartbadge.mobilebff.service;

import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class EnvelopeFactory {
    public Map<String, Object> success(Object data) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("error", null);
        envelope.put("success", true);
        envelope.put("timestamp", OffsetDateTime.now().toString());
        envelope.put("data", data);
        return envelope;
    }

    public Map<String, Object> failure(String code, String message) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("errorCode", code);
        error.put("errorMessage", message);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("error", error);
        envelope.put("success", false);
        envelope.put("timestamp", OffsetDateTime.now().toString());
        envelope.put("data", null);
        return envelope;
    }
}
