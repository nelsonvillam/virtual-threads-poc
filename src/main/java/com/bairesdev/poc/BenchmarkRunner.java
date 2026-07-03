package com.bairesdev.poc;

import java.util.concurrent.Executors;

/**
 * Proof of concept: platform threads vs virtual threads (Project Loom,
 * Java 21+) under a blocking-I/O-heavy workload.
 * <p>
 * Each task simulates a blocking call (e.g. a DB query / HTTP request)
 * that spends ~100ms waiting. With a small fixed platform-thread pool,
 * throughput is capped by pool size since threads are expensive and
 * blocked threads can't do other work. Virtual threads are cheap enough
 * to spin up one per task, so throughput scales with task count instead
 * of being capped by thread count.
 * <p>
 * Run with: mvn compile exec:java  (or run the built jar, see README)
 */
public final class BenchmarkRunner {

    private static final int PLATFORM_POOL_SIZE = 200;
    private static final long SIMULATED_IO_MILLIS = 100;

    public static void main(String[] args) {
        int[] taskCounts = {1_000, 10_000, 50_000};
        Thread.startVirtualThread(() -> {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        });

        System.out.println("Virtual Threads Proof of Concept");
        System.out.println("Simulated blocking I/O per task: " + SIMULATED_IO_MILLIS + "ms");
        System.out.println("Platform thread pool size: " + PLATFORM_POOL_SIZE);
        System.out.println("=".repeat(100));

        for (int taskCount : taskCounts) {
            var platformResult = Benchmark.run(
                    "Platform threads (fixed pool)",
                    Executors.newFixedThreadPool(PLATFORM_POOL_SIZE),
                    taskCount,
                    SIMULATED_IO_MILLIS);
            System.out.println(platformResult);

            var virtualResult = Benchmark.run(
                    "Virtual threads (per-task)",
                    Executors.newVirtualThreadPerTaskExecutor(),
                    taskCount,
                    SIMULATED_IO_MILLIS);
            System.out.println(virtualResult);

            System.out.println("-".repeat(100));
        }

        System.out.println();
        System.out.println("Observation: platform-thread throughput plateaus around");
        System.out.println("poolSize / (simulatedIoMillis/1000) tasks/sec because only " + PLATFORM_POOL_SIZE);
        System.out.println("threads can be in-flight at once. Virtual thread throughput keeps scaling");
        System.out.println("because the JVM can schedule far more of them concurrently onto a small");
        System.out.println("number of OS carrier threads while they're parked waiting on I/O.");
    }
}
