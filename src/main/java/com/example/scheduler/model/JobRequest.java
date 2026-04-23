package com.example.scheduler.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record JobRequest(
        @NotNull JobType type,
        @NotBlank String name,
        @Min(0) @Max(9) int priority,
        Map<String, Object> payload
) {
}
