package com.emirates.smartbadge.mobilebff.service;

import com.emirates.smartbadge.mobilebff.config.BffProfileProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ProfileLocalizationService {
    private final BffProfileProperties profileProperties;
    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;
    private final Map<String, JsonNode> labelsByLocale = new ConcurrentHashMap<>();

    public ProfileLocalizationService(BffProfileProperties profileProperties,
                                      ResourceLoader resourceLoader,
                                      ObjectMapper objectMapper) {
        this.profileProperties = profileProperties;
        this.resourceLoader = resourceLoader;
        this.objectMapper = objectMapper;
    }

    public String resolveLocale(String requestedLocale) {
        BffProfileProperties.Localization localization = profileProperties.getLocalization();
        String defaultLocale = localization.getDefaultLocale();
        List<String> supportedLocales = localization.getSupportedLocales();
        String normalized = normalize(requestedLocale);
        if (StringUtils.hasText(normalized) && supportedLocales.contains(normalized)) {
            return normalized;
        }
        return defaultLocale;
    }

    public Object localizeItems(Object items, String locale) {
        if (!(items instanceof List<?> list)) {
            return items;
        }
        JsonNode labels = labels(locale);
        return list.stream()
                .filter(Map.class::isInstance)
                .map(item -> localizeItem((Map<?, ?>) item, labels))
                .toList();
    }

    private Map<String, Object> localizeItem(Map<?, ?> source, JsonNode labels) {
        Map<String, Object> item = new LinkedHashMap<>();
        source.forEach((key, value) -> item.put(String.valueOf(key), value));

        JsonNode label = labelFor(item, labels);
        if (label == null || label.isMissingNode() || label.isNull()) {
            return item;
        }
        if (label.hasNonNull("title")) {
            item.put("title", label.get("title").asText());
        }
        if (label.hasNonNull("subtitle")) {
            item.put("subtitle", label.get("subtitle").asText());
        }
        return item;
    }

    private JsonNode labelFor(Map<String, Object> item, JsonNode labels) {
        for (String key : List.of("actionId", "widgetId", "id", "type")) {
            Object value = item.get(key);
            if (value != null && labels.has(String.valueOf(value))) {
                return labels.get(String.valueOf(value));
            }
        }
        return null;
    }

    private JsonNode labels(String locale) {
        String resolvedLocale = resolveLocale(locale);
        return labelsByLocale.computeIfAbsent(resolvedLocale, this::readLabels);
    }

    private JsonNode readLabels(String locale) {
        String path = String.format(profileProperties.getLocalization().getResourcePattern(), locale);
        Resource resource = resourceLoader.getResource(path);
        try (var inputStream = resource.getInputStream()) {
            return objectMapper.readTree(inputStream);
        } catch (IOException e) {
            if (!locale.equals(profileProperties.getLocalization().getDefaultLocale())) {
                return labels(profileProperties.getLocalization().getDefaultLocale());
            }
            return objectMapper.createObjectNode();
        }
    }

    private String normalize(String requestedLocale) {
        if (!StringUtils.hasText(requestedLocale)) {
            return null;
        }
        return Locale.forLanguageTag(requestedLocale.replace('_', '-')).getLanguage().toLowerCase(Locale.ROOT);
    }
}
