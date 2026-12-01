package com.adinsights.application;

import com.adinsights.domain.CampaignId;
import com.adinsights.domain.InsightResult;
import com.adinsights.domain.InvalidQueryException;
import com.adinsights.domain.Metric;
import com.adinsights.domain.MetricSnapshot;
import com.adinsights.domain.TenantId;
import com.adinsights.domain.TimeRange;
import com.adinsights.port.MetricsStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** The single use case: "how did this metric do for this campaign, for this tenant, in this window?" */
public class InsightsService {

    private static final Duration DEFAULT_RANGE = Duration.ofHours(24);

    private final MetricsStore store;
    private final Clock clock;
    private final Duration maxRange;

    public InsightsService(MetricsStore store, Clock clock, Duration maxRange) {
        this.store = store;
        this.clock = clock;
        this.maxRange = maxRange;
    }

    /** 'from' and 'to' are optional. No 'to' means now, no 'from' means the 24 hours before 'to'. */
    public InsightResult getInsight(TenantId tenant, String rawCampaignId, Metric metric, Instant from, Instant to) {
        CampaignId campaign = new CampaignId(rawCampaignId);
        TimeRange range = resolveRange(from, to);
        MetricSnapshot snapshot = store.query(tenant, campaign, metric, range);
        return new InsightResult(campaign, metric, range, snapshot);
    }

    private TimeRange resolveRange(Instant from, Instant to) {
        Instant now = clock.instant();
        Instant end = (to == null || to.isAfter(now)) ? now : to; // nothing exists in the future
        Instant start = (from == null) ? end.minus(DEFAULT_RANGE) : from;

        TimeRange range = new TimeRange(start, end).truncatedToMinutes();
        if (range.length().compareTo(maxRange) > 0) {
            throw new InvalidQueryException("time range is longer than " + maxRange.toDays() + " days");
        }
        return range;
    }
}
