# Patient Management

[![Tests](https://github.com/vitorhmina/patient-management/actions/workflows/tests.yml/badge.svg?branch=main)](https://github.com/vitorhmina/patient-management/actions/workflows/tests.yml)

A backend for managing patients and their appointments, built as six Spring Boot microservices. They talk to each other over REST, gRPC and Kafka, behind one API gateway that handles login checks and rate limiting.

**Stack:** Java 21, Spring Boot 4, Spring Cloud Gateway, Kafka, gRPC, PostgreSQL, Flyway, Redis, Resilience4j, OpenTelemetry, Tempo, Loki, Prometheus, Grafana, Docker Compose

## Architecture

![Architecture: a Spring Cloud Gateway in front of five Spring Boot services, which use PostgreSQL, Redis, gRPC and Kafka, with OpenTelemetry sending traces, logs and metrics to Grafana](docs/architecture.drawio.svg)

| Service | What it does | Port on your machine |
| --- | --- | --- |
| API gateway | Single entry point: routing, token check, rate limiting | 4004 |
| Auth service | Login, refresh tokens, logout and JWT validation | through the gateway |
| Patient service | Create, update, delete, list and search patients | through the gateway |
| Appointment service | Book, change, cancel and list appointments | through the gateway |
| Billing service | Opens a billing account for each new patient | through the gateway |
| Analytics service | Counts new patients per day | through the gateway |
| Grafana | Dashboard for traces, logs and metrics | 3000 |
| Tempo, Prometheus | Traces and metrics | 3200, 9090 |

The gateway is the only way into the services, so every request is checked. The databases, Kafka, Redis and the monitoring tools can only be reached from the computer that runs them.

Each service has its own database, and Flyway creates its tables from the scripts in `src/main/resources/db/migration`. Docker Compose also loads some sample patients, appointments and users from `db/sample-data`.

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

Use [Postman](https://www.postman.com/downloads/):

1. Click **Import** and choose [`postman/patient-management.postman_collection.json`](postman/patient-management.postman_collection.json).
2. Open **1. Log in** and send **Log in**. It saves the tokens for the other requests.
3. Send any other request. They work from top to bottom: create a patient, see their billing account, book an appointment, then check what a receptionist isn't allowed to do.

### Endpoints

All of them go through the gateway at `localhost:4004`. Everything under `/api` needs the token. `testuser@test.com` is an admin, and `receptionist@test.com` is a normal user with the same password.

| Method | Path | |
| --- | --- | --- |
| POST | `/auth/login` | returns an access token, valid for 15 minutes, and a refresh token |
| POST | `/auth/refresh` | swaps a refresh token for new tokens; each one works once |
| POST | `/auth/logout` | ends the login, so its tokens stop working straight away |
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

`api-requests/` has ready-made requests for IntelliJ's HTTP client.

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
- **Short access tokens, refresh tokens that work once, and real logout.** Access tokens last 15 minutes. A new one comes from the refresh token, which is replaced every time. If an old refresh token is used again, someone has copied it, so the whole login ends. Refresh tokens are stored only as SHA-256 hashes. Each access token names its login, and the auth service checks that the login hasn't ended, so logging out works at once instead of when the token expires.
- **Patient pages cached in Redis for 10 minutes.** Any change to a patient clears them. Searches aren't cached, because they rarely repeat.
- **Protobuf for events as well as gRPC.** Events have a defined schema and stay small.

## Monitoring

Open Grafana at `localhost:3000` (user and password `admin`). It starts with this dashboard:

![Grafana dashboard with requests per second, response times, failed requests, memory, latest requests and warnings](docs/dashboard.png)

Every service runs with the OpenTelemetry agent, which sends traces to Tempo, logs to Loki and metrics to Prometheus. Click a request under "Latest requests" to follow it through the services. A new patient can be followed from the gateway to the services that receive the Kafka event.

Prometheus also counts cache misses in the patient service (`custom_redis_cache_miss_total`).
