package com.bairesdev.poc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BenchmarkTest {

    private static final long SIMULATED_IO_MILLIS = 30;

    @Test
    @Timeout(10)
    void fixedThreadPoolCapsPeakConcurrencyAtPoolSize() {
        int poolSize = 2;
        int taskCount = 6; // 3x the pool size, so every slot should be saturated at least once
        ExecutorService pool = Executors.newFixedThreadPool(poolSize);

        Benchmark.Result result = Benchmark.run("fixed-pool", pool, taskCount, SIMULATED_IO_MILLIS);

        assertEquals(taskCount, result.taskCount());
        assertEquals(poolSize, result.maxConcurrentThreadsObserved(),
                "peak concurrency should be capped at the pool size, not the task count");
    }

    @Test
    @Timeout(10)
    void virtualThreadsAllowConcurrencyEqualToTaskCount() {
        int taskCount = 50;
        ExecutorService virtualExecutor = Executors.newVirtualThreadPerTaskExecutor();

        Benchmark.Result result = Benchmark.run("virtual", virtualExecutor, taskCount, SIMULATED_IO_MILLIS);

        assertEquals(taskCount, result.taskCount());
        assertEquals(taskCount, result.maxConcurrentThreadsObserved(),
                "virtual threads are cheap enough that all tasks should run concurrently");
    }

    @Test
    @Timeout(10)
    void virtualThreadsCompleteFasterThanSequentialExecutionWould() {
        int taskCount = 20;
        long sequentialWorstCaseMillis = taskCount * SIMULATED_IO_MILLIS;
        ExecutorService virtualExecutor = Executors.newVirtualThreadPerTaskExecutor();

        Benchmark.Result result = Benchmark.run("virtual", virtualExecutor, taskCount, SIMULATED_IO_MILLIS);

        assertTrue(result.elapsed().toMillis() < sequentialWorstCaseMillis,
                "tasks ran concurrently, so total time should be well under the sequential sum");
    }

    @Test
    void tasksPerSecondIsComputedFromElapsedTimeAndTaskCount() {
        Benchmark.Result result = new Benchmark.Result("label", 100, Duration.ofSeconds(2), 100);

        assertEquals(50.0, result.tasksPerSecond(), 0.001);
    }
}
