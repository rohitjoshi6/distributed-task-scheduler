package com.example.scheduler.api;

import com.example.scheduler.core.JobNotFoundException;
import com.example.scheduler.core.SchedulerService;
import com.example.scheduler.model.JobRecord;
import com.example.scheduler.model.JobStatus;
import com.example.scheduler.model.JobType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JobController.class)
@Import(ApiExceptionHandler.class)
class JobControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private SchedulerService schedulerService;

    @Test
    void submitCreatesJob() throws Exception {
        JobRecord job = sampleJob("job-1", JobStatus.QUEUED);
        when(schedulerService.submit(any())).thenReturn(job);

        mockMvc.perform(post("/api/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "type", "EMAIL",
                                "name", "welcome-email",
                                "priority", 8,
                                "payload", Map.of("to", "user@example.com")
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("job-1"))
                .andExpect(jsonPath("$.status").value("QUEUED"));
    }

    @Test
    void invalidPriorityReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "type", "EMAIL",
                                "name", "welcome-email",
                                "priority", 42
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingJobReturnsNotFound() throws Exception {
        when(schedulerService.findById("missing")).thenThrow(new JobNotFoundException("missing"));

        mockMvc.perform(get("/api/jobs/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Job not found"));
    }

    private JobRecord sampleJob(String id, JobStatus status) {
        Instant now = Instant.parse("2026-04-22T10:00:00Z");
        return new JobRecord(id, JobType.EMAIL, "welcome-email", 8, Map.of("to", "user@example.com"),
                status, 0, 4, null, null, now, now, null, null);
    }
}
