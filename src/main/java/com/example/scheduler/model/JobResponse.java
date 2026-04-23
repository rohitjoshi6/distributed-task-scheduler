package com.example.scheduler.model;

import java.time.Instant;
import java.util.Map;

public record JobResponse(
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
    public static JobResponse from(JobRecord job) {
        return new JobResponse(job.id(), job.type(), job.name(), job.priority(), job.payload(), job.status(),
                job.attempts(), job.maxAttempts(), job.workerId(), job.lastError(), job.createdAt(), job.updatedAt(),
                job.nextRunAt(), job.completedAt());
    }
}
