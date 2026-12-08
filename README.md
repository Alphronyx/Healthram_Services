# HealthRam Service

Chronic medicine delivery platform – prescription verification, ordering, pharmacy fulfilment and delivery.

---

## Tech Stack

| Concern | Library | Version |
|---|---|---|
| Framework | Spring Boot | 3.4.6 |
| Language | Java | 21 LTS (virtual threads enabled) |
| Database | PostgreSQL | 16 |
| Migrations | Flyway | (Boot managed) |
| Cache | Redis 7 / Lettuce | (Boot managed) |
| Messaging | Apache Kafka (AWS MSK in prod) | (Boot managed) |
| Security | Spring Security + JJWT | 0.12.6 |
| Resiliency | Resilience4j | 2.2.0 |
| Storage | AWS S3 SDK v2 | 2.26.12 |
| API Docs | Springdoc OpenAPI 3 | 2.8.8 |
| Mapping | MapStruct | 1.6.3 |
| Formatting | Spotless + Google Java Format | — |

---

## Running Locally

### 1. Start infrastructure

```bash
docker-compose up -d
```

This starts:
- PostgreSQL 16 on port `5432`
- Redis 7 on port `6379`
- Kafka (KRaft) on port `9092`
- Kafka UI on [http://localhost:8090](http://localhost:8090)

### 2. Run the application

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

The local profile uses `spring.jpa.hibernate.ddl-auto=update` so Hibernate creates all tables automatically on first start. No Flyway migration needed locally.

### 3. Access

| URL | Description |
|---|---|
| http://localhost:8080/healthram/api/swagger-ui.html | Swagger UI |
| http://localhost:8080/healthram/api/actuator/health | Health check |
| http://localhost:8080/healthram/api/v3/api-docs | OpenAPI JSON |

---

## Running Tests

```bash
mvn test
```

The `test` profile uses H2 in-memory database with Redis and Kafka excluded from the context, so no Docker is required for unit/context-load tests.

---

## Package Structure

```
com.healthram
├── HealthRamApplication.java
├── config/           # All @Configuration classes
├── common/           # Shared: exceptions, ApiResponse, constants, utils, audit, validation
├── domain/           # 12 business domains
│   ├── auth/         # OTP sign-in, JWT
│   ├── patient/      # Profile management
│   ├── prescription/ # Upload, review, verify
│   ├── order/        # Cart, checkout, payment
│   ├── medicine/     # Catalogue
│   ├── pharmacy/     # Partner onboarding
│   ├── delivery/     # OTP confirmation, tracking
│   ├── care/         # Dose schedule (MVP1B)
│   ├── notification/ # SMS, WhatsApp, push
│   ├── billing/      # Invoices, refunds
│   ├── support/      # Tickets
│   └── admin/        # Operations overview
└── infrastructure/   # Kafka producers, Redis cache, S3
```

See `.kiro/steering/healthram-coding-standards.md` for all naming conventions and rules.

---

## Environment Variables

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/healthram_db` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `healthram_app` | DB username |
| `DB_PASSWORD` | `healthram_local` | DB password |
| `REDIS_HOST` | `localhost` | Redis host |
| `REDIS_PORT` | `6379` | Redis port |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka brokers |
| `JWT_SECRET_KEY` | *(base64 dev key)* | HMAC-SHA JWT signing key |
| `AWS_REGION` | `ap-south-1` | AWS region |
| `AWS_S3_BUCKET` | `healthram-prescriptions-local` | S3 bucket name |
| `AWS_S3_ENABLED` | `false` | Enable real S3 calls |
| `SPRING_PROFILES_ACTIVE` | `local` | Active Spring profile |
