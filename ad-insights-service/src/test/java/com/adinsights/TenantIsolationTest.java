package com.adinsights;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.adinsights.domain.CampaignId;
import com.adinsights.domain.Metric;
import com.adinsights.domain.TenantId;
import com.adinsights.domain.TimeRange;
import com.adinsights.infra.InMemoryMetricsStore;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Two retailers use the same campaign id. Neither may ever see the other's numbers. */
class TenantIsolationTest {

    private final Instant now = Instant.parse("2026-03-10T10:00:00Z");
    private final InMemoryMetricsStore store = new InMemoryMetricsStore();
    private final CampaignId campaign = new CampaignId("black-friday");
    private final TenantId acme = new TenantId("acme");
    private final TenantId globo = new TenantId("globo");
    private final TimeRange range = new TimeRange(now.minus(Duration.ofHours(1)), now);

    @Test
    void sameCampaignIdDifferentTenantsStaySeparate() {
        store.record(acme, campaign, Metric.CLICKS, now.minusSeconds(120), "u1");
        store.record(acme, campaign, Metric.CLICKS, now.minusSeconds(110), "u2");
        store.record(globo, campaign, Metric.CLICKS, now.minusSeconds(100), "u9");

        assertEquals(2, store.query(acme, campaign, Metric.CLICKS, range).uniqueCustomers());
        assertEquals(1, store.query(globo, campaign, Metric.CLICKS, range).uniqueCustomers());
    }
}
