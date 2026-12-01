# SignalX

SignalX is a Java/Spring Boot microservices project. This repository currently contains the API Gateway and Alert Service. The Incident Service is being developed separately and is **not included**.

## 1. Project Overview

The API Gateway is the client-facing entry point on port `8080`. It routes alert requests to the Alert Service on port `8082` and is configured to route incident requests to a future Incident Service on port `8081`.

The Alert Service provides in-memory alert creation and retrieval, deterministic severity assessment, and RabbitMQ alert-created notifications. Notification delivery is currently simulated through application logs.

## 2. Architecture and Architecture Diagram

```mermaid
flowchart LR
    Client -->|HTTP :8080; JWT for API routes| Gateway[API Gateway<br/>Spring Cloud Gateway Server WebMVC]
    Gateway -->|/api/alerts/** :8082| Alert[Alert Service]
    Gateway -.->|/api/incidents/** :8081<br/>configured future destination| Incident[Incident Service<br/>developed separately; not in this repository]

    Alert -->|publish alert-created event| Exchange[signalx.alerts.exchange<br/>durable direct exchange]
    Exchange -->|signalx.alerts.created| MainQueue[signalx.alerts.queue]
    MainQueue --> Listener[AlertEventListener]
    Listener --> Notification[NotificationService<br/>logs simulated notification]
    MainQueue -->|after retries exhausted<br/>dead-letter routing key| Exchange
    Exchange -->|signalx.alerts.dlq| DLQ[signalx.alerts.dlq]
```

In Docker Compose, the Gateway, Alert Service, and RabbitMQ join the externally created Docker network `signalx-network`. The Incident Service is not started by this Compose file; a separately managed container can join the same network later.

## 3. Project Structure

```text
.
├── api-gateway/
│   ├── src/main/java/com/signalx/gateway/
│   │   ├── ApiGatewayApplication.java
│   │   ├── config/SecurityConfig.java
│   │   └── dev/JwtTokenGenerator.java
│   ├── src/main/resources/application.yml
│   ├── src/test/java/com/signalx/gateway/ApiGatewayApplicationTests.java
│   ├── Dockerfile
│   ├── .dockerignore
│   ├── pom.xml
│   └── mvnw
├── alert-service/
│   ├── src/main/java/com/signalx/alert/
│   │   ├── config/RabbitMQConfig.java
│   │   ├── controller/
│   │   ├── exception/
│   │   ├── messaging/
│   │   ├── model/
│   │   └── service/
│   ├── src/main/resources/application.yml
│   ├── src/test/java/com/signalx/alert/
│   ├── Dockerfile
│   ├── .dockerignore
│   ├── pom.xml
│   └── mvnw
├── compose.yaml
└── README.md
```

Each service is an independent Maven project with its own Maven wrapper, source, tests, and Docker build. There is no Incident Service source tree in this repository.

## 4. Technology Stack

- Java 25
- Spring Boot 4.2.0
- Spring Cloud 2026.0.0 for the Gateway
- Spring Cloud Gateway Server WebMVC (Servlet/MVC-based; not WebFlux)
- Spring Security and OAuth2 Resource Server JWT support in the Gateway
- Maven wrapper in each service
- Spring AMQP / RabbitMQ in the Alert Service
- RabbitMQ 4 management image in Docker Compose
- Spring Boot Actuator and Jakarta Bean Validation
- Docker multi-stage builds using Java 25 JDK build images and Java 25 JRE runtime images

## 5. API Gateway and JWT Authentication

The Gateway listens on port `8080`. Its WebMVC routes are configured in `api-gateway/src/main/resources/application.yml`:

| Route | Destination |
|---|---|
| `/api/alerts/**` | `ALERT_SERVICE_URL`, default `http://localhost:8082` |
| `/api/incidents/**` | `INCIDENT_SERVICE_URL`, default `http://localhost:8081` |

The configured Gateway HTTP client timeouts are a 2-second connection timeout and a 10-second read timeout. In Compose, the backend destinations use Docker DNS names rather than `localhost`.

`SecurityConfig` enforces the following policy:

- `GET /actuator/health` is public.
- Requests under `/api/alerts/**` and `/api/incidents/**` require an authenticated JWT.
- Other requests are denied. Error dispatches are permitted so the application can render errors.
- CSRF is disabled and sessions are stateless.
- No scope or role is required; any otherwise-valid JWT is sufficient for these API paths.

