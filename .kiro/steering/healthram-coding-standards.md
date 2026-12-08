# HealthRam Coding Standards and Conventions

This steering file is **always included** in every Kiro session for the `healthram-service` project.
Follow every rule here when reading, writing, or reviewing code.

---

## 1. Project Identity

| Property | Value |
|---|---|
| Group ID | `com.healthram` |
| Artifact ID | `healthram-service` |
| Base package | `com.healthram` |
| Java version | 21 LTS |
| Spring Boot | 3.4.6 |
| Server port | `8080` |
| Context path | `/healthram/api` |
| DB schema | `healthram` |

---

## 2. Package Structure (non-negotiable)

```
com.healthram
├── HealthRamApplication.java          # @SpringBootApplication entry point
├── config/                            # All Spring @Configuration classes only
│   ├── security/                      # SecurityConfig, SecurityProperties, CorsProperties
│   ├── cache/                         # RedisConfig
│   ├── kafka/                         # KafkaConfig
│   ├── aws/                           # AwsS3Config
│   ├── web/                           # WebMvcConfig, CorsProperties
│   ├── datasource/                    # AuditConfig
│   ├── openapi/                       # OpenApiConfig
│   └── AppProperties.java             # @ConfigurationProperties(prefix="healthram")
├── common/                            # Shared framework code, NO business logic
│   ├── exception/                     # HealthRamException hierarchy + GlobalExceptionHandler
│   ├── response/                      # ApiResponse<T> record
│   ├── constant/                      # AppConstants, ErrorCodes, KafkaTopics, CacheKeyConstants
│   ├── util/                          # OtpUtil, DateTimeUtil, PhoneUtil (pure static helpers)
│   ├── audit/                         # AuditableEntity (@MappedSuperclass)
│   └── validation/                    # Custom Jakarta constraint annotations
├── domain/                            # Business domains — 12 total
│   ├── auth/                          # OTP sign-in, JWT issuance
│   ├── patient/                       # Patient profile, addresses, allergies, consents
│   ├── prescription/                  # Upload, pharmacist review, verify/reject
│   ├── order/                         # Cart, checkout, payment (Cashfree), status
│   ├── medicine/                      # Catalogue, refill eligibility
│   ├── pharmacy/                      # Partner onboarding, fulfilment, delivery handover
│   ├── delivery/                      # OTP confirmation, India Post tracking
│   ├── care/                          # Dose schedule, dose logs (MVP1B)
│   ├── notification/                  # SMS, WhatsApp, push dispatch
│   ├── billing/                       # Invoices, refunds, payment history
│   ├── support/                       # Tickets, grievances
│   └── admin/                         # Operations overview, exception workbench, rules/catalogue
└── infrastructure/                    # Technical adapters (Kafka, S3, external REST)
    ├── kafka/
    │   ├── producer/
    │   └── consumer/
    ├── cache/
    └── storage/
```

**Within every domain, the sub-package layout is fixed:**
```
<domain>/
  controller/     # @RestController — HTTP layer only, no business logic
  service/        # Service interface + impl/ sub-package for implementations
  repository/     # Spring Data JPA repositories
  entity/         # JPA @Entity classes
  dto/
    request/      # Inbound POJOs / Records
    response/     # Outbound POJOs / Records
  mapper/         # MapStruct @Mapper interfaces
  enums/          # Domain-specific enums (if any)
```

---

## 3. Naming Conventions

### 3.1 Classes

| Type | Convention | Example |
|---|---|---|
| Entity | `{Domain}` (noun, singular) | `Patient`, `Prescription`, `Order` |
| Repository | `{Entity}Repository` | `PatientRepository` |
| Service interface | `{Domain}Service` | `PatientService` |
| Service impl | `{Domain}ServiceImpl` | `PatientServiceImpl` (in `impl/` sub-package) |
| Controller | `{Domain}Controller` | `PatientController` |
| Mapper | `{Domain}Mapper` | `PatientMapper` |
| Request DTO | `{Action}{Domain}Request` | `RegisterPatientRequest`, `PlaceOrderRequest` |
| Response DTO | `{Domain}Response` or `{Domain}{Detail}Response` | `PatientProfileResponse`, `OrderSummaryResponse` |
| Exception | `{Domain}{Reason}Exception` | `PatientNotFoundException`, `InvalidOtpException` |
| Config | `{Concern}Config` | `SecurityConfig`, `RedisConfig` |
| Properties | `{Concern}Properties` | `SecurityProperties`, `CorsProperties` |
| Event (Kafka) | `{Domain}{Action}Event` | `PrescriptionVerifiedEvent`, `OrderPlacedEvent` |
| Constants interface | `{Domain}Constants` or top-level enum | `ErrorCodes`, `KafkaTopics` |

