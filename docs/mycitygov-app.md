# MyCityGov

A web app for a city hall's online services. Citizens submit requests (a pothole repair, a birth certificate, etc.) and book appointments online. Employees process the requests of their department, and an administrator sets up request types, departments and appointment slots.

I built it on my own as a project for the Distributed Systems course at university. The main goal was to practise splitting an application from the external services it depends on, so the app talks to four of them: an identity provider, file storage, an SMS gateway and a public holidays API.

> **Note:** this is a student project. It is not connected to any real government service, and the identity provider is a mock that I wrote myself.

## What it does

**Citizens**
- sign up after verifying their identity with the (mock) government identity provider, so name, tax number and social security number come from there and can't be typed in by hand
- submit requests with a PDF, JPG or PNG attachment
- follow the status of each request (`SUBMITTED → IN_PROGRESS → PENDING_INFO → APPROVED / REJECTED`) and download the result document
- reply with extra information or files when an employee asks for it
- book an appointment with a department in 15-minute slots and get an SMS confirmation and an email with the reference code

**Employees**
- see unassigned requests of their own department and claim them
- ask the citizen for more information, approve with a result document, or reject with a reason
- manage the appointments booked with them

**Administrator**
- adds request types (each with its own SLA in days) and departments, and enables/disables request types
- sets department working hours and generates appointment slots for a date range. Public holidays are skipped automatically.
- sees a report of overdue requests

There are also two background jobs:
- an **SLA monitor** that flags requests that stayed open longer than their request type allows
- a **nightly job** that marks appointments nobody showed up for as `SKIPPED`

## How it's built

![Architecture](<διαγράμματα/architecture_Diagram.jpg>)

The repository has two Spring Boot applications:

| | Port | What it is |
|---|---|---|
| `mycitygov/` | 8080 | The main application (server-rendered with Thymeleaf) |
| `identity-provider/` | 8081 | A small separate service that pretends to be a government identity provider. The main app calls it over REST to verify a citizen. |

Inside the main app I used a ports-and-adapters structure. The business logic in `core/service` only knows about interfaces in `core/port`:

