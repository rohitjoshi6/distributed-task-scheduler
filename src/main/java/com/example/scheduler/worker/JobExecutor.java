package com.example.scheduler.worker;

import com.example.scheduler.model.JobRecord;
import com.example.scheduler.model.WorkerResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class JobExecutor {

    private static final Logger log = LoggerFactory.getLogger(JobExecutor.class);

    public WorkerResult execute(JobRecord job) {
        if (Boolean.TRUE.equals(job.payload().get("forceFail"))) {
            return WorkerResult.failure("Payload requested failure");
        }

        long delayMs = parseDelay(job.payload().get("delayMs"));
        sleep(delayMs);

        return switch (job.type()) {
            case EMAIL -> sendEmail(job);
            case REPORT -> generateReport(job);
            case WEBHOOK -> callWebhook(job);
            case CLEANUP -> cleanUp(job);
            case GENERIC -> runGeneric(job);
        };
    }

    private WorkerResult sendEmail(JobRecord job) {
        log.info("Sent email job {} with payload {}", job.id(), job.payload());
        return WorkerResult.success("Email sent");
    }

    private WorkerResult generateReport(JobRecord job) {
        log.info("Generated report job {} with payload {}", job.id(), job.payload());
        return WorkerResult.success("Report generated");
    }

    private WorkerResult callWebhook(JobRecord job) {
        log.info("Called webhook job {} with payload {}", job.id(), job.payload());
        return WorkerResult.success("Webhook delivered");
    }

    private WorkerResult cleanUp(JobRecord job) {
        log.info("Completed cleanup job {} with payload {}", job.id(), job.payload());
        return WorkerResult.success("Cleanup complete");
    }

    private WorkerResult runGeneric(JobRecord job) {
        log.info("Completed generic job {} with payload {}", job.id(), job.payload());
        return WorkerResult.success("Generic job complete");
    }

    private long parseDelay(Object value) {
        if (value instanceof Number number) {
            return Math.max(0, number.longValue());
        }
        return 0;
    }

    private void sleep(long delayMs) {
        if (delayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Job execution interrupted", ex);
        }
    }
}
