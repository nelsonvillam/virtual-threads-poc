# Virtual Threads Proof of Concept

Small Maven project demonstrating Java 21+ virtual threads (Project Loom)
versus traditional platform threads under a blocking-I/O-heavy workload —
useful as a talking point for the "how do virtual threads work / why do
they matter" interview question.

Requires Java 21+ (tested on Java 23).

## What's here

- `BlockingIoSimulator` — simulates a blocking call (DB/HTTP) via `Thread.sleep`.
- `Benchmark` — runs N simulated I/O tasks through a given `ExecutorService`
  and reports elapsed time, peak concurrent threads, and throughput.
- `BenchmarkRunner` (main class) — compares a fixed platform-thread pool
  (200 threads) against `Executors.newVirtualThreadPerTaskExecutor()` at
  1,000 / 10,000 / 50,000 tasks.
- `PinningDemo` — demonstrates the main virtual-threads gotcha: a
  `synchronized` block pins a virtual thread to its OS carrier thread while
  blocked, defeating the scalability benefit; `ReentrantLock` does not.

## Run it

```bash
mvn package
java -jar target/virtual-threads-poc.jar
```

## Run the tests

```bash
mvn test
```

`BenchmarkTest` (JUnit 5) verifies, with small/fast timings (30ms simulated
I/O), that:
- a fixed platform-thread pool caps peak concurrency at the pool size even
  when more tasks are submitted,
- a virtual-thread executor lets all submitted tasks run concurrently
  (peak concurrency == task count),
- virtual-thread execution finishes well under the sequential worst case,
- `Result.tasksPerSecond()` computes correctly from elapsed time and task count.

### Sample output (100ms simulated I/O per task, 200-thread platform pool)

```
Platform threads (fixed pool) | tasks=1000   | elapsed=PT0.52S  | peakConcurrentThreads=200   | throughput=1897 tasks/sec
Virtual threads (per-task)    | tasks=1000   | elapsed=PT0.11S  | peakConcurrentThreads=1000  | throughput=8771 tasks/sec
----------------------------------------------------------------------------------------------------
Platform threads (fixed pool) | tasks=10000  | elapsed=PT5.19S  | peakConcurrentThreads=200   | throughput=1924 tasks/sec
Virtual threads (per-task)    | tasks=10000  | elapsed=PT0.13S  | peakConcurrentThreads=10000 | throughput=77519 tasks/sec
----------------------------------------------------------------------------------------------------
Platform threads (fixed pool) | tasks=50000  | elapsed=PT25.8S  | peakConcurrentThreads=200   | throughput=1937 tasks/sec
Virtual threads (per-task)    | tasks=50000  | elapsed=PT0.16S  | peakConcurrentThreads=50000 | throughput=312500 tasks/sec
```

**Why**: platform-thread throughput plateaus at roughly
`poolSize / (ioMillis/1000)` tasks/sec — only 200 OS threads can be
in-flight at once, each one blocked (and unusable for other work) for the
full 100ms. Virtual threads are cheap enough that the JVM creates one per
task; while a virtual thread is parked waiting on I/O, its OS carrier
thread is freed to run other virtual threads, so throughput scales with
task count instead of being capped by thread count.

### Pinning demo

```bash
java -Djdk.tracePinnedThreads=full -cp target/classes com.bairesdev.poc.PinningDemo
```

With `-Djdk.tracePinnedThreads=full`, the `synchronized` case prints a
stack trace tagged `reason:MONITOR` showing the virtual thread was pinned
to its carrier thread for the duration of the blocking call. The
`ReentrantLock` case prints nothing — no pinning occurs. This is the
detail worth mentioning in an interview: virtual threads solve the
thread-per-request scaling problem, but legacy code using `synchronized`
around blocking calls (common in older libraries/JDBC drivers) can still
silently pin carrier threads and needs auditing when migrating to virtual threads.

## Key interview talking points this POC backs up

1. Virtual threads are JVM-managed and cheap (no dedicated OS thread per
   instance) — you can create hundreds of thousands of them.
2. They let you write simple **blocking-style** code (`Thread.sleep`,
   blocking I/O) that scales like async/reactive code, without rewriting
   to `CompletableFuture`/reactive streams.
3. The scalability win applies specifically to **I/O-bound** blocking
   work — CPU-bound work still contends for the fixed number of physical
   cores/carrier threads regardless of thread type.
4. `synchronized` pins; `ReentrantLock` doesn't — a real migration
   gotcha, not just theory.
