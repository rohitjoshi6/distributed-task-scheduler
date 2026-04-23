package com.example.scheduler.worker;

import com.example.scheduler.config.SchedulerProperties;
import com.example.scheduler.core.SchedulerService;
import com.example.scheduler.model.JobRecord;
import com.example.scheduler.model.WorkerResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WorkerPoller {

    private static final Logger log = LoggerFactory.getLogger(WorkerPoller.class);

    private final SchedulerService schedulerService;
    private final SchedulerProperties properties;
    private final JobExecutor jobExecutor;

    public WorkerPoller(SchedulerService schedulerService, SchedulerProperties properties, JobExecutor jobExecutor) {
        this.schedulerService = schedulerService;
        this.properties = properties;
        this.jobExecutor = jobExecutor;
    }

    @Scheduled(fixedDelayString = "${scheduler.poll-delay-ms}")
    public void poll() {
        schedulerService.claimNext(properties.getWorkerId()).ifPresent(this::execute);
    }

    private void execute(JobRecord job) {
        try {
            WorkerResult result = jobExecutor.execute(job);
            if (result.success()) {
                schedulerService.complete(job);
                log.info("Job {} succeeded on worker {}", job.id(), properties.getWorkerId());
            } else {
                schedulerService.failOrRetry(job, result.message());
                log.warn("Job {} failed on worker {}: {}", job.id(), properties.getWorkerId(), result.message());
            }
        } catch (RuntimeException ex) {
            schedulerService.failOrRetry(job, ex.getMessage());
            log.warn("Job {} failed with exception on worker {}", job.id(), properties.getWorkerId(), ex);
        }
    }
}
