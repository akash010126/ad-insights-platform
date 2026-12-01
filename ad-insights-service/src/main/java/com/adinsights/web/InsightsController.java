package com.adinsights.web;

import com.adinsights.application.InsightsService;
import com.adinsights.domain.InvalidQueryException;
import com.adinsights.domain.Metric;
import com.adinsights.domain.TenantId;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Thin on purpose: parse the request, call the service, shape the response.
 * Tenant arrives as an argument set by ApiKeyAuthFilter, so it cannot be forged from the URL.
 */
@RestController
@RequestMapping("/v1/ad/{campaignId}")
public class InsightsController {

    private final InsightsService service;

    public InsightsController(InsightsService service) {
        this.service = service;
    }

    @GetMapping("/clicks")
    public InsightResponse clicks(@RequestAttribute(ApiKeyAuthFilter.TENANT_ATTRIBUTE) TenantId tenant,
                                  @PathVariable("campaignId") String campaignId,
                                  @RequestParam(name = "from", required = false) String from,
                                  @RequestParam(name = "to", required = false) String to) {
        return query(tenant, Metric.CLICKS, campaignId, from, to);
    }

    @GetMapping("/impressions")
    public InsightResponse impressions(@RequestAttribute(ApiKeyAuthFilter.TENANT_ATTRIBUTE) TenantId tenant,
                                       @PathVariable("campaignId") String campaignId,
                                       @RequestParam(name = "from", required = false) String from,
                                       @RequestParam(name = "to", required = false) String to) {
        return query(tenant, Metric.IMPRESSIONS, campaignId, from, to);
    }

    @GetMapping("/clickToBasket")
    public InsightResponse clickToBasket(@RequestAttribute(ApiKeyAuthFilter.TENANT_ATTRIBUTE) TenantId tenant,
                                         @PathVariable("campaignId") String campaignId,
                                         @RequestParam(name = "from", required = false) String from,
                                         @RequestParam(name = "to", required = false) String to) {
        return query(tenant, Metric.CLICK_TO_BASKET, campaignId, from, to);
    }

    private InsightResponse query(TenantId tenant, Metric metric, String campaignId, String from, String to) {
        return InsightResponse.from(
                service.getInsight(tenant, campaignId, metric, parse("from", from), parse("to", to)));
    }

    private static Instant parse(String name, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new InvalidQueryException("'" + name + "' must be an ISO-8601 instant, e.g. 2026-01-31T10:00:00Z");
        }
    }
}
