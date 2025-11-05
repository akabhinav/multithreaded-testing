package com.testframework.core;

import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * Main test runner that coordinates performance tests with metrics and CPU monitoring
 */
public class PerformanceTestRunner {
    private final PerformanceMetrics metrics;
    private final CpuMonitor cpuMonitor;
    private final int warmupIterations;
    private final int testIterations;

    public PerformanceTestRunner() {
        this(5, 100);
    }

    public PerformanceTestRunner(int warmupIterations, int testIterations) {
        this.metrics = new PerformanceMetrics();
        this.cpuMonitor = new CpuMonitor();
        this.warmupIterations = warmupIterations;
        this.testIterations = testIterations;
    }

    /**
     * Run a single-threaded test
     */
    public TestResult runTest(String testName, Runnable testCode) {
        return runTest(testName, 1, testCode);
    }

    /**
     * Run a multi-threaded test
     */
    public TestResult runTest(String testName, int threadCount, Runnable testCode) {
        System.out.println("Running test: " + testName);
        System.out.println("Threads: " + threadCount);

        // Warmup
        System.out.println("Warming up...");
        for (int i = 0; i < warmupIterations; i++) {
            testCode.run();
        }

        // Actual test
        System.out.println("Running test iterations...");
        metrics.start();
        cpuMonitor.startMonitoring();

        if (threadCount == 1) {
            for (int i = 0; i < testIterations; i++) {
                long start = System.nanoTime();
                try {
                    testCode.run();
                    long duration = System.nanoTime() - start;
                    metrics.recordOperation(duration);
                    metrics.recordLatency(duration);
                } catch (Exception e) {
                    metrics.recordError();
                }
            }
        } else {
            runMultiThreadedTest(threadCount, testCode);
        }

        metrics.stop();
        CpuMonitor.CpuReport cpuReport = cpuMonitor.stopMonitoring();
        PerformanceMetrics.MetricsReport metricsReport = metrics.generateReport();

        return new TestResult(testName, threadCount, metricsReport, cpuReport);
    }

    private void runMultiThreadedTest(int threadCount, Runnable testCode) {
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(testIterations);

        for (int i = 0; i < testIterations; i++) {
            executor.submit(() -> {
                long start = System.nanoTime();
                try {
                    testCode.run();
                    long duration = System.nanoTime() - start;
                    metrics.recordOperation(duration);
                    metrics.recordLatency(duration);
                } catch (Exception e) {
                    metrics.recordError();
                } finally {
                    latch.countDown();
                }
            });
        }

        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
            try {
                executor.awaitTermination(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public static class TestResult {
        public final String testName;
        public final int threadCount;
        public final PerformanceMetrics.MetricsReport metrics;
        public final CpuMonitor.CpuReport cpuReport;

        public TestResult(String testName, int threadCount,
                         PerformanceMetrics.MetricsReport metrics,
                         CpuMonitor.CpuReport cpuReport) {
            this.testName = testName;
            this.threadCount = threadCount;
            this.metrics = metrics;
            this.cpuReport = cpuReport;
        }

        @Override
        public String toString() {
            return String.format("""

                    =====================================
                    Test: %s
                    Thread Count: %d
                    =====================================
                    %s
                    %s
                    =====================================
                    """,
                    testName,
                    threadCount,
                    metrics.toString(),
                    cpuReport.toString()
            );
        }
    }
}
