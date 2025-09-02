# TCRX Course Registration System

A Spring Boot application for reliable queued, scheduled, and retried course registration.

## Architecture

This is a modular monolith built with Spring Boot 3 and Java 21, using Spring Modulith for module organization.

## Dependencies

-   Java 21
-   Spring Boot 3.5.5
-   PostgreSQL 15
-   Docker & Docker Compose

## Development Setup

### Using Docker Compose (Recommended)

1. Start the PostgreSQL database:

```bash
docker-compose up postgres -d
```

2. Run the application locally (connecting to containerized PostgreSQL):

```bash
./gradlew bootRun
```

3. Or run everything in containers:

```bash
docker-compose up --build
```

### Manual PostgreSQL Setup

If you prefer to run PostgreSQL manually:

```bash
# Create database
createdb -U postgres tcrx

# Set environment variables
export DATABASE_URL=jdbc:postgresql://localhost:5432/tcrx
export DATABASE_USERNAME=tcrx_user
export DATABASE_PASSWORD=tcrx_password

# Run application
./gradlew bootRun
```

## Testing

The application uses TestContainers for integration tests with PostgreSQL:

```bash
# Run all tests
./gradlew test

# Run only unit tests (fast)
./gradlew test --tests "*Unit*"

# Run only integration tests
./gradlew test --tests "*Integration*"
```

## Database Migrations

Database schema is managed by Flyway. Migrations are located in `src/main/resources/db/migration/`.

-   Migrations run automatically on application startup
-   For production, consider running migrations separately before deployment

## API Endpoints

### Health Check

```bash
curl http://localhost:8080/actuator/health
```

### Metrics (Prometheus format)

```bash
curl http://localhost:8080/actuator/prometheus
```

## Configuration

Key configuration properties in `application.yml`:

-   `pricing.pricePerSuccess`: Cost per successful registration (default: 1)
-   `pricing.initialFreeCredits`: Credits granted to new users (default: 10)
-   `registration.retry.maxAttempts`: Maximum retry attempts (default: 100)
-   `security.jwt.ttlMinutes`: JWT token lifetime (default: 120 minutes)

## Module Structure

The application is organized into Spring Modulith modules for better maintainability and clear boundaries:

### Core Modules

1. **auth** - Authentication and authorization services

    - JWT token management and security configuration
    - User login/signup with password hashing
    - Published events: UserRegisteredEvent

2. **credits** - Credit ledger and balance management

    - Credit operations abstraction over TigerBeetle
    - Credit balance queries and debits
    - Published events: CreditDebitedEvent

3. **jobs** - Registration job aggregate and lifecycle

    - Job creation, state tracking, and queries
    - Job idempotency and status management
    - Published events: JobCreatedEvent

4. **scheduler** - Job scheduling and timing management

    - Promotion of PENDING jobs to READY based on start time
    - Exact-second dispatch timing with tolerances

5. **dispatcher** - Job execution and retry engine

    - READY job execution and retry logic
    - State transitions and upstream coordination
    - Published events: JobAttemptEvent, JobSucceededEvent, JobFailedEvent

6. **upstream** - Session management and university API communication

    - HTTP client for external registration API
    - Authentication session management

7. **events** - Domain events and Server-Sent Events (SSE)

    - SSE endpoint management and user isolation
    - Job event broadcasting and heartbeat functionality
    - Shared domain events for cross-module communication

8. **recovery** - Startup recovery and maintenance operations

    - Stale IN_PROGRESS job recovery
    - Scheduled purge of old attempts
    - System consistency maintenance

9. **infrastructure** - Shared configuration and cross-cutting concerns

    - Time providers, health checks, metrics
    - Web configuration and transaction management

10. **domain** - Core business entities and repositories
    - Domain models and repository interfaces
    - Business entity persistence contracts

### Module Dependencies

The module structure enforces clean boundaries and prevents circular dependencies.
A visual diagram is generated at `build/spring-modulith-docs/components.puml` showing the relationships between modules.

### Module Verification

Module structure and boundaries are verified using Spring Modulith:

```bash
# Verify module structure and generate documentation
./gradlew test --tests "ModuleDocumentationTest"

# Test event publication across modules
./gradlew test --tests "EventPublicationTest"
```

Documentation is generated in `build/spring-modulith-docs/` including:

-   PlantUML component diagrams
-   Individual module documentation
-   Module dependency relationships

## Docker Services

-   **postgres**: PostgreSQL 15 database
-   **app**: Spring Boot application

## Environment Variables

| Variable                        | Description                         | Default                                                          |
| ------------------------------- | ----------------------------------- | ---------------------------------------------------------------- |
| DATABASE_URL                    | PostgreSQL connection URL           | jdbc:postgresql://localhost:5432/tcrx                            |
| DATABASE_USERNAME               | Database username                   | tcrx_user                                                        |
| DATABASE_PASSWORD               | Database password                   | tcrx_password                                                    |
| JWT_SECRET                      | JWT signing secret                  | (change in production)                                           |
| PROMETHEUS_ENABLED              | Enable Prometheus metrics           | true                                                             |
| UPSTREAM_CLIENT_ENABLED         | Enable real upstream HTTP client    | false                                                            |
| UPSTREAM_BASE_URL               | Upstream API base URL               | http://localhost:3000                                            |
| UPSTREAM_LOGIN_PATH             | Upstream login endpoint path        | /api/login                                                       |
| UPSTREAM_REGISTER_PATH_TEMPLATE | Upstream registration path template | /api/cs_reg_mongo/add-register/{personId}/{registrationPeriodId} |
| UPSTREAM_SESSION_TTL_MINUTES    | Session cache TTL in minutes        | 60                                                               |
| UPSTREAM_CONNECT_TIMEOUT_MS     | Connection timeout in milliseconds  | 5000                                                             |
| UPSTREAM_READ_TIMEOUT_MS        | Read timeout in milliseconds        | 10000                                                            |

## Development Workflow

1. Make code changes
2. Run tests: `./gradlew test`
3. Build application: `./gradlew build`
4. Test with Docker: `docker-compose up --build`

## Production Deployment

1. Build Docker image: `docker build -t tcrx:latest .`
2. Set production environment variables
3. Run database migrations if needed
4. Deploy with your container orchestration platform

## Sample API Calls (Coming in Phase 02)

```bash
# User signup
curl -X POST http://localhost:8080/api/auth/signup \
  -H "Content-Type: application/json" \
  -d '{"username": "testuser", "password": "password123"}'

# User login
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username": "testuser", "password": "password123"}'

# Check user balance
curl http://localhost:8080/api/users/me/balance \
  -H "Authorization: Bearer <jwt-token>"

# Submit registration job
curl -X POST http://localhost:8080/api/jobs \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <jwt-token>" \
  -d '{
    "courseSubjectId": "CS101",
    "periodId": "SPRING2024",
    "startAt": "2024-09-01T09:00:00Z",
    "idempotencyKey": "unique-key-123"
  }'

# Watch SSE events (real-time job updates)
curl -N -H "Authorization: Bearer <jwt-token>" \
  http://localhost:8080/api/jobs/events

# Example SSE events you'll receive:
# event: connected
# data: Connected to job events stream
#
# : heartbeat
#
# event: job.attempt
# data: {"type":"job.attempt","jobId":"...","attemptNumber":1,"started":true}
#
# event: job.success
# data: {"type":"job.success","jobId":"...","totalAttempts":3,"courseSubjectId":"CS101"}
```
