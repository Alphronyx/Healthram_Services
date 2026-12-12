# HealthRam Service

Chronic medicine delivery platform – prescription verification, ordering, pharmacy fulfilment and delivery.

---

## Tech Stack

| Concern | Library | Version |
|---|---|---|
| Framework | Spring Boot | 3.5.16 |
| Language | Java | 21 LTS (virtual threads enabled) |
| Database | PostgreSQL | 16 |
| Schema | SQL scripts (owned outside the app) | PostgreSQL 16+ |
| Cache | Redis 7 / Lettuce | (Boot managed) |
| Messaging | Apache Kafka (AWS MSK in prod) | (Boot managed) |
| Security | Spring Security OAuth2 Resource Server (Nimbus JOSE), Argon2id (Bouncy Castle) | Boot managed / 1.87 |
| Resiliency | Resilience4j | 2.4.0 |
| Storage | AWS S3 SDK v2 | 2.60.2 |
| API Docs | Springdoc OpenAPI 3 | 2.8.17 |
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

The application never creates or changes tables (`ddl-auto: none`, no migration tool). Create the schema yourself by running the SQL scripts `00_…` to `21_…` (copies in `src/test/resources/db/schema`) on the database. There is no default profile: always pass one.

The sample data has only placeholder staff passwords and TOTP seeds. To sign in as a sample staff member locally, run `dev/dev_staff_credentials.sql` once on your **local** database: every workforce account then has password `HealthRam-Dev-2026!` and every active one the authenticator secret `JBSWY3DPEHPK3PXP`. Pradeep Swain (pending) sets up his authenticator at first sign-in.

In the `local` profile the JWT signing key is generated at startup, and OTPs are written to the console (look for `[LOCAL ONLY – SMS NOT SENT]`) instead of being sent by SMS.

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

No Docker or external services needed. Integration tests start an embedded PostgreSQL 16, load the schema scripts and sample data from `src/test/resources/db/schema` once, and give every test a fresh copy; Redis runs in-process. `EntityMappingTest` reads every JPA entity against that schema, so a changed table shows up as a failing test. Keep those script copies in step with the scripts run on real databases. `DomainBoundaryTest` (ArchUnit) fails the build if one domain uses another domain's entities, repositories or service implementations.

---

## Security

