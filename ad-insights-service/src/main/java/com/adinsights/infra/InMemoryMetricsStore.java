package com.adinsights.infra;

import com.adinsights.domain.CampaignId;
import com.adinsights.domain.Metric;
import com.adinsights.domain.MetricSnapshot;
import com.adinsights.domain.TenantId;
import com.adinsights.domain.TimeRange;
import com.adinsights.port.MetricsStore;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;

/**
 * Demo store: one sorted map of 1-minute buckets per (tenant, campaign, metric).
 *
 * Tenant is part of the series key, so one tenant can never read another tenant's series.
 * Unique customers use a real Set: exact, but memory hungry. An OLAP store would use
 * HyperLogLog sketches (small, mergeable, ~1-2% error). Uniques across minutes must be
 * a union, never a sum of per-minute uniques.
 */
public class InMemoryMetricsStore implements MetricsStore {

    private record SeriesKey(TenantId tenant, CampaignId campaign, Metric metric) {
    }

    private static final class Bucket {
        long total;
        final Set<String> visitors = new HashSet<>();
    }

    private final ConcurrentHashMap<SeriesKey, ConcurrentSkipListMap<Instant, Bucket>> data = new ConcurrentHashMap<>();

    /** Write side. In production the stream job writes here, the API never does. */
    public void record(TenantId tenant, CampaignId campaign, Metric metric, Instant eventTime, String visitorId) {
        Instant minute = eventTime.truncatedTo(ChronoUnit.MINUTES);
        Bucket bucket = data
                .computeIfAbsent(new SeriesKey(tenant, campaign, metric), k -> new ConcurrentSkipListMap<>())
                .computeIfAbsent(minute, k -> new Bucket());
        synchronized (bucket) {
            bucket.total++;
            bucket.visitors.add(visitorId);
        }
    }

    @Override
    public MetricSnapshot query(TenantId tenant, CampaignId campaign, Metric metric, TimeRange range) {
        ConcurrentSkipListMap<Instant, Bucket> series = data.get(new SeriesKey(tenant, campaign, metric));
        if (series == null) {
            return MetricSnapshot.EMPTY;
        }
        long total = 0;
        Set<String> unique = new HashSet<>();
        for (Bucket bucket : series.subMap(range.from(), true, range.to(), false).values()) {
            synchronized (bucket) {
                total += bucket.total;
                unique.addAll(bucket.visitors);
            }
        }
        return new MetricSnapshot(unique.size(), total);
    }
}
