package com.example.scheduler.core;

import java.time.Instant;

public class PriorityScoreCalculator {

    private static final long PRIORITY_SPACING = 10_000_000_000_000L;
    private static final int MAX_PRIORITY = 9;

    public double readyScore(int priority, Instant createdAt) {
        long priorityRank = MAX_PRIORITY - priority;
        return priorityRank * PRIORITY_SPACING + createdAt.toEpochMilli();
    }

    public long retryScore(Instant nextRunAt) {
        return nextRunAt.toEpochMilli();
    }
}