The Gateway validates HS256 signatures using Nimbus. `JWT_SECRET` must be Base64-encoded and decode to at least 32 bytes. The secret is supplied through the environment and is not stored in Java source. Missing, invalid, or expired tokens are rejected by the resource server.

`JwtTokenGenerator` is a local development utility, not an HTTP endpoint or production identity provider. It reads the same `JWT_SECRET`, and generates an HS256 token with a subject, issue time, and 30-minute expiration. It does not add scope or role claims.

For local development, load your shell-compatible root `.env` values without printing them, then capture the generated token in a shell variable:

```bash
set -a
. ./.env
set +a
export JWT_TOKEN="$(cd api-gateway && ./mvnw -q \
  -Dspring-boot.run.main-class=com.signalx.gateway.dev.JwtTokenGenerator \
  spring-boot:run)"
```

Keep the token private and do not commit it.

## 6. Alert Service Functionality

The Alert Service listens on port `8082`. Its REST controller accepts a string `incidentId`, an `incidentType`, an optional client `severity` field, and a `message`. The service ignores the supplied severity and assesses it from the incident type and message.

New alerts receive a generated UUID, status `OPEN`, and a creation timestamp. Alert records are stored in a `ConcurrentHashMap`; they are not persisted to a database and are lost when the service process restarts. The service publishes an alert-created RabbitMQ event when an alert is created.

Invalid request fields return HTTP 400. An alert lookup using a valid UUID that is not present returns HTTP 404. The service does not provide update or delete endpoints.

The Alert Service itself does not configure JWT authentication. In the Compose file, its port is published to the host as `8082:8082`; calls through the Gateway are subject to Gateway JWT authentication, while direct calls to port `8082` bypass that Gateway policy. Restrict direct access appropriately in deployments.

## 7. Severity Assessment Rules

`SeverityAssessmentService` normalizes input to lowercase words, treating punctuation, spaces, and underscores as separators. It searches both incident type and description for whole-phrase indicators. The first matching level wins, evaluated from CRITICAL down to LOW:

| Severity | Current indicators |
|---|---|
| **CRITICAL** | `fire`, `explosion`, `life threat`, `safety hazard`, `life threatening`, `data loss`, `data breach`, `security breach`, `complete outage(s)`, `total outage(s)` |
| **HIGH** | `flood`, `major`, `widespread`, `outage(s)`, `unavailable`, `major degradation`, `capacity exhaustion`, `widespread failure(s)`, `many users affected` |
| **MEDIUM** | `intermittent`, `performance issue(s)`, `slow response(s)`, `degraded performance`, `elevated error rate(s)` |
| **LOW** | `minor`, `informational`, `cosmetic`, `no impact`, `no user impact`, `low impact` |

For example, `FIRE` is CRITICAL; `Flood` is HIGH; `PERFORMANCE_ISSUE` with “Slow response” is MEDIUM; and an informational incident can be LOW. A critical indicator takes priority over a lower-level indicator. An unknown incident with no recognized indicator defaults to MEDIUM.

These are deterministic phrase rules, not an AI classifier or a contextual/negation-aware analysis system.

## 8. RabbitMQ Architecture

The Alert Service declares the following durable topology:

- Direct exchange: `signalx.alerts.exchange`
- Main queue: `signalx.alerts.queue`
- Main routing key: `signalx.alerts.created`
- Dead Letter Queue: `signalx.alerts.dlq`
- Dead-letter routing key: `signalx.alerts.dlq`

The main queue is configured to dead-letter rejected messages to the same exchange using the DLQ routing key. `RabbitMQConfig` binds the DLQ to that key. Events are JSON-converted and contain:

```json
{
  "alertId": "generated-uuid",
  "incidentId": "INC002",
  "incidentType": "FIRE",
  "severity": "CRITICAL",
  "message": "Major fire spreading across multiple floors",
  "status": "OPEN",
  "createdAt": "2026-12-01T12:00:00Z"
}
```

The severity in the event is the server-assessed value, not the client-supplied value. Invalid alert requests do not create or publish an event. The severity-assessment-only endpoint also does not publish an event.

