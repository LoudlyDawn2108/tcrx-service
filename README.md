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

The application is organized into Spring Modulith modules:

1. **auth** - Authentication and JWT handling
2. **users** - User management and profiles
3. **credits** - Credit ledger and balance management
4. **jobs** - Job creation and state management
5. **scheduler** - Job scheduling and timing
6. **dispatcher** - Job execution and retry logic
7. **upstream** - External API integration
8. **billing** - Success billing orchestration
9. **events** - Domain events and SSE streams
10. **observability** - Metrics and logging
11. **recovery** - Startup recovery and cleanup
12. **infra** - Shared infrastructure components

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

# Watch SSE events
curl http://localhost:8080/api/events/stream \
  -H "Authorization: Bearer <jwt-token>" \
  -H "Accept: text/event-stream"
```
