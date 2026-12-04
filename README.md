# Patient Management

[![Tests](https://github.com/vitorhmina/patient-management/actions/workflows/tests.yml/badge.svg?branch=main)](https://github.com/vitorhmina/patient-management/actions/workflows/tests.yml)

A backend for managing patients and their appointments, built as six Spring Boot microservices. They talk to each other over REST, gRPC and Kafka, behind one API gateway that handles login checks and rate limiting.

**Stack:** Java 21, Spring Boot 4, Spring Cloud Gateway, Kafka, gRPC, PostgreSQL, Redis, Resilience4j, Prometheus, Grafana, Docker Compose

## Architecture

```mermaid
flowchart LR
    client([Client]) -->|REST| gateway["<b>API gateway</b><br/>Spring Cloud Gateway"]
    gateway -->|login, token check| auth["<b>Auth service</b><br/>Spring Security, JWT"]
    gateway -->|REST| patient["<b>Patient service</b><br/>Spring Boot, Resilience4j"]
    gateway -->|REST| appointment["<b>Appointment service</b><br/>Spring Boot"]
    gateway -->|REST| billing["<b>Billing service</b><br/>Spring Boot, gRPC"]
    gateway -->|REST| analytics["<b>Analytics service</b><br/>Spring Boot"]
    gateway -.->|rate limits| redis[("Redis")]

    patient -->|gRPC| billing
    patient -.->|cached pages| redis
    patient -->|Protobuf events| kafka{{"Apache Kafka"}}
    patient -->|billing request, if gRPC fails| kafka
    kafka --> appointment
    kafka --> billing
    kafka --> analytics

    auth --- authdb[("PostgreSQL")]
    patient --- patientdb[("PostgreSQL")]
    appointment --- appointmentdb[("PostgreSQL")]
    billing --- billingdb[("PostgreSQL")]
    analytics --- analyticsdb[("PostgreSQL")]

    prometheus["Prometheus"] -.->|metrics| patient
    grafana["Grafana"] -.->|charts| prometheus
```

| Service | What it does | Port on your machine |
| --- | --- | --- |
| API gateway | Single entry point: routing, token check, rate limiting | 4004 |
| Auth service | Login and JWT validation | through the gateway |
| Patient service | Create, update, delete, list and search patients | 4000 |
| Appointment service | Book, change, cancel and list appointments | through the gateway |
| Billing service | Opens a billing account for each new patient | 4001, gRPC on 9001 |
| Analytics service | Counts new patients per day | 4002 |
| Prometheus, Grafana | Metrics | 9090, 3000 |

Ports 4000, 4001, 4002 and 9001 are open for debugging and skip the gateway, so they have no login check.

## Run it

You need Docker.

```bash
git clone https://github.com/vitorhmina/patient-management.git
cd patient-management
cp .env.example .env
echo "JWT_SECRET=$(openssl rand -base64 32)" >> .env
docker compose up --build
```

The first build downloads every dependency and can take 15 minutes. The services are ready when each one has logged `Started ...Application`.

### Try it

Log in with the sample user and keep the token:

```bash
TOKEN=$(curl -s localhost:4004/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"testuser@test.com","password":"password123"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')
```

List patients, two per page, with names from Z to A:

```bash
curl -H "Authorization: Bearer $TOKEN" "localhost:4004/api/patients?page=1&size=2&sort=desc&sortField=name"
```

```json
{"patients":[{"id":"223e4567-...","name":"Sophia Clark", ...}, ...],"page":1,"size":2,"totalPages":8,"totalElements":15}
```

Create a patient:

```bash
curl -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" localhost:4004/api/patients \
  -d '{"name":"Zoe Zimmer","email":"zoe@example.com","address":"1 Main St","dateOfBirth":"1995-09-09","registeredDate":"2026-01-10"}'
```

### Endpoints

All of them go through the gateway at `localhost:4004`. Everything under `/api` needs the token. `testuser@test.com` is an admin, and `receptionist@test.com` is a normal user with the same password.

| Method | Path | |
| --- | --- | --- |
| POST | `/auth/login` | returns a token, valid for 10 hours |
| GET | `/auth/validate` | checks a token |
| GET | `/api/patients` | `page`, `size`, `sort` (`asc` or `desc`), `sortField`, `search` (by name) |
| GET | `/api/patients/{id}` | one patient |
| POST | `/api/patients` | create |
| PUT | `/api/patients/{id}` | update |
| DELETE | `/api/patients/{id}` | delete (admins only) |
| GET | `/api/billing-accounts/{patientId}` | the patient's billing account |
| GET | `/api/analytics/new-patients` | new patients per day; `from` and `to`, e.g. `2026-01-31` |
| GET | `/api/appointments` | `from` and `to`, e.g. `2025-05-01T00:00:00` |
| POST | `/api/appointments` | book: `patientId`, `startTime`, `endTime`, `reason` |
| PUT | `/api/appointments/{id}` | change the time or reason |
| DELETE | `/api/appointments/{id}` | cancel |

The OpenAPI descriptions are at `/api-docs/auth`, `/api-docs/patients` and `/api-docs/appointments`.

`api-requests/` and `grpc-requests/` have ready-made requests for IntelliJ's HTTP client.

### Tests

Each service has its own tests. The ones that need PostgreSQL or Kafka start them with Testcontainers, so Docker has to be running:

```bash
cd patient-service
mvn verify
```

The end-to-end tests call the running system through the gateway. They cover login, patients, appointments, billing accounts, analytics, the API docs and the rate limit:

```bash
cd e2e-tests
mvn test
```

GitHub Actions runs all of them on every pull request and every push to `main`.

## What happens when a patient is created

1. The gateway checks the rate limit, then asks the auth service whether the token is valid.
2. The patient service checks that the email is new, then saves the patient together with a `patient.created` event.
3. It calls the billing service over gRPC to open a billing account. If that fails, it puts the request on Kafka instead, and the patient is still created.
4. A background job sends the event to Kafka for the other services. Billing also uses it to open the account if the request in step 3 never arrived.

When a patient is deleted, a `patient.deleted` event closes their billing account and removes their appointments.

## Design decisions

- **gRPC for billing, Kafka for everything else.** Opening a billing account is a request that needs an answer. The other services only need to know that a patient changed, so they get an event and the patient service doesn't wait for them.
- **A time limit and a circuit breaker around billing.** Each call gets 3 seconds. When billing keeps failing, Resilience4j stops calling it for 10 seconds and requests go straight to the Kafka fallback.
- **One billing account per patient, even if the request arrives twice.** That happens when billing answers too late and the request is also queued on Kafka. A unique constraint in the database makes the second request return the existing account.
- **The appointment service keeps its own copy of patient names.** It can show appointments without calling the patient service, so it works even when that service is down. The cost is that names can be briefly out of date.
- **An outbox for events.** Events are saved in the same database transaction as the change they describe, and sent to Kafka afterwards. If Kafka is down, they wait instead of getting lost.
- **A database per service.** No service reads another one's tables, so each can change its own schema.
- **Login checks and rate limits in the gateway.** They're written once instead of in every service. Each IP address gets 5 requests per second, counted in Redis so the limit holds with several gateways.
- **Patient pages cached in Redis for 10 minutes.** Any change to a patient clears them. Searches aren't cached, because they rarely repeat.
- **Protobuf for events as well as gRPC.** Events have a defined schema and stay small.

## Monitoring

Prometheus collects the patient service's metrics, including a counter of cache misses (`custom_redis_cache_miss_total`). To chart them, open Grafana at `localhost:3000` (user and password `admin`) and add a Prometheus data source with the URL `http://prometheus:9090`.