### 3.2 Methods

| Type | Convention | Example |
|---|---|---|
| Service find one | `find{Entity}By{Criteria}` | `findPatientByMobileNumber` |
| Service find many | `findAll{Entity}By{Criteria}` | `findAllOrdersByPatientId` |
| Service create | `create{Entity}` | `createPatient` |
| Service update | `update{Entity}` | `updatePatientProfile` |
| Service delete | `delete{Entity}` | `deletePatient` |
| Service business op | `{verb}{Noun}` | `verifyPrescription`, `confirmDelivery` |
| Controller | Match service name | `createPatient`, `findPatientById` |
| Repository custom query | `findBy{Field}[And{Field}]` | `findByMobileNumberAndStatus` |

### 3.3 Variables and Fields

- Use **camelCase** for all Java variables and fields.
- Prefer full words over abbreviations: `patientId` not `pid`, `mobileNumber` not `mob`.
- Boolean fields: `is{State}` or `has{State}` — example: `isActive`, `hasAllergies`.
- Collections: plural noun — `patients`, `prescriptions`, `orderItems`.
- Constants: `UPPER_SNAKE_CASE` in `enum` or `static final`.

### 3.4 Database

| Object | Convention | Example |
|---|---|---|
| Schema | `healthram` | — |
| Table | `snake_case`, plural | `patients`, `prescriptions`, `order_items` |
| Column | `snake_case` | `mobile_number`, `created_at`, `is_active` |
| Primary key | `id` (UUID) | `id UUID DEFAULT gen_random_uuid()` |
| Foreign key | `{referenced_table_singular}_id` | `patient_id`, `pharmacy_id` |
| Index | `idx_{table}_{columns}` | `idx_patients_mobile_number` |
| Unique constraint | `uq_{table}_{columns}` | `uq_patients_mobile_number` |
| Foreign key constraint | `fk_{table}_{ref_table}` | `fk_prescriptions_patients` |
| Flyway migration | `V{n}__{description}.sql` | `V1__create_initial_schema.sql` |

### 3.5 REST API URLs

- **Base**: `/healthram/api/v1`
- Format: `/{domain-plural}/{id}/{sub-resource}`
- Kebab-case for multi-word paths: `/order-items`, `/support-tickets`
- HTTP verbs: `GET` read, `POST` create, `PUT` full update, `PATCH` partial update, `DELETE` remove

| Operation | URL pattern |
|---|---|
| List | `GET /patients` |
| Get one | `GET /patients/{id}` |
| Create | `POST /patients` |
| Update | `PUT /patients/{id}` |
| Partial update | `PATCH /patients/{id}` |
| Delete | `DELETE /patients/{id}` |
| Sub-resource | `GET /patients/{id}/prescriptions` |
| Action (not CRUD) | `POST /prescriptions/{id}/verify` |

### 3.6 Kafka Topics

Format: `healthram.{domain}.{event}` — all lowercase kebab-case.

```
healthram.auth.otp-requested
healthram.prescription.uploaded
healthram.prescription.verified
healthram.prescription.rejected
healthram.order.placed
healthram.order.accepted
healthram.order.packed
healthram.order.dispatched
healthram.order.delivered
healthram.order.cancelled
healthram.delivery.otp-verified
healthram.notification.sms-requested
healthram.notification.whatsapp-requested
healthram.billing.refund-initiated
healthram.support.ticket-raised
```

### 3.7 Redis Cache Keys

Format: `healthram:{domain}:{identifier}:{qualifier}`

```
healthram:auth:otp:{mobileNumber}            # OTP value
healthram:auth:otp-attempts:{mobileNumber}   # attempt counter
healthram:auth:lock:{mobileNumber}           # lockout flag
healthram:auth:session:{sessionId}           # JWT session
healthram:medicine:catalogue:{pinCode}       # cached medicine list
healthram:delivery:otp:{orderId}             # 4-digit delivery OTP
```

### 3.8 Error Codes

Format: `HR{DOMAIN_PREFIX}{3-digit-number}` — always uppercase.

| Prefix | Domain | Example |
|---|---|---|
| `HRGEN` | Generic/Infrastructure | `HRGEN001` |
| `HRAUTH` | Authentication/OTP | `HRAUTH001` |
| `HRPAT` | Patient | `HRPAT001` |
| `HRPRES` | Prescription | `HRPRES001` |
| `HRORD` | Order | `HRORD001` |
| `HRMED` | Medicine | `HRMED001` |
| `HRPHA` | Pharmacy | `HRPHA001` |
| `HRDEL` | Delivery | `HRDEL001` |
| `HRCARE` | Care/Dose | `HRCARE001` |
| `HRBIL` | Billing | `HRBIL001` |
| `HRSUP` | Support | `HRSUP001` |
| `HRADM` | Admin | `HRADM001` |
| `HRS3` | Storage/S3 | `HRS3001` |

