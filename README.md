# NicheFlow

This program is a niche marketplace and booking platform for short-term rentals, services, and local resource sharing — built for AUCSC 325.

## Overview

NicheFlow is a marketplace for short-term rentals, booking services and booking places within the user's local area. Streamlining the process of renting and booking for both sides by having everything needed in order to book and/or rent happen on the same site.  Customer users can search for what they need in their local area and when they find a listing that matches what they are looking for they can book/rent directly on the site picking their day/s and/or times, complete the payment and listing provided instruction on how to pick up or access their rental/booking. While listing users can create new listings, block certain days or times when their listing is unavailable, upload photos to show off the listing, provide a description and even provide instructions that are only shown to booked customers. After the rental/booking both types of users can rate each other in order to allow for other users to gauge reputation and to give feedback to each other. The site also allows for administrators to review listings and reviews, and remove any that may violate any terms and conditions and/or laws. 

The project is organized into four modules:
- **AUTH** — Authentication & Accounts
- **LST** — Listings & Search
- **BK** — Booking & Payment
- **ADM** — Admin & Reviews

## Specification

Full feature breakdown, prioritized with MoSCoW and mapped to requirement IDs for test traceability. This section is the living specification and will be kept current as the project evolves.

| Status | Meaning |
|---|---|
| **Implemented** | Present in the current application and covered by automated tests |
| **Partial** | The core behavior exists, but part of the requirement or UI is still missing |
| **Planned** | Approved for a future version and not implemented in the current tree |
| **Out of scope** | Explicitly excluded from the project |

### Must Have (October MVP)

| ID | Feature | Status | Capability and testing focus |
|---|---|---|---|
| AUTH-01 | Registration and login | **Implemented** | Customer and supplier self-registration, secure password hashing, JWT login, duplicate-email and credential tests. Admin accounts are not self-registered. |
| AUTH-02 | Role-based access control | **Implemented** | Customer, supplier, and admin roles are enforced on protected endpoints; account and ownership tests cover authorization. |
| AUTH-03 | Password reset | **Implemented** | Users request an email reset link and set a new password with a single-use token that expires after 30 minutes. Tokens are stored as SHA-256 hashes; requests do not reveal whether an account exists. SMTP settings are required to send reset email. |
| LST-01 | Supplier listing management | **Implemented** | Suppliers create, edit, deactivate, and reactivate their listings; upload up to five JPEG/PNG photos during creation and manage them later (5 MB each); and save up to 1,000 characters of private access instructions. Only the customer on a confirmed or completed booking can retrieve instructions; public listing responses omit them. |
| BO-01 | Supplier blackout dates | **Implemented** | Suppliers mark UTC windows on their own listings as unavailable, separate from the booking lifecycle. A blackout is rejected if it overlaps an existing booking or another blackout (enforced with a database exclusion constraint and covered by concurrency tests), and it is folded into the public availability view alongside reserved booking windows. |
| LST-02 | Browse and basic search | **Implemented** | Public browsing uses server-side keyword matching across listing title, category, location, and description; location, category, inclusive minimum/maximum hourly price, and stable sorting filters; and paginated results with total counts. Date availability is checked during booking, not listing search. |
| BK-01 | Hourly booking with availability check | **Implemented** | Customers choose listing-local check-in and check-out times, including same-day bookings of at least one hour. Prices are hourly, partial hours round up, and overlapping requests are blocked by application checks, a database constraint, and concurrency tests. |
| BK-02 | Booking state machine | **Implemented** | Backend transitions cover pending → accepted/declined, accepted → confirmed, confirmed → completed, and cancellation, with supplier/customer authorization and tests for valid and invalid transitions. Declined requests release their reserved time without charging the customer. |
| BK-03 | Payment through a mocked Stripe layer | **Implemented** | Confirmation charges through an idempotent mock payment client. Live Stripe processing and webhook handling remain planned/excluded. |
| BK-04 | Cancellation and refund calculation | **Implemented** | Cancellation stores a timing-based refund amount; unit tests cover refund and boundary behavior. |
| BK-05 | Timezone-safe scheduling | **Implemented** | Listings have an IANA timezone; customers select local times while booking timestamps are stored in UTC. Nonexistent or ambiguous daylight-saving times are rejected, and DST behavior is covered by backend tests. |
| ADM-01 | Admin dashboard | **Implemented** | The admin-only frontend dashboard paginates accounts and bookings, cancels eligible bookings, and deletes customer or supplier accounts while retaining their booking history. Supplier listings are deactivated on deletion; admin accounts cannot be deleted. |
| QA-01 | Test and CI baseline | **Implemented** | Backend and frontend builds and test suites run in GitHub Actions on pushes and pull requests. |

