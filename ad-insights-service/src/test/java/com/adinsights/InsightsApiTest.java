package com.adinsights;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.adinsights.domain.CampaignId;
import com.adinsights.domain.Metric;
import com.adinsights.domain.TenantId;
import com.adinsights.infra.InMemoryMetricsStore;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** Whole stack over HTTP: auth filter -> controller -> service -> store. Uses the demo tenants from application.yml. */
@SpringBootTest(properties = "adinsights.demo-data=false")
@AutoConfigureMockMvc
class InsightsApiTest {

    private static final String ACME_KEY = "acme-demo-key";
    private static final String GLOBO_KEY = "globo-demo-key";

    @Autowired
    MockMvc mvc;

    @Autowired
    InMemoryMetricsStore store;

    @BeforeEach
    void seed() {
        CampaignId campaign = new CampaignId("summer-sale");
        Instant at = Instant.now().minusSeconds(300);
        // same campaign id for both tenants, different numbers
        store.record(new TenantId("acme-retail"), campaign, Metric.CLICKS, at, "u1");
        store.record(new TenantId("acme-retail"), campaign, Metric.CLICKS, at, "u2");
        store.record(new TenantId("globo-mart"), campaign, Metric.CLICKS, at, "u9");
    }

    @Test
    void returnsCountsForTheCallersTenantOnly() throws Exception {
        mvc.perform(get("/v1/ad/summer-sale/clicks").header("X-Api-Key", ACME_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metric").value("clicks"))
                .andExpect(jsonPath("$.uniqueCustomers").value(2));

        mvc.perform(get("/v1/ad/summer-sale/clicks").header("X-Api-Key", GLOBO_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uniqueCustomers").value(1));
    }

    @Test
    void unknownCampaignIsEmptyNotAnError() throws Exception {
        mvc.perform(get("/v1/ad/nothing-here/impressions").header("X-Api-Key", ACME_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uniqueCustomers").value(0));
    }

    @Test
    void missingOrWrongKeyIs401() throws Exception {
        mvc.perform(get("/v1/ad/summer-sale/clicks")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/ad/summer-sale/clicks").header("X-Api-Key", "nope")).andExpect(status().isUnauthorized());
    }

    @Test
    void badInputIs400() throws Exception {
        mvc.perform(get("/v1/ad/summer-sale/clicks").param("from", "yesterday").header("X-Api-Key", ACME_KEY))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/v1/ad/bad id!/clicks").header("X-Api-Key", ACME_KEY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void healthIsOpenWithoutAKey() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
