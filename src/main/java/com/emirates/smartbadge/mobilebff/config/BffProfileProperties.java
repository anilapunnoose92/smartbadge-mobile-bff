package com.emirates.smartbadge.mobilebff.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ConfigurationProperties(prefix = "bff.profile")
public class BffProfileProperties {
    private Localization localization = new Localization();
    private Map<String, DownstreamService> services = new LinkedHashMap<>();
    private List<String> viewPriority = new ArrayList<>();
    private Map<String, View> views = new LinkedHashMap<>();

    public Localization getLocalization() {
        return localization;
    }

    public void setLocalization(Localization localization) {
        this.localization = localization;
    }

    public Map<String, DownstreamService> getServices() {
        return services;
    }

    public void setServices(Map<String, DownstreamService> services) {
        this.services = services;
    }

    public List<String> getViewPriority() {
        return viewPriority;
    }

    public void setViewPriority(List<String> viewPriority) {
        this.viewPriority = viewPriority;
    }

    public Map<String, View> getViews() {
        return views;
    }

    public void setViews(Map<String, View> views) {
        this.views = views;
    }

    public static class View {
        private List<String> gettingStartedWidgetIds = new ArrayList<>();
        private List<String> quickActionIds = new ArrayList<>();

        public List<String> getGettingStartedWidgetIds() {
            return gettingStartedWidgetIds;
        }

        public void setGettingStartedWidgetIds(List<String> gettingStartedWidgetIds) {
            this.gettingStartedWidgetIds = gettingStartedWidgetIds;
        }

        public List<String> getQuickActionIds() {
            return quickActionIds;
        }

        public void setQuickActionIds(List<String> quickActionIds) {
            this.quickActionIds = quickActionIds;
        }
    }

    public static class Localization {
        private String defaultLocale = "en";
        private List<String> supportedLocales = new ArrayList<>(List.of("en", "ar"));
        private String resourcePattern = "classpath:i18n/profile_%s.json";

        public String getDefaultLocale() {
            return defaultLocale;
        }

        public void setDefaultLocale(String defaultLocale) {
            this.defaultLocale = defaultLocale;
        }

        public List<String> getSupportedLocales() {
            return supportedLocales;
        }

        public void setSupportedLocales(List<String> supportedLocales) {
            this.supportedLocales = supportedLocales;
        }

        public String getResourcePattern() {
            return resourcePattern;
        }

        public void setResourcePattern(String resourcePattern) {
            this.resourcePattern = resourcePattern;
        }
    }

    public static class DownstreamService {
        private boolean enabled = true;
        private String uri;
        private Duration timeout = Duration.ofSeconds(30);
        private String retryInstance;
        private String bulkheadInstance;
        private String circuitBreakerInstance;
        private String staticDataPath;
        private Map<String, String> uriVariables = new LinkedHashMap<>();
        private Map<String, String> fallbackUriVariables = new LinkedHashMap<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getUri() {
            return uri;
        }

        public void setUri(String uri) {
            this.uri = uri;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        public String getRetryInstance() {
            return retryInstance;
        }

        public void setRetryInstance(String retryInstance) {
            this.retryInstance = retryInstance;
        }

        public String getBulkheadInstance() {
            return bulkheadInstance;
        }

        public void setBulkheadInstance(String bulkheadInstance) {
            this.bulkheadInstance = bulkheadInstance;
        }

        public String getCircuitBreakerInstance() {
            return circuitBreakerInstance;
        }

        public void setCircuitBreakerInstance(String circuitBreakerInstance) {
            this.circuitBreakerInstance = circuitBreakerInstance;
        }

        public String getStaticDataPath() {
            return staticDataPath;
        }

        public void setStaticDataPath(String staticDataPath) {
            this.staticDataPath = staticDataPath;
        }

        public Map<String, String> getUriVariables() {
            return uriVariables;
        }

        public void setUriVariables(Map<String, String> uriVariables) {
            this.uriVariables = uriVariables;
        }

        public Map<String, String> getFallbackUriVariables() {
            return fallbackUriVariables;
        }

        public void setFallbackUriVariables(Map<String, String> fallbackUriVariables) {
            this.fallbackUriVariables = fallbackUriVariables;
        }
    }
}