### Should Have (final version)

| ID | Feature | Status | Capability and testing focus |
|---|---|---|---|
| BK-06 | Dispute workflow | **Planned** | Adds the disputed state, with an admin resolution flow and a full audit trail. |
| BK-07 | Webhook handling and retries | **Planned** | Handles a mock or real Stripe charge whose webhook times out; retries remain idempotent. |
| BK-08 | Concurrent cancellation safety | **Partial** | Booking cancellation is persisted safely, but refund and concurrent-admin/supplier behavior needs further testing. |
| ADM-02 | Reviews and ratings | **Implemented** | A customer and the listing's supplier may each leave one review of the other after their shared booking reaches completed, enforced with a database unique constraint and covered by concurrency tests. A listing's aggregate rating and a customer's standing shown to a supplier both exclude that same supplier's own review, so neither party can pad their own reputation. |
| ADM-03 | Moderation tools | **Planned** | Admins can hide listings and reviews. |
| LST-03 | Advanced search | **Partial** | The frontend has sorting and basic filters; backend date-availability filtering and stale-index handling are not implemented. |
| BK-09 | Discount rules and promo codes | **Planned** | Unit-testable pricing logic, including stacking rules. |
| NOT-01 | Email notification queue | **Planned** | Booking confirmations and cancellations sent asynchronously, with retry and queue-failure tests. |
| QA-02 | Performance baseline and reporting | **Partial** | Automated test suites run in CI, but the BDD and Allure reporting baseline is not yet complete. |

### Could Have (desired, implementation uncertain)

| ID | Feature | Status | Why it is uncertain |
|---|---|---|---|
| NOT-02 | Real-time WebSocket notifications | **Planned** | Adds infrastructure complexity and is hard to test deterministically. |
| ADM-04 | Review fraud detection | **Planned** | Needs a defensible detection heuristic (e.g., burst patterns or account-age signals). |
| BK-10 | Multi-currency support with conversion | **Planned** | Requires exchange-rate sourcing and rounding rules that never lose money. |
| LST-04 | Eventually consistent search index | **Planned** | A separate search index means handling sync lag deliberately. |
| BK-11 | Supplier payouts and calendar sync | **Planned** | Real payout flows and iCal or Google Calendar integration go beyond a sandbox. |

**Out of scope:** native mobile apps and live payment processing (Stripe stays in test mode).

## Documentation

This README is the source of truth for project requirements. When behavior changes, update the matching requirement ID, status, and test evidence in the specification tables.

New requirements should receive a stable ID under the appropriate module, follow the existing MoSCoW priority, and include enough acceptance detail for a test to verify it.

### Current API surface

