package com.example.scheduler.core;

import com.example.scheduler.config.SchedulerProperties;
import com.example.scheduler.model.JobRecord;
import com.example.scheduler.model.JobRequest;
import com.example.scheduler.model.JobStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class SchedulerService {

    private final RedisJobQueue jobQueue;
    private final SchedulerProperties properties;

    public SchedulerService(RedisJobQueue jobQueue, SchedulerProperties properties) {
        this.jobQueue = jobQueue;
        this.properties = properties;
    }

    public JobRecord submit(JobRequest request) {
        Instant now = Instant.now();
        JobRecord job = new JobRecord(
                UUID.randomUUID().toString(),
                request.type(),
                request.name(),
                request.priority(),
                request.payload() == null ? Map.of() : request.payload(),
                JobStatus.QUEUED,
                0,
                properties.getMaxAttempts(),
                null,
                null,
                now,
                now,
                null,
                null
        );
        return jobQueue.enqueue(job);
    }

    public JobRecord findById(String jobId) {
        return jobQueue.findById(jobId).orElseThrow(() -> new JobNotFoundException(jobId));
    }

    public List<JobRecord> findAll() {
        return jobQueue.findAll();
    }

    public Optional<JobRecord> claimNext(String workerId) {
        jobQueue.promoteDueRetries(Instant.now());
        jobQueue.recoverExpiredLeases(Instant.now());
        return jobQueue.claimNext(workerId, properties.getLeaseSeconds());
    }

    public void complete(JobRecord job) {
        jobQueue.markSucceeded(job);
    }

    public void failOrRetry(JobRecord job, String error) {
        if (job.attempts() >= job.maxAttempts()) {
            jobQueue.markFailed(job, error);
            return;
        }
        jobQueue.scheduleRetry(job, error, nextRetryAt(job.attempts()));
    }

    public boolean cancel(String jobId) {
        return jobQueue.cancel(jobId);
    }

    private Instant nextRetryAt(int attempts) {
        long multiplier = 1L << Math.max(0, attempts - 1);
        long delay = Math.min(properties.getRetryBaseDelayMs() * multiplier, properties.getRetryMaxDelayMs());
        return Instant.now().plusMillis(delay);
    }
}
