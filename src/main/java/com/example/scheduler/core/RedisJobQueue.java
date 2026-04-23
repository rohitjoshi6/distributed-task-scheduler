package com.example.scheduler.core;

import com.example.scheduler.model.JobRecord;
import com.example.scheduler.model.JobStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public class RedisJobQueue {

    private static final String JOB_PREFIX = "scheduler:job:";
    private static final String JOB_INDEX = "scheduler:jobs";
    private static final String READY_QUEUE = "scheduler:queue:ready";
    private static final String RETRY_QUEUE = "scheduler:queue:retry";
    private static final String PROCESSING_QUEUE = "scheduler:queue:processing";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final PriorityScoreCalculator scoreCalculator = new PriorityScoreCalculator();

    public RedisJobQueue(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public JobRecord enqueue(JobRecord job) {
        save(job);
        redisTemplate.opsForSet().add(JOB_INDEX, job.id());
        redisTemplate.opsForZSet().add(READY_QUEUE, job.id(), scoreCalculator.readyScore(job.priority(), job.createdAt()));
        return job;
    }

    public Optional<JobRecord> findById(String jobId) {
        String value = redisTemplate.opsForValue().get(jobKey(jobId));
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value, JobRecord.class));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to deserialize job " + jobId, ex);
        }
    }

    public List<JobRecord> findAll() {
        Set<String> ids = redisTemplate.opsForSet().members(JOB_INDEX);
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return ids.stream()
                .map(this::findById)
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing(JobRecord::createdAt).reversed())
                .toList();
    }

    public Optional<JobRecord> claimNext(String workerId, long leaseSeconds) {
        ZSetOperations.TypedTuple<String> tuple = redisTemplate.opsForZSet().popMin(READY_QUEUE);
        if (tuple == null || tuple.getValue() == null) {
            return Optional.empty();
        }

        String jobId = tuple.getValue();
        Optional<JobRecord> existing = findById(jobId);
        if (existing.isEmpty()) {
            return Optional.empty();
        }

        JobRecord job = existing.get();
        if (job.status() != JobStatus.QUEUED && job.status() != JobStatus.RETRYING) {
            return Optional.empty();
        }

        JobRecord running = job.running(workerId);
        save(running);
        long leaseExpiresAt = Instant.now().plusSeconds(leaseSeconds).toEpochMilli();
        redisTemplate.opsForZSet().add(PROCESSING_QUEUE, running.id(), leaseExpiresAt);
        return Optional.of(running);
    }

    public void markSucceeded(JobRecord job) {
        Optional<JobRecord> current = findById(job.id());
        if (current.isEmpty() || !isCurrentExecution(current.get(), job)) {
            return;
        }
        save(current.get().succeeded());
        redisTemplate.opsForZSet().remove(PROCESSING_QUEUE, job.id());
    }

    public void markFailed(JobRecord job, String error) {
        Optional<JobRecord> current = findById(job.id());
        if (current.isEmpty() || !isCurrentExecution(current.get(), job)) {
            return;
        }
        save(current.get().failed(error));
        redisTemplate.opsForZSet().remove(PROCESSING_QUEUE, job.id());
    }

    public void scheduleRetry(JobRecord job, String error, Instant nextRunAt) {
        Optional<JobRecord> current = findById(job.id());
        if (current.isEmpty() || !isCurrentExecution(current.get(), job)) {
            return;
        }
        JobRecord retrying = current.get().retrying(error, nextRunAt);
        save(retrying);
        redisTemplate.opsForZSet().remove(PROCESSING_QUEUE, job.id());
        redisTemplate.opsForZSet().add(RETRY_QUEUE, job.id(), scoreCalculator.retryScore(nextRunAt));
    }

    public boolean cancel(String jobId) {
        Optional<JobRecord> existing = findById(jobId);
        if (existing.isEmpty()) {
            return false;
        }
        JobRecord job = existing.get();
        if (job.status() != JobStatus.QUEUED && job.status() != JobStatus.RETRYING) {
            return false;
        }
        redisTemplate.opsForZSet().remove(READY_QUEUE, jobId);
        redisTemplate.opsForZSet().remove(RETRY_QUEUE, jobId);
        save(job.cancelled());
        return true;
    }

    public int promoteDueRetries(Instant now) {
        Set<String> dueIds = redisTemplate.opsForZSet().rangeByScore(RETRY_QUEUE, 0, now.toEpochMilli());
        if (dueIds == null || dueIds.isEmpty()) {
            return 0;
        }
        int promoted = 0;
        for (String jobId : dueIds) {
            Optional<JobRecord> existing = findById(jobId);
            redisTemplate.opsForZSet().remove(RETRY_QUEUE, jobId);
            if (existing.isEmpty() || existing.get().status() != JobStatus.RETRYING) {
                continue;
            }
            JobRecord job = existing.get().withStatus(JobStatus.QUEUED, null, existing.get().lastError());
            save(job);
            redisTemplate.opsForZSet().add(READY_QUEUE, job.id(), scoreCalculator.readyScore(job.priority(), job.createdAt()));
            promoted++;
        }
        return promoted;
    }

    public int recoverExpiredLeases(Instant now) {
        Set<String> expiredIds = redisTemplate.opsForZSet().rangeByScore(PROCESSING_QUEUE, 0, now.toEpochMilli());
        if (expiredIds == null || expiredIds.isEmpty()) {
            return 0;
        }
        int recovered = 0;
        for (String jobId : expiredIds) {
            redisTemplate.opsForZSet().remove(PROCESSING_QUEUE, jobId);
            Optional<JobRecord> existing = findById(jobId);
            if (existing.isEmpty() || existing.get().status() != JobStatus.RUNNING) {
                continue;
            }
            JobRecord job = existing.get().withStatus(JobStatus.QUEUED, null, "Worker lease expired");
            save(job);
            redisTemplate.opsForZSet().add(READY_QUEUE, job.id(), scoreCalculator.readyScore(job.priority(), Instant.now()));
            recovered++;
        }
        return recovered;
    }

    private void save(JobRecord job) {
        try {
            redisTemplate.opsForValue().set(jobKey(job.id()), objectMapper.writeValueAsString(job));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize job " + job.id(), ex);
        }
    }

    private String jobKey(String jobId) {
        return JOB_PREFIX + jobId;
    }

    private boolean isCurrentExecution(JobRecord current, JobRecord claimed) {
        return current.status() == JobStatus.RUNNING
                && current.attempts() == claimed.attempts()
                && claimed.workerId() != null
                && claimed.workerId().equals(current.workerId());
    }
}
