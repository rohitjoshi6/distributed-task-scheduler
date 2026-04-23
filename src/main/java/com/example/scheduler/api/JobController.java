package com.example.scheduler.api;

import com.example.scheduler.core.SchedulerService;
import com.example.scheduler.model.JobRequest;
import com.example.scheduler.model.JobResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final SchedulerService schedulerService;

    public JobController(SchedulerService schedulerService) {
        this.schedulerService = schedulerService;
    }

    @PostMapping
    public ResponseEntity<JobResponse> submit(@Valid @RequestBody JobRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(JobResponse.from(schedulerService.submit(request)));
    }

    @GetMapping("/{jobId}")
    public JobResponse findById(@PathVariable String jobId) {
        return JobResponse.from(schedulerService.findById(jobId));
    }

    @GetMapping
    public List<JobResponse> findAll() {
        return schedulerService.findAll().stream().map(JobResponse::from).toList();
    }

    @PostMapping("/{jobId}/cancel")
    public ResponseEntity<Void> cancel(@PathVariable String jobId) {
        schedulerService.findById(jobId);
        if (schedulerService.cancel(jobId)) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