| Port | Adapter | External service |
|---|---|---|
| `GovIdentityPort` | REST client | the mock identity service |
| `FileStoragePort` | MinIO SDK | MinIO (any S3-compatible storage) |
| `NotificationProviderPort` | Twilio REST API | SMS |
| `HolidayProviderPort` | REST client | [Nager.Date](https://date.nager.at) public holidays API |
| `EmailPort` | SMTP via Spring Mail (`MailpitEmailImpl`) | Mailpit locally (any SMTP server in production) |
This made it possible to swap or mock a provider without touching the services. I also tried to keep the app usable when a provider fails: if the SMS can't be sent, the appointment is still booked, and if a file upload fails, the request isn't saved halfway.

More diagrams: [entity relationships](<διαγράμματα/Katanemimena_ergasia Entity Relationship Diagram.jpg>), [deployment](<διαγράμματα/Katanemimena_ergasia_Deployment Diagram.jpg>).

## Security

Some things I paid attention to (several of them I fixed after reviewing the project again):

- passwords are hashed with BCrypt
- access is role-based (`CITIZEN`, `EMPLOYEE`, `ADMIN`) at the URL level
- a citizen can only download files of their own requests, and an employee only those of their department. A wrong ID returns 404, so it doesn't reveal whether a file exists.
- CSRF protection is on, and pages can't be embedded in frames
- error pages don't show exception details or stack traces. Those only go to the server log.
- uploads are limited to PDF, JPG and PNG
- database credentials are read from environment variables, not stored in the code
- email is sended after the transaction (booking an appointment)
## Tech stack

Java 21 · Spring Boot 3.5 (the mock: Spring Boot 4) · Spring Security · Spring Data JPA · Thymeleaf · PostgreSQL · MinIO · Mailpit · Twilio · Maven · Docker Compose

## Running it locally

### What you need
- **Java 21** (a newer JDK also works)
- **MinIO** or another S3-compatible storage. MinIO no longer publishes ready-made binaries or Docker images for the free version, so I built it from source:
  ```bash
  git clone --depth 1 https://github.com/minio/minio.git
  cd minio && go build -o minio .
  MINIO_ROOT_USER=minioadmin MINIO_ROOT_PASSWORD=minioadmin ./minio server ./data --console-address ":9001"
  ```
- a Twilio account is **optional**. Without real credentials everything works except that the SMS isn't delivered.

### 1. Configuration
Create a `.env` file in the repository root (it's in 
`.gitignore`)Start from the template:
```bash
cp .env.example .env
```
```env
# PostgreSQL (compose.yml uses it)
POSTGRES_DB=mycitygov
POSTGRES_USER=mycitygov
POSTGRES_PASSWORD=changeme

# PostgreSQL (Spring Boot uses it)
DB_URL=jdbc:postgresql://localhost:5432/mycitygov
DB_USERNAME=mycitygov
DB_PASSWORD=changeme

# MinIO (save documents)
MINIO_URL=http://localhost:9000
MINIO_ACCESS_KEY=minioadmin
MINIO_SECRET_KEY=minioadmin
MINIO_BUCKET=mycitygov-files

# Twilio (not required)
TWILIO_SID=
TWILIO_TOKEN=
TWILIO_PHONE=

# PostgreSQL for identity-provider (separate db  gov_identity)
GOV_DB_URL=jdbc:postgresql://localhost:5432/gov_identity
GOV_DB_USERNAME=mycitygov
GOV_DB_PASSWORD=changeme
```
The bucket is created automatically on the first upload.
### 2. Start PostgreSQL and Mailpit
```bash
docker compose up -d postgres mailpit
```
Mailpit's web UI is at http://localhost:8025. All emails the app sends appear there.
### 3. Start the mock identity service
```bash
cd identity-provider
./mvnw spring-boot:run
```

### 4. Start the main application
```bash
set -a; source ../.env; set +a
cd mycitygov
./mvnw spring-boot:run
```
Then open http://localhost:8080.

### Demo accounts
The database is PostgreSQL and keeps data between restarts. Demo data is added on the first start if it is missing. All passwords are `1234`.

| Role | Email | Notes |
|---|---|---|
| Admin | `admin@mycity.gov` | |
| Citizen | `citizen@mycity.gov` | already has two requests |
| Employee | `tech@mycity.gov` | Technical Service (e.g. pothole repairs) |
| Employee | `kep@mycity.gov`, `kep1@mycity.gov` | KEP – Citizen Service (e.g. birth certificates) |

To try the sign-up flow, click **Register**. You'll be sent to the mock identity provider. Log in there with `demo` / `demo` (or `demo2` / `demo2` for a second citizen), and you'll come back to a registration form with your details already filled in.

## Project structure
```
mycitygov/src/main/java/gr/hua/dit/mycitygov/
├── config/      security, MinIO and REST client setup, demo data
├── core/
│   ├── model/       JPA entities
│   ├── port/        interfaces for external services + their adapters (impl/)
│   ├── repository/  Spring Data repositories
│   ├── security/    user details, login handling
│   └── service/     business logic, mappers, scheduled jobs
└── web/ui/      controllers for each role
```

## What I would improve next
- **Tests.** Right now there are only basic context tests. The first thing I'd add are tests for access control and for the request status flow.
- **The SLA monitor** runs every 30 seconds so it's easy to demonstrate. In a real system once an hour or once a day would be enough.
- **A proper identity provider.** The mock only accepts fixed users. Something like Keycloak with OpenID Connect would be closer to how this works in reality.
- **Migrations.** The schema is created by Hibernate (`ddl-auto: update`). Flyway migrations would make schema changes explicit and repeatable.
