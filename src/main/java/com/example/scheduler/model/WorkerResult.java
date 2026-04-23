package com.example.scheduler.model;

public record WorkerResult(boolean success, String message) {

    public static WorkerResult success(String message) {
        return new WorkerResult(true, message);
    }

    public static WorkerResult failure(String message) {
        return new WorkerResult(false, message);
    }
}
