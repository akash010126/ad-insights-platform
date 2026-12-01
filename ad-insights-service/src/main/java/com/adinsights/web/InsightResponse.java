package com.adinsights.web;

import com.adinsights.domain.InsightResult;
import java.time.Instant;

/** The wire format. Kept separate from the domain so the API can stay stable while the domain changes. */
public record InsightResponse(String campaignId, String metric, Instant from, Instant to,
                              long uniqueCustomers, long totalEvents) {

    public static InsightResponse from(InsightResult result) {
        return new InsightResponse(
                result.campaignId().value(),
                result.metric().apiName(),
                result.range().from(),
                result.range().to(),
                result.snapshot().uniqueCustomers(),
                result.snapshot().totalEvents());
    }
}
