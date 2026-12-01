# Ad insights platform: case study

Design and code for the "real-time streaming platform for an online shopping network" case study.

| What                                                                                                                 | Where |
|----------------------------------------------------------------------------------------------------------------------|---|
| Full design: functional/non-functional requirements, assumptions, architecture, data flow, deployment, multi-tenancy | [docs/DESIGN.md](docs/DESIGN.md) |
| Diagrams (PNG)                                                                                                       | [docs/diagrams](docs/diagrams) |
| Code for one service: the Insights API (`/clicks`, `/impressions`, `/clickToBasket`)                                 | [ad-insights-service](ad-insights-service) |

![architecture](docs/diagrams/01-architecture.png)

## The service in short

```
web          controller, auth filter, error handler     (HTTP only)
application  InsightsService                            (the use case)
domain       TenantId, CampaignId, TimeRange, Metric…   (validated value types)
port         MetricsStore, TenantRegistry               (interfaces)
infra        InMemoryMetricsStore, InMemoryTenantRegistry
config       wiring + demo data                         (the only place that knows Spring)
```

## Run it

You need Java 21 and Maven.

```
cd ad-insights-service
mvn test
mvn spring-boot:run
```

Demo data (about 20,000 fake events for two tenants) is loaded at startup.

```
# demo keys: acme-demo-key (tenant acme-retail), globo-demo-key (tenant globo-mart)
curl -H "X-Api-Key: acme-demo-key" "http://localhost:8080/v1/ad/summer-sale-01/impressions"
curl -H "X-Api-Key: acme-demo-key" "http://localhost:8080/v1/ad/summer-sale-01/clicks"
curl -H "X-Api-Key: acme-demo-key" "http://localhost:8080/v1/ad/summer-sale-01/clickToBasket?from=2026-01-01T00:00:00Z"

# another tenant, same campaign id, different numbers
curl -H "X-Api-Key: globo-demo-key" "http://localhost:8080/v1/ad/summer-sale-01/clicks"

# errors
curl -i "http://localhost:8080/v1/ad/summer-sale-01/clicks"                                  # 401, no key
curl -i -H "X-Api-Key: acme-demo-key" "http://localhost:8080/v1/ad/bad%20id/clicks"          # 400
curl -i -H "X-Api-Key: acme-demo-key" "http://localhost:8080/v1/ad/x/clicks?from=yesterday"  # 400

curl http://localhost:8080/actuator/health
```

Query parameters `from` and `to` are optional ISO-8601 instants. The default is the last 24 hours.
Responses are rounded to whole minutes, because data is stored in one-minute buckets.

## A note on what was tested

The unit tests (13) cover the service rules, attribution, tenant isolation.
The Spring layer (`web`, `config`) is thin and is checked by running the curl commands above.
