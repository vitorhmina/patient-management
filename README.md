# Patient Management Microservices System

Distributed system for managing patients, appointments, billing, and related workflows. Built with Spring Boot and designed around event-driven communication.

---

## Overview

The system is split into independent services communicating through Kafka and gRPC. Each service owns its own data and handles a specific domain responsibility.

The goal is to reduce coupling between services while keeping read operations fast and resilient.

---

## Key Design Decisions


-  Microservices architecture
-  Event-driven communication (Kafka)
-  CQRS-style read optimization (Appointment Service cache)
-  gRPC communication (Billing Service)
-  Redis caching layer
-  API Gateway with rate limiting
-  Authentication & Authorization
-  Pagination, sorting, search APIs
-  Centralized observability (Prometheus + Grafana)
-  Dockerized deployment


---

## Event Flow Example

Patient created:

- Patient Service writes to DB
- Emits Kafka event
- Appointment Service updates its local cache
- Billing Service triggers billing account creation
- Analytics Service records event

---

## Tech Stack

- Java 21 + Spring Boot
- Kafka
- gRPC
- Redis
- PostgreSQL
- Docker
- Prometheus / Grafana
