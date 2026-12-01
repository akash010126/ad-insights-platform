package com.adinsights.port;

import com.adinsights.domain.CampaignId;
import com.adinsights.domain.Metric;
import com.adinsights.domain.MetricSnapshot;
import com.adinsights.domain.TenantId;
import com.adinsights.domain.TimeRange;

/**
 * Where the numbers come from. In production this is a pre-aggregated OLAP store (Druid),
 * here it is an in-memory map. Tenant is always an argument, never optional.
 */
public interface MetricsStore {
    MetricSnapshot query(TenantId tenant, CampaignId campaign, Metric metric, TimeRange range);
}
