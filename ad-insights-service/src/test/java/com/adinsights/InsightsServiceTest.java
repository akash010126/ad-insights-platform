package com.adinsights;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.adinsights.application.InsightsService;
import com.adinsights.domain.CampaignId;
import com.adinsights.domain.InsightResult;
import com.adinsights.domain.InvalidQueryException;
import com.adinsights.domain.Metric;
import com.adinsights.domain.TenantId;
import com.adinsights.infra.InMemoryMetricsStore;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class InsightsServiceTest {

    private final Instant now = Instant.parse("2026-03-10T10:30:45Z");
    private final MutableClock clock = new MutableClock(now);
    private final InMemoryMetricsStore store = new InMemoryMetricsStore();
    private final TenantId acme = new TenantId("acme");
    private final InsightsService service = new InsightsService(store, clock, Duration.ofDays(400));

    @Test
    void defaultsToLast24HoursAndRoundsToMinutes() {
        InsightResult r = service.getInsight(acme, "camp-1", Metric.CLICKS, null, null);

        assertEquals(Instant.parse("2026-03-10T10:30:00Z"), r.range().to());
        assertEquals(Instant.parse("2026-03-09T10:30:00Z"), r.range().from());
    }

    @Test
    void futureEndIsCutToNow() {
        InsightResult r = service.getInsight(acme, "camp-1", Metric.CLICKS,
                Instant.parse("2026-03-10T09:00:00Z"), Instant.parse("2026-03-11T00:00:00Z"));

        assertEquals(Instant.parse("2026-03-10T10:30:00Z"), r.range().to());
    }

    @Test
    void countsUniqueCustomersAndTotalEvents() {
        CampaignId campaign = new CampaignId("camp-1");
        store.record(acme, campaign, Metric.CLICKS, now.minusSeconds(300), "u1");
        store.record(acme, campaign, Metric.CLICKS, now.minusSeconds(200), "u1"); // same visitor again
        store.record(acme, campaign, Metric.CLICKS, now.minusSeconds(100), "u2");

        InsightResult r = service.getInsight(acme, "camp-1", Metric.CLICKS, null, null);

        assertEquals(2, r.snapshot().uniqueCustomers());
        assertEquals(3, r.snapshot().totalEvents());
    }

    @Test
    void rejectsFromAfterTo() {
        assertThrows(InvalidQueryException.class, () -> service.getInsight(acme, "camp-1", Metric.CLICKS,
                Instant.parse("2026-03-10T09:00:00Z"), Instant.parse("2026-03-10T08:00:00Z")));
    }

    @Test
    void rejectsRangeShorterThanOneMinute() {
        assertThrows(InvalidQueryException.class, () -> service.getInsight(acme, "camp-1", Metric.CLICKS,
                Instant.parse("2026-03-10T09:00:05Z"), Instant.parse("2026-03-10T09:00:50Z")));
    }

    @Test
    void rejectsTooLongRange() {
        assertThrows(InvalidQueryException.class, () -> service.getInsight(acme, "camp-1", Metric.CLICKS,
                Instant.parse("2024-01-01T00:00:00Z"), null));
    }

    @Test
    void rejectsBadCampaignId() {
        assertThrows(InvalidQueryException.class,
                () -> service.getInsight(acme, "../etc/passwd", Metric.CLICKS, null, null));
    }
}