---

## 4. Exception Hierarchy (strict)

```
RuntimeException
  └── HealthRamException                # root; holds errorCode + httpStatus
        ├── PatientNotFoundException    # 404
        ├── PrescriptionException       # 422
        ├── InvalidOtpException         # 400
        ├── OtpExpiredException         # 400
        ├── OrderException              # 422
        ├── PharmacyException           # 422
        ├── StorageException            # 500
        └── (add new subclass per domain — never throw HealthRamException directly)
```

- Every exception carries: `errorCode: String` + `httpStatus: HttpStatus`.
- `GlobalExceptionHandler` maps every exception to `ApiResponse<Void>`.
- Never catch-and-swallow exceptions. Use `log.error(...)` with the exception before re-throwing or wrapping.
- Catch checked exceptions at the infrastructure boundary only; wrap them in a typed `HealthRamException` subclass.

---

## 5. API Response Contract

Always return `ApiResponse<T>` from every controller:

```java
// Success
ApiResponse.success("HR_SUCCESS", 200, "Patient retrieved successfully", data)
// Created
ApiResponse.created("HR_SUCCESS", "Patient registered successfully", data)
// Error — handled by GlobalExceptionHandler automatically
ApiResponse.error(httpStatus, errorCode, message)
```

The record shape (never change):
```json
{
  "errorCode": "HR_SUCCESS",
  "httpStatusCode": 200,
  "message": "Patient retrieved successfully",
  "data": { ... },
  "timestamp": "2026-10-18T14:35:22.000Z"
}
```

---

## 6. Java 21 Usage Rules

| Feature | When to use |
|---|---|
| **Records** | All DTOs (request + response), value objects, Kafka event payloads |
| **Sealed classes** | Domain event hierarchies, discriminated unions |
| **Pattern matching `instanceof`** | Exception handlers, `switch` over types |
| **Text blocks** | JPQL queries longer than one line, SQL constants, JSON in tests |
| **Switch expressions** | Replace multi-branch `if/else`, map enum to value |
| **Virtual threads** | Enabled globally via `spring.threads.virtual.enabled=true` |
| **`var`** | Local variable inference when type is obvious from RHS |

**Do NOT use**:
- Deprecated `Date`/`Calendar` — use `java.time.*` exclusively.
- Raw types — always parameterize generics.
- `Optional` as a field or method parameter — only as return type.
- `static` mutable state — use Spring beans.

---

## 7. Entity Rules

- Extend `AuditableEntity` for all JPA entities (provides `createdAt`, `updatedAt`, `createdBy`, `updatedBy`).
- Primary key: `UUID` generated by PostgreSQL `gen_random_uuid()`. Annotation: `@GeneratedValue(strategy = GenerationType.UUID)`.
- Use `@Column(nullable = false)` explicitly on all required fields.
- Never use `@Data` from Lombok on entities — use `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder` individually.
- Always set `@Table(name = "...", schema = "healthram")`.
- Lazy load all `@OneToMany` and `@ManyToMany`; never `EAGER` on collections.
- No bidirectional `@OneToMany` / `@ManyToOne` without explicit `mappedBy`. Use `@JsonManagedReference` / `@JsonBackReference` to prevent infinite serialisation.

---

## 8. Service Layer Rules

- Service interfaces live in `domain/{name}/service/`. Implementations in `domain/{name}/service/impl/`.
- Services must NOT inject other domain's service directly — use Kafka events or the infrastructure layer for cross-domain communication.
- Services must NOT depend on `HttpServletRequest`, `HttpServletResponse`, or any Spring MVC type.
- Transactional boundary: `@Transactional` only on the implementation method, not the interface.
- Read-only queries: `@Transactional(readOnly = true)`.
- Never return `null` from a service method — use `Optional<T>` or throw a typed exception.

---

## 9. Controller Rules

- Annotate with `@RestController @RequestMapping("/v1/{domain}")`.
- Inject service via constructor (Lombok `@RequiredArgsConstructor`).
- Never put business logic in a controller — delegate everything to the service.
- Always validate input with `@Valid` or `@Validated`.
- Return type: always `ResponseEntity<ApiResponse<T>>`.
- Document every endpoint with `@Operation`, `@ApiResponse` from Springdoc.

---

## 10. MapStruct Rules

- One `@Mapper(componentModel = "spring")` interface per domain.
- Method naming: `toResponse(Entity) → Response`, `toEntity(Request) → Entity`.
- Never call `mapper.toEntity(...)` from the controller — only from the service.
- For fields that need custom mapping, use `@Mapping(target="...", source="...", qualifiedByName="...")` with a `@Named` default method.

