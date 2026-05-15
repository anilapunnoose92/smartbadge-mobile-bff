package com.emirates.smartbadge.mobilebff.service;

import com.emirates.smartbadge.mobilebff.client.DownstreamClient;
import com.emirates.smartbadge.mobilebff.config.BffProfileProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ProfileService {
    private final ObjectMapper objectMapper;
    private final EnvelopeFactory envelopeFactory;
    private final DownstreamClient downstreamClient;
    private final BffProfileProperties profileProperties;
    private final ProfileLocalizationService localizationService;

    public ProfileService(ObjectMapper objectMapper,
                          EnvelopeFactory envelopeFactory,
                          DownstreamClient downstreamClient,
                          BffProfileProperties profileProperties,
                          ProfileLocalizationService localizationService) {
        this.objectMapper = objectMapper;
        this.envelopeFactory = envelopeFactory;
        this.downstreamClient = downstreamClient;
        this.profileProperties = profileProperties;
        this.localizationService = localizationService;
    }

    public Mono<Map<String, Object>> getCurrentUserProfile(String language) {
        String locale = localizationService.resolveLocale(language);
        return securityContext()
                .flatMap(context -> Mono.zip(
                        downstreamClient.get("employee", context),
                        downstreamClient.get("preference", context)
                ))
                .map(responses -> buildProfile(locale, responses.getT1(), responses.getT2()))
                .map(envelopeFactory::success)
                .onErrorReturn(envelopeFactory.failure("PROFILE_FALLBACK_ERROR", "Unable to load static profile data"));
    }

    private Mono<Map<String, Object>> securityContext() {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .map(this::claims)
                .defaultIfEmpty(Map.of());
    }

    private Map<String, Object> claims(Authentication authentication) {
        Map<String, Object> context = new LinkedHashMap<>();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            Jwt jwt = jwtAuthentication.getToken();
            jwt.getClaims().forEach((name, value) -> {
                context.put(name, value);
                context.put("jwt." + name, value);
            });
        }
        if (authentication != null && authentication.getName() != null) {
            context.putIfAbsent("name", authentication.getName());
            context.putIfAbsent("jwt.name", authentication.getName());
        }
        return context;
    }

    private Map<String, Object> buildProfile(String locale, JsonNode employeeResponse, JsonNode preferenceResponse) {
        JsonNode employee = unwrapData(employeeResponse);
        JsonNode preference = unwrapData(preferenceResponse);

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("name", text(employee, "/name", null));
        profile.put("staffId", text(employee, "/staffId", null));
        profile.put("businessCardType", text(employee, "/businessCardType", null));
        profile.put("image", text(employee, "/image", null));
        profile.put("contactNo", text(employee, "/contacts/0/value", "N/A"));
        profile.put("role", text(employee, "/jobTitle", "Engineer"));
        profile.put("grade", text(employee, "/grade", "G5"));
        profile.put("departmentId", text(employee, "/department_id", null));
        profile.put("locale", locale);
        profile.put("darkMode", preference.path("darkMode").asBoolean(false));

        Map<String, Object> data = new LinkedHashMap<>();
        String viewType = resolveViewType(employee);
        BffProfileProperties.View view = profileProperties.getViews().get(viewType);

        data.put("viewType", viewType);
        data.put("profile", profile);
        Object gettingStarted = toObject(filterByIds(
                preference.path("gettingStarted"),
                view != null ? view.getGettingStartedWidgetIds() : List.of(),
                "actionId",
                "widgetId"
        ));
        Object quickActions = toObject(filterByIds(
                preference.path("quickActions"),
                view != null ? view.getQuickActionIds() : List.of(),
                "actionId"
        ));
        data.put("gettingStarted", localizationService.localizeItems(gettingStarted, locale));
        data.put("quickActions", localizationService.localizeItems(quickActions, locale));
        data.put("upcomingLeaves", toObject(employee.path("leaveDocumentDto")));
        return data;
    }

    private String resolveViewType(JsonNode employee) {
        if (hasManagerTeam(employee) && profileProperties.getViews().containsKey("MANAGER")) {
            return "MANAGER";
        }
        if (profileProperties.getViews().containsKey("EMPLOYEE")) {
            return "EMPLOYEE";
        }
        return profileProperties.getViewPriority().stream()
                .filter(profileProperties.getViews()::containsKey)
                .findFirst()
                .orElse("EMPLOYEE");
    }

    private boolean hasManagerTeam(JsonNode employee) {
        return teamSize(employee.at("/team/members")) > 1
                || teamSize(employee.at("/team_members")) > 1
                || teamSize(employee.at("/teamMembers/teamMembers")) > 1
                || teamSize(employee.at("/teamMembers/members")) > 1
                || teamSize(employee.at("/teamMembers")) > 1;
    }

    private int teamSize(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return 0;
        }
        if (node.isArray()) {
            return node.size();
        }
        if (node.has("members")) {
            return teamSize(node.get("members"));
        }
        if (node.has("teamMembers")) {
            return teamSize(node.get("teamMembers"));
        }
        return 0;
    }

    private JsonNode unwrapData(JsonNode response) {
        if (response != null && response.has("data") && !response.get("data").isNull()) {
            return response.get("data");
        }
        return response;
    }

    private String text(JsonNode node, String pointer, String defaultValue) {
        JsonNode value = node.at(pointer);
        return value.isMissingNode() || value.isNull() ? defaultValue : value.asText();
    }

    private Object toObject(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        return objectMapper.convertValue(node, Object.class);
    }

    private JsonNode filterByIds(JsonNode source, List<String> allowedIds, String... idFields) {
        if (!source.isArray() || allowedIds == null || allowedIds.isEmpty()) {
            return source;
        }

        Set<String> allowed = allowedIds.stream().collect(Collectors.toSet());
        ArrayNode filtered = objectMapper.createArrayNode();
        source.forEach(item -> {
            for (String idField : idFields) {
                String id = item.path(idField).asText(null);
                if (id != null && allowed.contains(id)) {
                    filtered.add(item);
                    return;
                }
            }
        });
        return filtered;
    }
}
