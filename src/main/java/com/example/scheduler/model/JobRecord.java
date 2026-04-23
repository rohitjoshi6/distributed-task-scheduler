package com.example.scheduler.model;

import java.time.Instant;
import java.util.Map;

public record JobRecord(
        String id,
        JobType type,
        String name,
        int priority,
        Map<String, Object> payload,
        JobStatus status,
        int attempts,
        int maxAttempts,
        String workerId,
        String lastError,
        Instant createdAt,
        Instant updatedAt,
        Instant nextRunAt,
        Instant completedAt
) {

    public JobRecord withStatus(JobStatus nextStatus, String workerId, String error) {
        Instant now = Instant.now();
        return new JobRecord(id, type, name, priority, payload, nextStatus, attempts, maxAttempts, workerId,
                error, createdAt, now, nextRunAt, completedAt);
    }

    public JobRecord running(String workerId) {
        Instant now = Instant.now();
        return new JobRecord(id, type, name, priority, payload, JobStatus.RUNNING, attempts + 1, maxAttempts,
                workerId, null, createdAt, now, null, null);
    }

    public JobRecord retrying(String error, Instant nextRunAt) {
        Instant now = Instant.now();
        return new JobRecord(id, type, name, priority, payload, JobStatus.RETRYING, attempts, maxAttempts, null,
                error, createdAt, now, nextRunAt, null);
    }

    public JobRecord succeeded() {
        Instant now = Instant.now();
        return new JobRecord(id, type, name, priority, payload, JobStatus.SUCCEEDED, attempts, maxAttempts, workerId,
                null, createdAt, now, null, now);
    }

    public JobRecord failed(String error) {
        Instant now = Instant.now();
        return new JobRecord(id, type, name, priority, payload, JobStatus.FAILED, attempts, maxAttempts, workerId,
                error, createdAt, now, null, now);
    }

    public JobRecord cancelled() {
        Instant now = Instant.now();
        return new JobRecord(id, type, name, priority, payload, JobStatus.CANCELLED, attempts, maxAttempts, null,
                lastError, createdAt, now, null, now);
    }
}