---

## 11. Flyway Migration Rules

- File path: `src/main/resources/db/migration/`
- Naming: `V{version}__{description}.sql` — double underscore, snake_case description.
- Never modify an already-applied migration script.
- Each migration is **idempotent** where possible (use `CREATE TABLE IF NOT EXISTS`).
- Group related tables in one migration script per domain area.
- Add comments explaining every non-trivial column.

---

## 12. Configuration and Secrets

- All sensitive values via environment variables with safe local defaults only for local profile.
- Never commit real credentials or keys.
- Use `${ENV_VAR:default}` syntax in `application.yml`.
- Profile-specific overrides in `application-{profile}.yml`.
- All custom app properties under prefix `healthram.*` in `AppProperties.java`.

---

## 13. Logging Rules

- Use SLF4J `@Slf4j` (Lombok) — never `System.out.println`.
- Log levels:
  - `DEBUG` — method entry/exit for services in local/dev.
  - `INFO` — business events (prescription uploaded, order placed, OTP sent).
  - `WARN` — unexpected but recoverable (OTP retry, cache miss with fallback).
  - `ERROR` — exceptions, payment failures, S3 errors.
- Always include contextual fields: `patientId`, `orderId`, `prescriptionId` in log messages.
- Never log PII (mobile numbers, Aadhaar, PAN, full addresses) in plain text.
- In production, only log at `WARN` and above for framework packages.

---

## 14. Test Standards

- Unit test: `{ClassName}Test` — suffix `Test`.
- Integration test: `{ClassName}IT` — suffix `IT`.
- Use Testcontainers for PostgreSQL and Redis in integration tests.
- Minimum coverage target: **80% line coverage** (JaCoCo enforced).
- Test method naming: `should{Expected}_when{Condition}` — e.g., `shouldThrowInvalidOtpException_whenOtpIsWrong`.
- Use `@MockitoExtension` for unit tests; `@SpringBootTest` only for integration tests.
- Never use `@SpringBootTest` for a simple service unit test.

---

## 15. Security Rules

- All endpoints require JWT authentication by default.
- Exempt only: Swagger UI, actuator, `/v1/auth/**`.
- OTP rate limiting: 3 attempts → 15-minute lockout (enforced in Redis).
- OTP TTL: **5 minutes** (enforced in Redis TTL).
- JWT session TTL: **7 days** (configurable via `healthram.security.session-ttl-days`).
- JWT re-sign before sensitive operations (address change, account deletion).
- Delivery OTP: **4 digits**, generated per order, single-use.
- Never store plain-text OTPs beyond their TTL.
- Validate mobile number format (10-digit Indian number) at all entry points.
- Prescription images stored in S3 with pre-signed URLs (TTL 1 hour).

---

## 16. Git Conventions

- Branch: `feature/{JIRA-ID}-{short-description}` — e.g., `feature/HR-101-patient-registration`
- Commit: `{type}({scope}): {short description}` — Conventional Commits format
  - Types: `feat`, `fix`, `chore`, `refactor`, `test`, `docs`, `ci`
  - Example: `feat(auth): add OTP verification flow`
- Never commit directly to `main` or `develop`.
- PR title must reference JIRA ticket.
- All Spotless and compilation checks must pass before merge.

---

## 17. Tech Stack Quick Reference

| Concern | Library | Version |
|---|---|---|
| Framework | Spring Boot | 3.4.6 |
| Language | Java | 21 LTS |
| Database | PostgreSQL | 16 |
| ORM | Spring Data JPA / Hibernate | (Boot managed) |
| Migrations | Flyway | (Boot managed) |
| Cache | Spring Data Redis (Lettuce) | (Boot managed) |
| Messaging | Spring Kafka (AWS MSK prod) | (Boot managed) |
| Security | Spring Security + JJWT | 0.12.6 |
| Resiliency | Resilience4j Spring Boot 3 | 2.2.0 |
| Storage | AWS SDK v2 S3 | 2.26.12 |
| API Docs | Springdoc OpenAPI 3 | 2.8.8 |
| Mapping | MapStruct | 1.6.3 |
| Boilerplate | Lombok | (Boot managed) |
| Formatting | Spotless + Google Java Format | 2.43.0 / 1.21.0 |
| Coverage | JaCoCo | 0.8.13 |
| Tracing | Micrometer Brave + Zipkin | (Boot managed) |
| Metrics | Micrometer + Prometheus | (Boot managed) |
| Payment | Cashfree Java SDK | (add when integrating) |
| SMS | AWS SNS / Fast2SMS | (add when integrating) |

---

*Last updated: November 2026 — HealthRam MVP1A/MVP1B phase.*
