# Distributed Task Scheduler

A Java/Spring Boot distributed task scheduler that accepts background jobs over REST, stores them in Redis-backed priority queues, and executes them across multiple worker nodes with retries and lease recovery.

## Features

- REST API for submitting, listing, reading, and cancelling jobs.
- Redis sorted-set ready queue where priority `9` runs before priority `0`.
- Redis retry queue with exponential backoff.
- Worker leases so jobs can be recovered if a node crashes mid-execution.
- Multiple scheduler instances can run at the same time against one Redis instance.
- Actuator health, metrics, Docker Compose, and GitHub Actions CI.

## Architecture

```mermaid
flowchart LR
    Client["REST Client"] --> API["Spring Boot API"]
    API --> Store["Redis Job Records"]
    API --> Ready["Redis Ready Priority Queue"]
    Retry["Redis Retry Queue"] --> Ready
    Ready --> W1["Worker Node A"]
    Ready --> W2["Worker Node B"]
    W1 --> Processing["Redis Processing Leases"]
    W2 --> Processing
    W1 --> Store
    W2 --> Store
```

Redis keys used by the service:

- `scheduler:job:{id}` stores each job as JSON.
- `scheduler:jobs` stores all job ids for listing.
- `scheduler:queue:ready` stores runnable jobs by priority and FIFO order.
- `scheduler:queue:retry` stores failed jobs by retry due time.
- `scheduler:queue:processing` stores running jobs by lease expiry time.

## Requirements

- JDK 21
- Maven 3.9+
- Docker, if using the local Redis and multi-worker setup

## Run Locally

Start Redis:

```bash
docker run --rm -p 6379:6379 redis:7-alpine
```

Run the scheduler:

```bash
mvn spring-boot:run
```

Or build and run two worker nodes with Docker Compose:

```bash
mvn package
docker compose up --build
```

The API will be available at:

- `http://localhost:8080`
- `http://localhost:8081`

## API Examples

Submit a high-priority job:

```bash
curl -X POST http://localhost:8080/api/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "type": "EMAIL",
    "name": "welcome-email",
    "priority": 9,
    "payload": {
      "to": "user@example.com",
      "delayMs": 500
    }
  }'
```

Submit a job that retries and eventually fails:

```bash
curl -X POST http://localhost:8080/api/jobs \
  -H "Content-Type: application/json" \
  -d '{
    "type": "WEBHOOK",
    "name": "unstable-webhook",
    "priority": 5,
    "payload": {
      "forceFail": true
    }
  }'
```

List jobs:

```bash
curl http://localhost:8080/api/jobs
```

Get one job:

```bash
curl http://localhost:8080/api/jobs/{jobId}
```

Cancel a queued or retrying job:

```bash
curl -X POST http://localhost:8080/api/jobs/{jobId}/cancel
```

## Job Types

The sample worker supports these task types:

- `EMAIL`
- `REPORT`
- `WEBHOOK`
- `CLEANUP`
- `GENERIC`

The executor currently simulates work and logs execution. Replace `JobExecutor` with real integrations for email, reports, webhook delivery, or cleanup tasks.

## Configuration

Environment variables:

| Variable | Default | Description |
| --- | --- | --- |
| `REDIS_HOST` | `localhost` | Redis host |
| `REDIS_PORT` | `6379` | Redis port |
| `SERVER_PORT` | `8080` | HTTP port |
| `WORKER_ID` | generated | Unique worker name |
| `WORKER_POLL_DELAY_MS` | `750` | Delay between worker polls |
| `JOB_MAX_ATTEMPTS` | `4` | Total attempts before permanent failure |
| `JOB_LEASE_SECONDS` | `45` | Time before a running job can be recovered |
| `JOB_RETRY_BASE_DELAY_MS` | `2000` | First retry delay |
| `JOB_RETRY_MAX_DELAY_MS` | `30000` | Maximum retry delay |

## Tests

```bash
mvn test
```

## Project Structure

```text
src/main/java/com/example/scheduler
├── api       REST controllers and exception handling
├── config    application configuration
├── core      scheduler service and Redis queue logic
├── model     request, response, and job domain models
└── worker    polling worker and job executor
```
