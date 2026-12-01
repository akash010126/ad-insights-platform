package com.adinsights.config;

import com.adinsights.application.InsightsService;
import com.adinsights.domain.TenantId;
import com.adinsights.infra.InMemoryMetricsStore;
import com.adinsights.infra.InMemoryTenantRegistry;
import com.adinsights.port.MetricsStore;
import com.adinsights.port.TenantRegistry;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** All the wiring lives here, so domain, application and port stay free of Spring. */
@Configuration
public class AppConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** To move to Druid: write a DruidMetricsStore implementing MetricsStore and return it here. */
    @Bean
    InMemoryMetricsStore metricsStore() {
        return new InMemoryMetricsStore();
    }

    @Bean
    InsightsService insightsService(MetricsStore store, Clock clock, AdInsightsProperties props) {
        return new InsightsService(store, clock, props.maxQueryRange());
    }

    @Bean
    TenantRegistry tenantRegistry(AdInsightsProperties props) {
        Map<String, TenantId> byHash = new HashMap<>();
        for (AdInsightsProperties.Tenant tenant : props.tenants()) {
            byHash.put(tenant.apiKeySha256(), new TenantId(tenant.id()));
        }
        return new InMemoryTenantRegistry(byHash);
    }
}
