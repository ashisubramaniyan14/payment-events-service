# Payment Events Service

An event-driven payments microservice in **Java 17 and Spring Boot 3.5**. It accepts payments over a
REST API, stores them in **PostgreSQL**, publishes events to **Apache Kafka**, and runs an
asynchronous **risk check** that approves or flags each payment.

![CI](https://github.com/ashisubramaniyan14/payment-events-service/actions/workflows/ci.yml/badge.svg)

```mermaid
flowchart LR
    C[Client] -->|POST /api/v1/payments| API[REST controller]
    API --> S[PaymentService]
    S -->|save PENDING| DB[(PostgreSQL)]
    S -->|after commit| T1[[Kafka: payments.created]]
    T1 --> L[Risk consumer<br/>group risk-engine]
    L -->|amount + velocity rules| DB
    L --> T2[[Kafka: payments.processed]]
    L -. 3 retries failed .-> DLT[[payments.created.DLT]]
    API -. /actuator/prometheus .-> P[Prometheus] --> G[Grafana]
```

## What it shows

| Area | How |
|---|---|
| REST API design | Versioned endpoints, `201 Created` + `Location`, RFC 9457 problem-detail errors (400 / 404 / 409 / 422) |
| Idempotency | `Idempotency-Key` header; a retry returns the original payment (`200`), backed by a unique constraint |
| Event streaming | Kafka producer keyed by account, so each account's events stay in order on one partition |
| Consistency | Events are sent only after the database commit (`@TransactionalEventListener(AFTER_COMMIT)`) |
| Resilient consumer | Idempotent processing of redelivered messages; 3 retries, then a dead-letter topic |
| Data | Spring Data JPA on PostgreSQL, composite index for the velocity query, optimistic locking (`@Version`) |
| Testing | JUnit 5 + Mockito unit tests, `@WebMvcTest` API tests, end-to-end tests on an embedded Kafka broker, Cucumber BDD scenarios, JaCoCo coverage |
| Observability | Spring Boot Actuator, Micrometer metrics in Prometheus, a provisioned Grafana dashboard, liveness/readiness probes |
| Delivery | Multi-stage Docker image, docker-compose stack (Kafka + Zookeeper, PostgreSQL, Prometheus, Grafana), Kubernetes/OpenShift manifests, GitHub Actions CI on Java 17 and 21 |

## API

```bash
# Create a payment (send the same Idempotency-Key again and you get the original back)
curl -i -X POST localhost:8080/api/v1/payments \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: order-1001' \
  -d '{"sourceAccount":"ACC-1","destinationAccount":"ACC-2","amount":125.50,"currency":"USD"}'

# Get one payment (status moves from PENDING to APPROVED or FLAGGED)
curl localhost:8080/api/v1/payments/{id}

# Recent payments for an account
curl 'localhost:8080/api/v1/payments?account=ACC-1'
```

Risk rules (in `application.yml`): a payment is **FLAGGED** if its amount is above `10000.00`, or if the
account has made more than `5` payments within `10m`. Otherwise it is **APPROVED**.

## Run it

```bash
docker compose up --build
```

- API: http://localhost:8080
- Metrics: http://localhost:8080/actuator/prometheus
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3000, dashboard "Payment Events Service"

## Test it

```bash
./mvnw verify          # unit, API, embedded-Kafka integration and Cucumber tests + coverage
```

Reports: `target/site/jacoco/index.html` (coverage) and `target/cucumber-report.html` (BDD scenarios).

On Windows, if the Kafka tests fail with `Unable to establish loopback connection`, give Java a short
folder for its local sockets: `mvnw.cmd verify -Duds.tmpdir=C:/tmp` (the folder must exist).

## Deploy to Kubernetes or OpenShift

```bash
kubectl apply -f k8s/        # or: oc apply -f k8s/
```

The pod runs as non-root without a fixed UID, so it fits OpenShift's restricted security policy.

## Project layout

```
src/main/java/.../payments
  api/       REST controller, request/response records, error handling
  service/   PaymentService (create, idempotency), exceptions
  domain/    Payment entity, status, repository
  events/    Kafka events, after-commit publisher, risk consumer
  risk/      RiskRules (pure logic) and RiskAssessmentService
  config/    topics, dead-letter error handler, typed properties
src/test/...  unit, @WebMvcTest, embedded-Kafka integration, Cucumber (features/payments.feature)
```

## Trade-offs and next steps

- **Transactional outbox.** Sending after commit avoids events for rolled-back payments, but a crash between
  commit and send could lose an event. An outbox table polled by a relay (or Debezium CDC) would close that gap.
- **Schema management.** Events are JSON; Avro or Protobuf with a schema registry would enforce compatibility.
- **Migrations.** `ddl-auto: update` keeps the demo simple; production would use Flyway.
- **Security.** No authentication yet; the next step is OAuth2 resource-server tokens with Spring Security.
