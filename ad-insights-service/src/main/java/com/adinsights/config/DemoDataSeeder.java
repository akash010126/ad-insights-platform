package com.adinsights.config;

import com.adinsights.domain.CampaignId;
import com.adinsights.domain.Metric;
import com.adinsights.domain.TenantId;
import com.adinsights.infra.InMemoryMetricsStore;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Fills the in-memory store at startup so you can curl the API straight away.
 * Both tenants use the SAME campaign ids but get different volumes, so isolation is easy to see.
 * Turn off with adinsights.demo-data=false.
 *
 * In the real system the numbers come from the stream job (dedupe, windowing, click-to-basket
 * attribution), not from here.
 */
@Component
public class DemoDataSeeder implements CommandLineRunner {

    private final InMemoryMetricsStore store;
    private final Clock clock;
    private final AdInsightsProperties props;

    public DemoDataSeeder(InMemoryMetricsStore store, Clock clock, AdInsightsProperties props) {
        this.store = store;
        this.clock = clock;
        this.props = props;
    }

    @Override
    public void run(String... args) {
        if (!props.demoData()) {
            return;
        }
        List<CampaignId> campaigns = List.of(new CampaignId("summer-sale-01"), new CampaignId("back-to-school-02"));
        Instant now = clock.instant();
        Random random = new Random(42);

        for (int t = 0; t < props.tenants().size(); t++) {
            TenantId tenant = new TenantId(props.tenants().get(t).id());
            int visitors = 1_000 * (t + 1); // tenants get different volumes on purpose
            for (CampaignId campaign : campaigns) {
                for (int v = 0; v < visitors; v++) {
                    String visitor = "v-" + tenant + "-" + campaign + "-" + v;
                    Instant seen = now.minusSeconds(random.nextInt(3 * 3600));
                    store.record(tenant, campaign, Metric.IMPRESSIONS, seen, visitor);
                    if (random.nextDouble() < 0.08) {
                        store.record(tenant, campaign, Metric.CLICKS, seen.plusSeconds(5), visitor);
                        if (random.nextDouble() < 0.25) {
                            store.record(tenant, campaign, Metric.CLICK_TO_BASKET, seen.plusSeconds(600), visitor);
                        }
                    }
                }
            }
        }
    }
}