| Area | Implemented routes |
|---|---|
| Health | `GET /health` |
| Authentication | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/password-reset/request`, `POST /api/auth/password-reset/confirm` |
| Account | `GET /api/account` |
| Listings | `GET /api/listings`, `GET /api/listings/{id}`, `POST /api/listings`, `PUT /api/listings/{id}`, `POST /api/listings/{id}/deactivate`, `POST /api/listings/{id}/reactivate` |
| Listing photos | `GET /api/listings/{id}/photos`, `GET /api/listings/{id}/photos/{photoId}`, `POST /api/listings/{id}/photos` (supplier multipart upload), `DELETE /api/listings/{id}/photos/{photoId}` (supplier) |
| Listing blackouts | `GET /api/listings/{id}/blackouts`, `POST /api/listings/{id}/blackouts`, `DELETE /api/listings/{id}/blackouts/{blackoutId}` |
| Bookings | `GET /api/bookings/availability/{listingId}`, `POST /api/bookings`, `GET /api/bookings/{id}/access-instructions` (own confirmed/completed booking customer only), `PUT /api/bookings/{id}/accept`, `PUT /api/bookings/{id}/decline` (listing supplier), `PUT /api/bookings/{id}/confirm`, `PUT /api/bookings/{id}/complete`, `PUT /api/bookings/{id}/cancel` |
| Reviews | `GET /api/bookings/{id}/reviews`, `POST /api/bookings/{id}/reviews`, `GET /api/listings/{id}/reviews` |
| Administration | `GET /api/admin/users`, `GET /api/admin/bookings`, `DELETE /api/admin/users/{userId}` |

Protected routes require `Authorization: Bearer <token>`. Listing search and detail routes are public.

The admin dashboard is available at `/admin` to signed-in admin accounts. It
shows paginated accounts and bookings, and permits cancellation for pending,
accepted, or confirmed bookings. Deleting a customer or supplier anonymizes
their account, invalidates password-reset links and existing sessions, and
preserves booking history; supplier listings are deactivated. Admin accounts
cannot be deleted, and deletion does not automatically cancel bookings or
issue refunds. Listing and review moderation are not part of the current
dashboard.

## Postgres

Before starting the backend and frontend servers, ensure the postgres database server is on.

From PowerShell, create and run the PostgreSQL container the first time:

```
docker run --name nicheflow-postgres -p 5432:5432 `
  -e POSTGRES_DB=nicheflow `
  -e POSTGRES_USER=nicheflow `
  -e POSTGRES_PASSWORD=nicheflow `
  postgres:latest
```

For later starts, use the existing container instead of running `docker run`
again:

```powershell
docker start nicheflow-postgres
```

If Docker reports that the container name is already in use, the container
already exists; start it with the command above. Ensure Docker Desktop is
running first.

On macOS or Linux, the Docker commands are the same; use a backslash for
multi-line commands:

```sh
docker run --name nicheflow-postgres -p 5432:5432 \
  -e POSTGRES_DB=nicheflow \
  -e POSTGRES_USER=nicheflow \
  -e POSTGRES_PASSWORD=nicheflow \
  postgres:latest
```

For later starts, run `docker start nicheflow-postgres`.

## Running the Backend

The Spring Boot backend lives in `backend/`. Start PostgreSQL first, then run
from the repository root in PowerShell:

```powershell
cd .\backend
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, run:

```sh
cd backend
./mvnw spring-boot:run
```

The backend reads database settings from `NICHEFLOW_DB_URL`, `NICHEFLOW_DB_USERNAME`, and `NICHEFLOW_DB_PASSWORD`. It also reads the JWT signing key from `NICHEFLOW_JWT_SECRET`; set it to a random value of at least 32 bytes outside local development.

Password reset requires an SMTP service. Configure `SPRING_MAIL_HOST`,
`SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, and `SPRING_MAIL_PASSWORD` for
your provider, plus `NICHEFLOW_MAIL_FROM` for the sender address. Use an
app-specific SMTP password where supported; keep credentials in environment
variables and never commit them. Set `NICHEFLOW_FRONTEND_URL` to the frontend
origin that should receive reset links (defaults to
`http://localhost:5173`). Without SMTP configuration, reset requests return
`503 Password reset unavailable`. Unknown email addresses receive the same
accepted response as known addresses.

For local testing without sending real email, run Mailpit in Docker:

