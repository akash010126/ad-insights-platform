# Real-time ad insights platform: design

This document covers the design, the data flow, the deployment, and the cross-cutting parts (monitoring, multi-tenancy).
The code for one service, the Insights API, is in `../ad-insights-service`.

I wrote this the way I would write it for my own team: I say what I picked, why, and what I gave up.
Numbers marked "assumption" are my own guesses for sizing. I would replace them with real traffic numbers
and a load test before building anything.

## 1. What we are building

Retailers (Flipkart, Walmart Connect) put our SDK on their site and app. We receive customer events:
ad impressions, ad clicks, product views, add-to-cart. We turn them into numbers per ad campaign and expose
them through APIs, so marketers can see how a campaign is doing, almost live.

### Functional Requirements
* Take in events from retailer sites and apps: ad view, ad click, add-to-cart. 
* Give 3 numbers per campaign: how many customers saw the ad, clicked the ad, and added to cart after clicking. 
* Allow queries for live data and for old data. 
* Many retailers (tenants) share one platform.

### Non-Functional Requirements
* Availability
* Event ingestion latency
* API response time
* Metric freshness
* Data isolation

### Assumptions I used

| Metric                     | Assumption                                              |
|----------------------------|---------------------------------------------------------|
| No of retailers (tenants)  | 100 at start, a few very large ones and many small ones |
| DAU                        | 10 million                                              |
| Events per shopper per day | 20                                                      |
| Event size                 | 1KB                                                     |
| Peak traffic multiplier    | 10x                                                     |
| Average API requests/day   | 10 million                                              |
| Raw event archival         | 365 days                                                |

Quick math behind those: 10 million per day is about 2,315 events/s on average. At 10x that is approx 25000 events/sec, so around 25 MB/s into Kafka at peak.

### Storage estimate

| Metric                     | Size    |
|----------------------------|---------|
| Raw data per day           | 200 GB  |
| 30-day raw storage         | 6 TB    |
| 365-day compressed archive | 29.2 TB |


## 2. Architecture

![architecture](diagrams/01-architecture.png)

### Component Details
* **Retailer website/mobile app**: When a customer sees or clicks an advertisement, the retailer application generates an event. 
* **Event collection**: This service accepts events, checks mandatory fields and rejects invalid data.
* **Event queue**: It stores incoming events temporarily. If processing is slow, events wait in the queue rather than getting lost.
* **Stream processing**: This is where business logic runs. It counts impressions and clicks and connects clicks with later basket events.
* **Storage**: We keep two types of data: processed campaign metrics for quick reporting and original events for historical analysis.
* **Insights API**: Advertisers call APIs to retrieve campaign metrics and display them on dashboards.

## 3. Database Design
![database](diagrams/03-database.png)

## 4. End-to-end data flow

![data flow](diagrams/02-data-flow.png)

Write path, step by step:

1. The SDK collects events in the browser or app and sends them in small batches (every ~2 seconds). Each event has an `eventId` (UUID made on the client), tenant, visitor id, type, campaign,
   and client timestamp.
2. CloudFront and WAF drop obvious bots and apply rate limits. The ALB terminates TLS.
3. The ingestion service checks the API key and origin, validates the schema, adds server receive time and tenant,
   and writes to Kafka (`acks=all`, idempotent producer). Only after Kafka acknowledges does it return `202`.
   It does no database lookups on the hot path; tenant config is cached in memory.
4. Flink reads `events.raw.v1`. Checkpoints every 60 seconds go to S3.
5. Flink drops duplicates, sends bad events to the dead letter topic, and sends events later than 10 minutes to a
   late-event side output (stored in S3 for the nightly job). Sessions and attribution are computed here
   (section 5). It writes one-minute aggregates to `ad.aggregates.v1` with Kafka transactions.
6. Pinot reads that topic and rolls the rows up by minute.
7. Separately, a Kafka Connect S3 sink writes every raw event.

Read path: the marketer calls the API (steps 8 to 10). The gateway checks the token and gives us a verified tenant.

## 5. Insights API Design

I added `/v1` for versioning. Auth is `X-Api-Key` in the demo, OAuth2 client credentials in production. The tenant is
never taken from the URL. It comes from the token.

