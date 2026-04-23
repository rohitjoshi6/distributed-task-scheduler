package com.example.scheduler.core;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class PriorityScoreCalculatorTest {

    private final PriorityScoreCalculator calculator = new PriorityScoreCalculator();

    @Test
    void higherPrioritySortsBeforeLowerPriority() {
        Instant now = Instant.parse("2026-04-22T10:00:00Z");

        double highPriority = calculator.readyScore(9, now.plusSeconds(60));
        double lowPriority = calculator.readyScore(1, now);

        assertThat(highPriority).isLessThan(lowPriority);
    }

    @Test
    void olderJobsWinWithinSamePriority() {
        Instant older = Instant.parse("2026-04-22T10:00:00Z");
        Instant newer = older.plusSeconds(5);

        assertThat(calculator.readyScore(5, older)).isLessThan(calculator.readyScore(5, newer));
    }
}
