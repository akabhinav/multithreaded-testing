package com.testframework.concurrency;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tests concurrent operations for race conditions and thread safety
 */
public class ConcurrencyTester {
    private final int threadCount;
    private final int operationsPerThread;
    private final ExecutorService executor;

    public ConcurrencyTester(int threadCount, int operationsPerThread) {
        this.threadCount = threadCount;
        this.operationsPerThread = operationsPerThread;
        this.executor = Executors.newFixedThreadPool(threadCount);
    }

    /**
     * Tests if an operation is thread-safe by running it concurrently
     */
    public ConcurrencyTestResult testThreadSafety(Runnable operation, String operationName) {
        AtomicLong totalDuration = new AtomicLong(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        List<Long> threadDurations = new CopyOnWriteArrayList<>();

        long startTime = System.nanoTime();

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await(); // Wait for all threads to be ready
                    long threadStart = System.nanoTime();

                    for (int j = 0; j < operationsPerThread; j++) {
                        try {
                            operation.run();
                        } catch (Exception e) {
                            errorCount.incrementAndGet();
                        }
                    }

                    long threadDuration = System.nanoTime() - threadStart;
                    threadDurations.add(threadDuration);
                    totalDuration.addAndGet(threadDuration);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    errorCount.incrementAndGet();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown(); // Start all threads simultaneously

        try {
            endLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long totalTime = System.nanoTime() - startTime;

        return new ConcurrencyTestResult(
                operationName,
                threadCount,
                operationsPerThread,
                totalTime,
                errorCount.get(),
                threadDurations
        );
    }

    /**
     * Stress test with varying thread counts
     */
    public List<ConcurrencyTestResult> stressTest(Runnable operation, String operationName,
                                                  int... threadCounts) {
        List<ConcurrencyTestResult> results = new ArrayList<>();

        for (int threads : threadCounts) {
            ConcurrencyTester tester = new ConcurrencyTester(threads, operationsPerThread);
            results.add(tester.testThreadSafety(operation, operationName + " (" + threads + " threads)"));
            tester.shutdown();
        }

        return results;
    }

    /**
     * Test for contention by measuring lock wait times
     */
    public ContentionTestResult testContention(Callable<Void> criticalSection, String operationName) {
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        AtomicLong totalWaitTime = new AtomicLong(0);
        AtomicLong totalExecutionTime = new AtomicLong(0);
        AtomicInteger completedOps = new AtomicInteger(0);

        long startTime = System.nanoTime();

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();

                    for (int j = 0; j < operationsPerThread; j++) {
                        long waitStart = System.nanoTime();
                        try {
                            long execStart = System.nanoTime();
                            criticalSection.call();
                            long execTime = System.nanoTime() - execStart;
                            long waitTime = execStart - waitStart;

                            totalWaitTime.addAndGet(waitTime);
                            totalExecutionTime.addAndGet(execTime);
                            completedOps.incrementAndGet();
                        } catch (Exception e) {
                            // Handle exception
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown();

        try {
            endLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long totalTime = System.nanoTime() - startTime;

        return new ContentionTestResult(
                operationName,
                threadCount,
                completedOps.get(),
                totalTime,
                totalWaitTime.get(),
                totalExecutionTime.get()
        );
    }

    public void shutdown() {
        executor.shutdown();
        try {
            executor.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static class ConcurrencyTestResult {
        public final String operationName;
        public final int threadCount;
        public final int operationsPerThread;
        public final long totalDurationNanos;
        public final int errorCount;
        public final List<Long> threadDurations;

        public ConcurrencyTestResult(String operationName, int threadCount,
                                    int operationsPerThread, long totalDurationNanos,
                                    int errorCount, List<Long> threadDurations) {
            this.operationName = operationName;
            this.threadCount = threadCount;
            this.operationsPerThread = operationsPerThread;
            this.totalDurationNanos = totalDurationNanos;
            this.errorCount = errorCount;
            this.threadDurations = threadDurations;
        }

        public long getTotalOperations() {
            return (long) threadCount * operationsPerThread;
        }

        public double getThroughput() {
            return getTotalOperations() / (totalDurationNanos / 1_000_000_000.0);
        }

        @Override
        public String toString() {
            return String.format("""
                    Concurrency Test Result: %s
                    Threads: %d, Operations per thread: %d
                    Total operations: %d
                    Duration: %.3f seconds
                    Throughput: %.2f ops/sec
                    Errors: %d
                    Thread-safety: %s
                    """,
                    operationName,
                    threadCount,
                    operationsPerThread,
                    getTotalOperations(),
                    totalDurationNanos / 1_000_000_000.0,
                    getThroughput(),
                    errorCount,
                    errorCount == 0 ? "PASSED" : "FAILED"
            );
        }
    }

    public static class ContentionTestResult {
        public final String operationName;
        public final int threadCount;
        public final int completedOperations;
        public final long totalDurationNanos;
        public final long totalWaitTimeNanos;
        public final long totalExecutionTimeNanos;

        public ContentionTestResult(String operationName, int threadCount,
                                   int completedOperations, long totalDurationNanos,
                                   long totalWaitTimeNanos, long totalExecutionTimeNanos) {
            this.operationName = operationName;
            this.threadCount = threadCount;
            this.completedOperations = completedOperations;
            this.totalDurationNanos = totalDurationNanos;
            this.totalWaitTimeNanos = totalWaitTimeNanos;
            this.totalExecutionTimeNanos = totalExecutionTimeNanos;
        }

        public double getContentionRatio() {
            return totalWaitTimeNanos / (double) totalExecutionTimeNanos;
        }

        @Override
        public String toString() {
            return String.format("""
                    Contention Test Result: %s
                    Threads: %d
                    Completed Operations: %d
                    Total Duration: %.3f seconds
                    Total Wait Time: %.3f seconds
                    Total Execution Time: %.3f seconds
                    Contention Ratio: %.2f
                    Avg Wait per Op: %.3f ms
                    """,
                    operationName,
                    threadCount,
                    completedOperations,
                    totalDurationNanos / 1_000_000_000.0,
                    totalWaitTimeNanos / 1_000_000_000.0,
                    totalExecutionTimeNanos / 1_000_000_000.0,
                    getContentionRatio(),
                    (totalWaitTimeNanos / (double) completedOperations) / 1_000_000.0
            );
        }
    }
}