```powershell
docker run --name nicheflow-mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit
```

In the backend terminal, point the app to Mailpit before starting Spring Boot:

```powershell
$env:SPRING_MAIL_HOST = "localhost"
$env:SPRING_MAIL_PORT = "1025"
$env:NICHEFLOW_MAIL_FROM = "noreply@nicheflow.local"
.\mvnw.cmd spring-boot:run
```

Open `http://localhost:8025/` to view captured reset emails. On macOS or Linux,
start the same Docker container, then export `SPRING_MAIL_HOST=localhost`,
`SPRING_MAIL_PORT=1025`, and `NICHEFLOW_MAIL_FROM=noreply@nicheflow.local`
before running `./mvnw spring-boot:run`. For later starts, use
`docker start nicheflow-mailpit`.

If startup fails because of duplicate or stale Flyway migration files in the
compiled output, clean the backend build and start it again:

```powershell
cd .\backend
.\mvnw.cmd clean spring-boot:run
```

On macOS or Linux, run:

```sh
cd backend
./mvnw clean spring-boot:run
```

Flyway SQL migrations are in `backend/src/main/resources/db/migration/`.
Migration versions must be unique and sequential; the current schema migrations
are V1–V14, so add new migrations with the next unused version. Do not change
migrations that have already been applied to a shared database.

## Running the Frontend

The React frontend lives in `frontend/`. In a separate PowerShell terminal,
from the repository root run:

```powershell
cd .\frontend
npm.cmd ci
npm.cmd run dev
```

Using `npm.cmd` on Windows avoids PowerShell execution-policy errors that can prevent
`npm.ps1` from running. The frontend and Spring Boot backend run separately
during development. The frontend is available at
`http://127.0.0.1:5173/`; the backend health endpoint is
`http://127.0.0.1:8080/health`. Run `npm.cmd run build` from `frontend/` to
create a production build.

On macOS or Linux, run these commands in a separate terminal:

```sh
cd frontend
npm ci
npm run dev
```

Run `npm run build` from `frontend/` to create a production build.

## Running Tests

On Windows PowerShell:

```powershell
cd backend
.\mvnw.cmd test

cd ..\frontend
npm.cmd test
npm.cmd run lint
npm.cmd run build
```

On macOS or Linux:

```sh
cd backend
./mvnw test

cd frontend
npm test
npm run lint
npm run build
```


## Tech Stack

Frontend --> React (JavaScript, HTML, CSS) 
Backend --> Java, Spring Boot 
Database --> PostgreSQL, via Spring Data JPA / Hibernate 
Payments --> Stripe (test/mock mode) 
Real-time --> WebSockets (native to Spring Boot) 

## Testing & Quality Tooling

| Purpose | Backend (Java) | Frontend (JavaScript/React) |
|---|---|---|
| Unit testing | JUnit | Vitest |
| Coverage | JaCoCo | Vitest coverage |
| Static analysis | SpotBugs, Checkstyle | Oxlint |
| Mutation testing | PIT | StrykerJS |
| Component testing | — | React Testing Library |
| E2E testing | Playwright (shared) | Playwright (shared) |
| BDD | Cucumber | Cucumber |
| Test isolation | Testcontainers | — |
| CI/CD | GitHub Actions | GitHub Actions |
| Reporting | Allure Reports | Allure Reports |


## Team — Group 6

| Role | Member | Responsibilities |
|---|---|---|
| Backend Lead | Isaac Alawiye | API architecture, auth, bookings, payments, DB schema, unit/integration tests |
| Frontend Lead | Madison Allen | React UI, listings, booking flow, component tests, Playwright E2E |
| QA/Test Automation Lead | Oluwafunto Odunaike | Test strategy, BDD, unit/integration/E2E coverage, performance/security tests, Allure |
| DevOps Lead | Roddy McFarlane | CI/CD pipeline, PR workflow, regression suite, code quality tools |