| Concern | Design |
|---|---|
| Consumers (patients, caregivers) | Mobile number + 6-digit SMS OTP. Account created on first sign-in. |
| Workforce (pharmacists, pharmacy staff, support, ops, finance, compliance, admin) | E-mail + password, then an authenticator-app code (TOTP, RFC 6238). Pending accounts set up the authenticator at first sign-in and become active. |
| Access token | JWT, ES384 (P-384), `typ=at+jwt`, short-lived (10–15 min by realm). Claims: `iss`, `aud`, `sub`, `iat`, `nbf`, `exp`, `jti`, `sid`, `realm`, `roles`, `auth_time`, `amr`. No personal data. |
| Verification | Algorithm fixed server-side (`alg=none` / HS256 confusion rejected), key chosen only from the server's own key set, `iss`/`aud`/`exp`/`typ` checked, and the session must still be active (instant revocation). |
| Refresh token | Opaque 256-bit random value, stored only as SHA-256 in `identity.session`, single-use: every refresh rotates it, and replaying an old one revokes the whole session (RFC 9700). |
| Session lifetime | Per realm idle and absolute timeouts (`healthram.auth.sessions`): consumers 30 days idle / 90 days absolute, staff 30 minutes / 12 hours, within NIST SP 800-63B AAL2 limits. |
| OTP | Stored as HMAC, constant-time check, single-use, 5-min expiry, 30 s resend cool-down, lockout after 3 wrong codes. |
| Brute force / SMS pumping | Redis rate limits per IP and per mobile; staff lockout after 5 wrong passwords; identical errors for unknown, disabled and locked accounts. |
| Passwords | Argon2id (19 MiB, t=2, p=1, OWASP), NIST length-based policy (12–128). |
| Errors | RFC 9457 problem details with stable `errorCode`; no stack traces or internal detail. |
| Headers | HSTS, CSP `default-src 'none'`, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy: no-referrer`, `Cache-Control: no-store`. |
| Audit | `SECURITY_AUDIT` logger records every sign-in, failure, lockout, refresh, reuse, sign-out and account change (masked mobile, no secrets). |
| Public keys | `GET /.well-known/jwks.json`, so future microservices can verify tokens without a shared secret. |

API: `POST /v1/auth/otp`, `/v1/auth/otp/verify`, `/v1/auth/staff/login`, `/v1/auth/staff/login/verify`, `/v1/auth/token/refresh`, `/v1/auth/logout`, `/v1/auth/logout-all`, `/v1/auth/staff/password`, `/v1/auth/staff/invitation/accept`; `GET /v1/me`, `GET /v1/me/sessions`, `DELETE /v1/me/sessions/{id}`.

Generate the production signing key pair:

```bash
openssl ecparam -name secp384r1 -genkey -noout | openssl pkcs8 -topk8 -nocrypt -out jwt-private.pem
openssl ec -in jwt-private.pem -pubout -out jwt-public.pem
```

### Staff accounts and roles

Nobody creates or sees a staff password. A new staff account is `pending` with no password; the person gets a one-time invitation link by e-mail (72 h, stored in Redis only as SHA-256, one live link per account). The link page calls `POST /v1/auth/staff/invitation/accept {token, password}`, which returns an authenticator set-up challenge; `POST /v1/auth/staff/login/verify` completes it and the account becomes `active`.

| Who | Endpoint | Permission | Manages |
|---|---|---|---|
| Admin | `/v1/admin/staff` (create, list, get, `/{id}/roles`, `/disable`, `/enable`, `/reset-access`, `/invitation`) | `admin.users.manage` | HealthRam roles: pharmacist (needs council registration), support, ops, finance, compliance |
| Ops, admin | `POST /v1/admin/pharmacies` | `ops.pharmacy.approve` | A pharmacy application with its owner account |
| Pharmacy owner, admin | `/v1/pharmacies/{pharmacyId}/team` (list, add, remove, `/{userId}/reset-access`) | `pharmacy.staff.manage` at that pharmacy | Pharmacists and counter staff of that pharmacy |

Rules: nobody manages their own account; the `admin` role is never granted or revoked through the API; revoking a role, disabling or resetting access ends the person's sessions at once; permissions are read from `identity.role_permission` and checked against the live roles on every request.

**Break-glass: the first (or a replacement) administrator.** Run by two people, recorded in the change log:

```sql
INSERT INTO identity.user_role (user_id, role_code, granted_by)
VALUES ('<existing active staff account id>', 'admin', NULL);
```

Before go-live: plug in a DLT-registered SMS gateway (`SmsService`), an e-mail provider for staff invitations (`StaffInvitationSender`; the local/test one only logs the link), route the `SECURITY_AUDIT` logger to retained storage, and add a breached-password check (NIST SP 800-63B).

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
| `JWT_ISSUER` | `https://api.healthram.in` | Access-token `iss` |
| `JWT_SIGNING_PRIVATE_KEY` | *(required in prod)* | PKCS#8 PEM, EC P-384 |
| `JWT_SIGNING_PUBLIC_KEY` | *(required in prod)* | X.509 PEM of the same key |
| `JWT_PREVIOUS_PUBLIC_KEYS` | *(empty)* | Retired public keys accepted during rotation |
| `OTP_HASH_SECRET` | *(required in prod)* | 32+ random characters; HMAC key for OTPs |
| `CORS_ALLOWED_ORIGINS` | *(empty)* | Comma-separated exact web origins |
| `TOTP_ENCRYPTION_KEY` | *(required in prod)* | Base64 of 32 random bytes; encrypts staff TOTP seeds (AES-256-GCM) |
| `SPRINGDOC_ENABLED` | `false` | Swagger UI (on in `local`) |
| `AWS_REGION` | `ap-south-1` | AWS region |
| `AWS_S3_BUCKET` | `healthram-prescriptions-local` | S3 bucket name |
| `AWS_S3_ENABLED` | `false` | Enable real S3 calls |
| `SPRING_PROFILES_ACTIVE` | *(none – required)* | `local`, `test` or `prod` |
