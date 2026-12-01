package com.adinsights.domain;

public record InsightResult(CampaignId campaignId, Metric metric, TimeRange range, MetricSnapshot snapshot) {
}
