package com.bairesdev.poc;

/**
 * Simulates a blocking I/O call (e.g. a DB query or HTTP request) that
 * spends most of its time waiting, not computing.
 */
public final class BlockingIoSimulator {

    private BlockingIoSimulator() {
    }

    public static void simulateCall(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }
}