```
GET /v1/ad/campaign-500/clicks?from=2026-03-10T00:00:00Z&to=2026-03-10T12:00:00Z

Response:
{
  "tenantId": "retailer-01",
  "campaignId": "campaign-500",
  "metric": "CLICKS",
  "count": 125000,
  "granularity": "DAILY",
  "startDate": "2026-11-01",
  "endDate": "2026-11-30",
  "consistency": "EXACT",
  "lastUpdatedAt": "2026-11-30T12:00:05Z"
}
```
```
GET /v1/ad/{campaignId}/impressions

Response:
{
  "campaignId": "campaign-500",
  "metric": "IMPRESSIONS",
  "count": 850000,
  "granularity": "DAILY",
  "startDate": "2026-11-01",
  "endDate": "2026-11-30",
  "consistency": "EXACT",
  "lastUpdatedAt": "2026-11-30T12:00:05Z"
}
```
```
GET /v1/ad/{campaignId}/clickToBasket
Response:
{
  "campaignId": "campaign-500",
  "metric": "CLICK_TO_BASKET",
  "count": 35000,
  "granularity": "DAILY",
  "startDate": "2026-11-01",
  "endDate": "2026-11-30",
  "consistency": "EXACT",
  "lastUpdatedAt": "2026-11-30T12:00:05Z"
}
```

**Real-time and historical with one API.** `from` and `to` are optional (default: last 24 hours)

**Errors** use RFC 7807 `application/problem+json`: 400 for bad input, 401 bad key, 429 with `Retry-After`,
503 when the store is down.

## 8. Observability and monitoring

Tools: OpenTelemetry (traces, metrics), Prometheus + Grafana (metrics, dashboards), logs to Splunk,
Alertmanager to PagerDuty.

![monitoring](diagrams/04-monitoring.png)

Every log line has a trace id and the tenant id (logs can carry tenant, metrics cannot). The demo service already puts the
tenant in the log pattern, exposes `/actuator/prometheus`, and publishes health probes.

## 9. Multi-tenancy

* Shared operational database.
* Shared analytical cluster.
* Tenant ID in every tenant-owned record.
* Tenant-aware partitioning and query filtering.
* Dedicated resources for very large or premium tenants when justified.

Noisy neighbour is the biggest risk of the pooled model. Quotas limit everywhere, a fast way to move a tenant
to dedicated capacity, and alerts when one tenant is more than X percent of load.

## 10. Deployment

![deployment](diagrams/05-deployment.png)

- In production, I would deploy the platform across three availability zones in the primary region. Public traffic enters through the CDN, Load Balancer and API Gateway. Application containers run in private subnets. Kafka, PostgreSQL, Pinot and Redis are deployed in the private data zone. We replicate data across zones and maintain a separate disaster recovery region. The system scales independently based on ingestion traffic, processing lag and query load.

## 11. Trade-offs

**Real-time versus accurate.**

1. Kafka stores incoming events safely, and Flink processes them in real time, even if events arrive late or out of order.
2. I will use unique event IDs to avoid counting the same impression, click, or purchase more than once.
3. Flink sends pre-calculated metrics to Pinot so the dashboard can show results within five seconds.
4. Since some events may arrive late, I will store raw data in S3 and periodically verify and correct the metrics.
5. The dashboard will show whether numbers are live or final, giving users fast updates without compromising accuracy.

## 12. Technology choices

| Technology         | Pros | Cons | Why best fit | Alternatives and downsides                                                  |
|--------------------|---|---|---|-----------------------------------------------------------------------------|
| Java + Spring Boot | Mature, reliable, good ecosystem | Memory overhead | Existing MVP stack, easy to scale | Go: less familiar ecosystem for some teams                                  |
| Apache Kafka       | Durable, replay, partitioning | Operational complexity | High-throughput event backbone | RabbitMQ: less suited to long event retention and replay                    |
| Apache Flink       | Stateful, event-time, checkpoints | Learning and operational complexity | Session tracking, attribution, windows | Kafka Streams: simpler but more limited for complex large-scale processing  |
| PostgreSQL         | Transactions, relational queries | Limited distributed analytics | Excellent for operational metadata | Cassandra: harder relational queries and transaction model                  |
| Apache Pinot       | Fast analytical queries and compression | Operational tuning and merge management | High-volume campaign analytics | Pinot: strong real-time OLAP but different operational and query trade-offs |
| Redis              | Low-latency reads | Cache invalidation and memory cost | Repeated dashboard queries | Database cache alone: more load on analytical storage                       |
| Object Storage     | Cheap, durable archive | Not a low-latency serving database | Long-term retention and replay | Keeping everything in Pinot: higher storage cost                            |
| Parquet            | Columnar, compressed | Requires compatible processing tools | Efficient event archive | JSON: easier to inspect but larger and slower for analytical scans          |
| Prometheus         | Strong metric collection | Long-term high-cardinality needs extra planning | Operational monitoring | Other metrics platforms: different integration and operating costs          |
| Grafana            | Flexible dashboards | Dashboard management | Unified visualization | Other dashboard tools: additional platform dependency                       |
| OpenTelemetry      | Vendor-neutral tracing | Instrumentation effort | Trace propagation across services | Proprietary tracing agents: higher vendor dependence                        |