In Compose, RabbitMQ is reachable by the other containers at `rabbitmq:5672`. The Compose file does not publish RabbitMQ ports to the host; neither `5672` nor the management UI port `15672` is currently host-accessible. RabbitMQ data is stored in the `rabbitmq-data` named volume.

### RabbitMQ Management Dashboard

The `rabbitmq:4-management` image includes the RabbitMQ management dashboard. The usual local URL is [http://localhost:15672](http://localhost:15672), but it will **not be reachable with the current `compose.yaml`** because the `rabbitmq` service has no host port mapping.

To access the dashboard from the host, publish container port `15672` in the RabbitMQ service (for example, map `15672:15672`) and recreate that service. Once the port is published, log in with the `RABBITMQ_USERNAME` and `RABBITMQ_PASSWORD` values in the root `.env`; Compose passes these as RabbitMQ's initial default user and password. The dashboard displays exchanges, queues, bindings, messages, and consumers.

## 9. Notification Processing

`AlertEventListener` consumes events from `signalx.alerts.queue` and delegates to `NotificationService`. The current notification implementation logs a “Simulated alert notification” message containing the alert details. It does not send email or SMS and does not call an external notification provider.

The listener uses automatic acknowledgement. A successful `NotificationService.process` call completes normally; a runtime exception is logged and rethrown for retry handling.

## 10. Retry Mechanism and Dead Letter Queue

Production retry settings in `alert-service/src/main/resources/application.yml` are:

- Retry enabled, stateless.
- `max-retries: 3`: up to three retries after the initial delivery, for four processing attempts total.
- Exponential backoff starts at 1 second and doubles (1s, 2s, 4s); the configured maximum interval is 10 seconds.
- `default-requeue-rejected: false` prevents an exhausted message from being endlessly requeued.

After retries are exhausted, the rejected message is dead-lettered using the main queue’s configured exchange and routing key, then routed to `signalx.alerts.dlq`.

The existing `AlertEventRetryIntegrationTest` injects a test-only exception using a mock `NotificationService` and verifies four calls and receipt in a **separate test DLQ**. It uses shortened test backoff values and deletes its test topology afterward. It does not inject a failure into the running Alert Service or put a message in the production `signalx.alerts.dlq`.

## 11. API Endpoints with Sample Requests and Responses

The API examples below use the Gateway address. Set `JWT_TOKEN` to a locally generated token before calling protected routes.

### `GET /api/alerts`

Returns the alerts held in the current Alert Service process.

```bash
curl -i http://localhost:8080/api/alerts \
  -H "Authorization: Bearer $JWT_TOKEN"
```

Example response:

```json
[
  {
    "id": "generated-uuid",
    "incidentId": "INC002",
    "severity": "CRITICAL",
    "message": "Major fire spreading across multiple floors",
    "status": "OPEN",
    "createdAt": "2026-12-01T12:00:00Z"
  }
]
```

### `POST /api/alerts`

Creates an alert, assesses its severity, stores it in memory, and publishes an event. The optional `severity` request field is accepted for compatibility but ignored.

```bash
curl -i -X POST http://localhost:8080/api/alerts \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "incidentId": "INC002",
    "incidentType": "FIRE",
    "severity": "LOW",
    "message": "Major fire spreading across multiple floors"
  }'
```

Returns HTTP 201 Created, a `Location` header for `/api/alerts/{id}`, and a response similar to:

```json
{
  "id": "generated-uuid",
  "incidentId": "INC002",
  "severity": "CRITICAL",
  "message": "Major fire spreading across multiple floors",
  "status": "OPEN",
  "createdAt": "2026-12-01T12:00:00Z"
}
```

### `GET /api/alerts/{id}`

Looks up an alert by its UUID:

```bash
curl -i "http://localhost:8080/api/alerts/${ALERT_ID}" \
  -H "Authorization: Bearer $JWT_TOKEN"
```

Set `ALERT_ID` to the UUID returned by alert creation. The endpoint returns HTTP 200 when found, 404 when the UUID is valid but no alert exists, and 400 for an invalid UUID path value.

### `POST /api/alerts/assess-severity`

Assesses severity for an incident without creating or storing an alert and without publishing a RabbitMQ event. The numeric incident ID is returned unchanged. `location` is required by request validation but is not currently used by the assessment rules.

```bash
curl -i -X POST http://localhost:8080/api/alerts/assess-severity \
  -H "Authorization: Bearer $JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "incidentId": 42,
    "type": "Flood",
    "location": "Riverside",
    "description": "Heavy rainfall is causing the river to rise"
  }'
```

Returns HTTP 200:

```json
{
  "incidentId": 42,
  "severity": "HIGH"
}
```

The request fields `incidentId`, `type`, `location`, and `description` are required. The endpoint is covered by the Gateway’s `/api/alerts/**` authentication rule.

### `GET /actuator/health`

The Gateway health endpoint is public:

```bash
curl -i http://localhost:8080/actuator/health
```

Missing, invalid, or expired JWTs on protected Gateway routes are rejected with HTTP 401.

## 12. Environment Variables and `.env` Setup

Docker Compose reads a root-level `.env` file. Use a placeholder-only `.env.example` as a template, copy it to `.env`, and replace the placeholders with your local values. This checkout currently does not contain a root `.env.example`; the following is a template you can save as `.env.example`:

```dotenv
JWT_SECRET=<base64-encoded-key-placeholder>
RABBITMQ_USERNAME=<rabbitmq-username-placeholder>
RABBITMQ_PASSWORD=<rabbitmq-password-placeholder>
INCIDENT_SERVICE_URL=http://incident-service:8081
```

Keep the real `.env` private and excluded from version control; only the placeholder `.env.example` belongs in version control. Do not put actual passwords, JWT secrets, or tokens in this README or in `.env.example`.

Generate a suitable JWT secret locally with:

```bash
openssl rand -base64 32
```

Put generated secrets only in your local `.env`; do not put generated output in this README, source code, or `.env.example`.

| Variable | Used by | Purpose |
|---|---|---|
| `JWT_SECRET` | Compose and Gateway | Base64 HS256 key; must decode to at least 32 bytes |
| `RABBITMQ_USERNAME` | Compose and Alert Service | RabbitMQ application/default user |
| `RABBITMQ_PASSWORD` | Compose and Alert Service | RabbitMQ password |
| `INCIDENT_SERVICE_URL` | Compose and Gateway | Optional incident route destination; Compose defaults to `http://incident-service:8081` |
| `ALERT_SERVICE_URL` | Gateway configuration | Alert route destination; Compose sets `http://alert-service:8082` |
| `RABBITMQ_HOST` | Alert Service | Broker hostname; Compose sets `rabbitmq` |
| `RABBITMQ_PORT` | Alert Service | Broker port; Compose sets `5672` |

Compose requires `JWT_SECRET`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD`. The application YAML also has local-development defaults for RabbitMQ settings; use private environment values for real deployments. RabbitMQ initializes its default credentials when its data volume is first created. Changing environment values later does not automatically change the credentials already stored in that volume.

## 13. Docker Deployment Instructions

Prerequisites: Docker with the Compose plugin, and the root `.env` configured as described above. The Compose network is external and must exist before starting the stack. RabbitMQ is available to containers at `rabbitmq:5672`, but neither its AMQP port nor dashboard port is published to the host by the current Compose configuration.

From the repository root:

```bash
docker network inspect signalx-network >/dev/null 2>&1 || \
  docker network create signalx-network

docker compose config -q
docker compose build
docker compose up -d
docker compose ps
```

`docker compose config -q` validates the configuration without printing interpolated environment values. The Compose stack contains the `rabbitmq`, `alert-service`, and `api-gateway` services; it does not contain the Incident Service. RabbitMQ has a health check, and Alert Service waits for RabbitMQ to become healthy. The Gateway and Alert Service publish ports `8080` and `8082` to the host. RabbitMQ has no host port mappings in the current Compose file, so the management dashboard at `http://localhost:15672` requires adding a `15672:15672` mapping before it can be accessed from the host.

Check service logs:

```bash
docker compose logs -f api-gateway alert-service rabbitmq
```

Check the Gateway health endpoint:

```bash
curl -i http://localhost:8080/actuator/health
```

Stop the containers while retaining them:

```bash
docker compose stop
```

Remove the Compose containers and default network attachments:

```bash
docker compose down
```

The external `signalx-network` and named `rabbitmq-data` volume are retained by these commands. Avoid deleting the RabbitMQ volume unless you intentionally want to discard its persisted broker data. Ensure host ports `8080` and `8082` are available before starting Compose.

Both Dockerfiles use multi-stage Java 25 builds with the service Maven wrapper, skip tests during image packaging, and run the resulting JAR as non-root UID `10001`. Run tests separately as described below.

## 14. Running Tests

Run the Gateway tests with Java 25:

```bash
cd api-gateway
./mvnw test
```

Run all Alert Service tests with Java 25 and a reachable RabbitMQ broker configured through `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD`:

```bash
cd alert-service
./mvnw test
```

The retry integration test requires a RabbitMQ broker. To run the Alert Service test suite against the Compose broker without publishing RabbitMQ ports to the host, run a temporary Java 25 test container from the repository root. The root `.env` supplies the broker credentials:

```bash
docker run --rm \
  --network signalx-network \
  --env-file .env \
  -e RABBITMQ_HOST=rabbitmq \
  -e RABBITMQ_PORT=5672 \
  -v "$PWD/alert-service:/workspace" \
  -w /workspace \
  eclipse-temurin:25-jdk \
  ./mvnw test
```

Tests cover Gateway context loading; Alert creation/retrieval, validation and controller responses; severity rule cases and precedence; event publishing/conversion; RabbitMQ topology; notification logging; and isolated retry/DLQ behavior.

## 15. Integration Instructions for the Separately Developed Incident Service

The Incident Service is not implemented or started by this repository. The Gateway route is already configurable for `/api/incidents/**`; in Compose its destination defaults to `http://incident-service:8081`.

The teammate can attach a separately run container to the shared external network with the alias expected by that URL. Set `INCIDENT_CONTAINER` to the actual container name first:

```bash
docker network connect --alias incident-service signalx-network "$INCIDENT_CONTAINER"
```

The Incident Service container must listen on port `8081` on its container network interface. If the teammate uses a separate Compose project, that project can declare `signalx-network` as an external network and attach its Incident Service container with the `incident-service` network alias.

The service can request severity from Alert Service at `http://alert-service:8082/api/alerts/assess-severity` on the shared Docker network, or through the Gateway’s authenticated `http://api-gateway:8080/api/alerts/assess-severity` route. Calls through the Gateway require a valid JWT. The assessment endpoint only returns the incident ID and assessed severity; it does not create an alert or publish a RabbitMQ event.

### Expected Incident Service Workflow

The separately developed Incident Service is expected to:

1. Receive an incident report.
2. Call `POST /api/alerts/assess-severity` with the incident ID, type, location, and description.
3. If assessment succeeds, save the incident with the returned severity.
4. If Alert Service is unavailable, save the incident with severity `PENDING`.
5. Reassess pending incidents when Alert Service becomes available.
6. Update each incident record with the newly assessed severity.

Incident persistence, the `PENDING` fallback, reassessment scheduling, and incident-record updates are responsibilities of the separately developed Incident Service; none of these workflows are implemented in this repository. The assessment request’s numeric `incidentId` is independent of the existing Alert API’s string `incidentId`.

## 16. Known Limitations and Future Enhancements

- The Incident Service is developed separately and is not part of this repository or Compose stack.
- Alert storage is in-memory only; alerts are not durable and are not shared across service replicas.
- There is no database, transactional outbox, or transactional coupling between storing an alert and publishing its event.
- Notification delivery only writes logs; no email, SMS, or external provider is integrated.
- Severity assessment uses fixed whole-phrase keyword rules, does not use `location`, and does not understand context or negation.
- There is no production failure-injection switch. The retry integration test uses a mock and isolated test queues, so it does not prove a failure in the deployed listener reaches the production DLQ.
- The Gateway enforces JWT authentication, but the Alert Service does not. Direct access to the published Alert Service port bypasses Gateway security.
- The root Compose file health-checks RabbitMQ; it does not define health checks for Gateway or Alert Service.
- RabbitMQ's AMQP port and management UI port are not published to the host by the current Compose file. The management dashboard URL becomes usable from the host only after publishing port `15672`.
- Keep `.env` private and excluded from version control; commit only a placeholder-only `.env.example`.
- A root `.env.example` is not currently present in this checkout; its placeholder template is documented in the environment setup section.

Potential future work includes durable alert storage, stronger delivery guarantees such as an outbox, real notification integrations, explicit health checks for application containers, and integration tests that exercise production queue bindings in an isolated deployment environment.
