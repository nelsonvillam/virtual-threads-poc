package com.bairesdev.poc;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

/**
 * Runs {@code taskCount} simulated blocking I/O calls through a given
 * ExecutorService and reports wall-clock time, peak concurrent threads
 * observed, and throughput.
 */
public final class Benchmark {

    public record Result(String label, int taskCount, Duration elapsed, int maxConcurrentThreadsObserved) {
        public double tasksPerSecond() {
            return taskCount / (elapsed.toMillis() / 1000.0);
        }

        @Override
        public String toString() {
            return String.format(
                    "%-28s | tasks=%-6d | elapsed=%-8s | peakConcurrentThreads=%-6d | throughput=%.1f tasks/sec",
                    label, taskCount, elapsed, maxConcurrentThreadsObserved, tasksPerSecond());
        }
    }

    public static Result run(String label, ExecutorService executor, int taskCount, long simulatedIoMillis) {
        AtomicInteger activeNow = new AtomicInteger(0);
        AtomicInteger peak = new AtomicInteger(0);

        List<Callable<Void>> tasks = IntStream.range(0, taskCount)
                .<Callable<Void>>mapToObj(i -> () -> {
                    int current = activeNow.incrementAndGet();
                    peak.updateAndGet(prev -> Math.max(prev, current));
                    try {
                        BlockingIoSimulator.simulateCall(simulatedIoMillis);
                    } finally {
                        activeNow.decrementAndGet();
                    }
                    return null;
                })
                .toList();

        Instant start = Instant.now();
        try {
            List<java.util.concurrent.Future<Void>> futures = executor.invokeAll(tasks);
            for (var f : futures) {
                f.get();
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            executor.shutdown();
        }
        Duration elapsed = Duration.between(start, Instant.now());

        return new Result(label, taskCount, elapsed, peak.get());
    }
}
