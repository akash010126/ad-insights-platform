package com.adinsights.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "adinsights")
public record AdInsightsProperties(List<Tenant> tenants, Duration maxQueryRange, Boolean demoData) {

    public AdInsightsProperties {
        if (tenants == null) {
            tenants = List.of();
        }
        if (maxQueryRange == null) {
            maxQueryRange = Duration.ofDays(400);
        }
        if (demoData == null) {
            demoData = Boolean.TRUE;
        }
    }

    public record Tenant(String id, String apiKeySha256) {
    }
}
