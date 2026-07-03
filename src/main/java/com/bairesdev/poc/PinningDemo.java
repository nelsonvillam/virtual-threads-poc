package com.bairesdev.poc;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Demonstrates the #1 virtual-threads gotcha: a virtual thread that
 * blocks inside a `synchronized` block/method is "pinned" to its
 * carrier (OS) thread instead of being unmounted while it waits. Under
 * heavy contention this defeats the scalability benefit of virtual
 * threads, since the carrier thread can't run other virtual threads
 * while pinned.
 *
 * Run with -Djdk.tracePinnedThreads=full to see the JVM log exactly
 * where pinning happens (stack trace to stdout).
 *
 * Fix: replace `synchronized` with `java.util.concurrent.locks.ReentrantLock`
 * (or restructure to avoid holding a monitor across a blocking call) —
 * ReentrantLock does NOT pin the carrier thread.
 */
public final class PinningDemo {

    private static final Object MONITOR = new Object();
    private static final ReentrantLock LOCK = new ReentrantLock();

    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Pinning demo ===");
        System.out.println("Tip: re-run with -Djdk.tracePinnedThreads=full to see pinning stack traces.");

        System.out.println("\n--- synchronized (PINS the carrier thread) ---");
        runDemo(PinningDemo::withSynchronized);

        System.out.println("\n--- ReentrantLock (does NOT pin) ---");
        runDemo(PinningDemo::withReentrantLock);
    }

    private static void runDemo(Runnable task) throws InterruptedException {
        int taskCount = 4;
        CountDownLatch latch = new CountDownLatch(taskCount);
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < taskCount; i++) {
                executor.submit(() -> {
                    task.run();
                    latch.countDown();
                });
            }
            latch.await();
        }
    }

    private static void withSynchronized() {
        synchronized (MONITOR) {
            BlockingIoSimulator.simulateCall(200); // blocking call while holding a monitor -> pins carrier thread
        }
    }

    private static void withReentrantLock() {
        LOCK.lock();
        try {
            BlockingIoSimulator.simulateCall(200); // blocking call while holding a ReentrantLock -> no pinning
        } finally {
            LOCK.unlock();
        }
    }
}
