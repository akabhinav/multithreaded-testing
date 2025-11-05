package com.testframework.virtualthreads;

import com.testframework.core.PerformanceMetrics;
import com.testframework.core.CpuMonitor;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tests and compares virtual threads (Java 21+) vs platform threads
 */
public class VirtualThreadTester {
    private final int taskCount;
    private final PerformanceMetrics platformMetrics;
    private final PerformanceMetrics virtualMetrics;
    private final CpuMonitor cpuMonitor;

    public VirtualThreadTester(int taskCount) {
        this.taskCount = taskCount;
        this.platformMetrics = new PerformanceMetrics();
        this.virtualMetrics = new PerformanceMetrics();
        this.cpuMonitor = new CpuMonitor();
    }

    /**
     * Compare platform threads vs virtual threads for CPU-bound tasks
     */
    public ComparisonResult compareCpuBoundTasks(Callable<Void> task, int threadPoolSize) {
        System.out.println("Testing CPU-bound task with " + taskCount + " operations...");

        // Test with platform threads
        System.out.println("Running with platform threads...");
        cpuMonitor.startMonitoring();
        TestResult platformResult = runWithPlatformThreads(task, threadPoolSize);
        CpuMonitor.CpuReport platformCpu = cpuMonitor.stopMonitoring();

        // Test with virtual threads
        System.out.println("Running with virtual threads...");
        cpuMonitor.startMonitoring();
        TestResult virtualResult = runWithVirtualThreads(task);
        CpuMonitor.CpuReport virtualCpu = cpuMonitor.stopMonitoring();

        return new ComparisonResult(platformResult, virtualResult, platformCpu, virtualCpu);
    }

    /**
     * Compare platform threads vs virtual threads for I/O-bound tasks
     */
    public ComparisonResult compareIoBoundTasks(Callable<Void> task, int threadPoolSize) {
        System.out.println("Testing I/O-bound task with " + taskCount + " operations...");

        // Test with platform threads
        System.out.println("Running with platform threads...");
        cpuMonitor.startMonitoring();
        TestResult platformResult = runWithPlatformThreads(task, threadPoolSize);
        CpuMonitor.CpuReport platformCpu = cpuMonitor.stopMonitoring();

        // Test with virtual threads
        System.out.println("Running with virtual threads...");
        cpuMonitor.startMonitoring();
        TestResult virtualResult = runWithVirtualThreads(task);
        CpuMonitor.CpuReport virtualCpu = cpuMonitor.stopMonitoring();

        return new ComparisonResult(platformResult, virtualResult, platformCpu, virtualCpu);
    }

    /**
     * Test scalability by increasing task count
     */
    public ScalabilityResult testScalability(Callable<Void> task, int... taskCounts) {
        ScalabilityResult result = new ScalabilityResult();

        for (int count : taskCounts) {
            VirtualThreadTester tester = new VirtualThreadTester(count);

            System.out.println("\nTesting with " + count + " tasks...");

            // Platform threads
            long platformStart = System.nanoTime();
            tester.runWithPlatformThreads(task, Math.min(100, count));
            long platformDuration = System.nanoTime() - platformStart;

            // Virtual threads
            long virtualStart = System.nanoTime();
            tester.runWithVirtualThreads(task);
            long virtualDuration = System.nanoTime() - virtualStart;

            result.addDataPoint(count, platformDuration, virtualDuration);
        }

        return result;
    }

    private TestResult runWithPlatformThreads(Callable<Void> task, int threadPoolSize) {
        ExecutorService executor = Executors.newFixedThreadPool(threadPoolSize);
        return runTasks(executor, task, platformMetrics, "Platform");
    }

    private TestResult runWithVirtualThreads(Callable<Void> task) {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        return runTasks(executor, task, virtualMetrics, "Virtual");
    }

    private TestResult runTasks(ExecutorService executor, Callable<Void> task,
                                PerformanceMetrics metrics, String threadType) {
        metrics.start();
        CountDownLatch latch = new CountDownLatch(taskCount);
        AtomicInteger errors = new AtomicInteger(0);

        long startTime = System.nanoTime();

        for (int i = 0; i < taskCount; i++) {
            executor.submit(() -> {
                long taskStart = System.nanoTime();
                try {
                    task.call();
                    long duration = System.nanoTime() - taskStart;
                    metrics.recordOperation(duration);
                    metrics.recordLatency(duration);
                } catch (Exception e) {
                    metrics.recordError();
                    errors.incrementAndGet();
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
                executor.awaitTermination(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        metrics.stop();
        long totalTime = System.nanoTime() - startTime;

        return new TestResult(threadType, totalTime, taskCount, errors.get(), metrics.generateReport());
    }

    public static class TestResult {
        public final String threadType;
        public final long totalDurationNanos;
        public final int taskCount;
        public final int errorCount;
        public final PerformanceMetrics.MetricsReport metrics;

        public TestResult(String threadType, long totalDurationNanos, int taskCount,
                         int errorCount, PerformanceMetrics.MetricsReport metrics) {
            this.threadType = threadType;
            this.totalDurationNanos = totalDurationNanos;
            this.taskCount = taskCount;
            this.errorCount = errorCount;
            this.metrics = metrics;
        }

        @Override
        public String toString() {
            return String.format("""
                    Thread Type: %s
                    Total Duration: %.3f seconds
                    Tasks: %d (Errors: %d)
                    Throughput: %.2f tasks/sec
                    """,
                    threadType,
                    totalDurationNanos / 1_000_000_000.0,
                    taskCount,
                    errorCount,
                    taskCount / (totalDurationNanos / 1_000_000_000.0)
            );
        }
    }

    public static class ComparisonResult {
        public final TestResult platformResult;
        public final TestResult virtualResult;
        public final CpuMonitor.CpuReport platformCpu;
        public final CpuMonitor.CpuReport virtualCpu;

        public ComparisonResult(TestResult platformResult, TestResult virtualResult,
                              CpuMonitor.CpuReport platformCpu, CpuMonitor.CpuReport virtualCpu) {
            this.platformResult = platformResult;
            this.virtualResult = virtualResult;
            this.platformCpu = platformCpu;
            this.virtualCpu = virtualCpu;
        }

        public double getSpeedup() {
            return (double) platformResult.totalDurationNanos / virtualResult.totalDurationNanos;
        }

        public double getThroughputImprovement() {
            double platformThroughput = platformResult.taskCount /
                    (platformResult.totalDurationNanos / 1_000_000_000.0);
            double virtualThroughput = virtualResult.taskCount /
                    (virtualResult.totalDurationNanos / 1_000_000_000.0);
            return (virtualThroughput - platformThroughput) / platformThroughput * 100;
        }

        @Override
        public String toString() {
            return String.format("""

                    =====================================
                    Virtual Thread Comparison Report
                    =====================================

                    PLATFORM THREADS:
                    %s
                    CPU Stats:
                    %s

                    VIRTUAL THREADS:
                    %s
                    CPU Stats:
                    %s

                    COMPARISON:
                    Speedup: %.2fx
                    Throughput Improvement: %.2f%%
                    Thread Count Reduction: %.1f%%
                    =====================================
                    """,
                    platformResult.toString(),
                    platformCpu.toString(),
                    virtualResult.toString(),
                    virtualCpu.toString(),
                    getSpeedup(),
                    getThroughputImprovement(),
                    (1 - virtualCpu.peakThreadCount / (double) platformCpu.peakThreadCount) * 100
            );
        }
    }

    public static class ScalabilityResult {
        private final java.util.List<DataPoint> dataPoints = new java.util.ArrayList<>();

        public void addDataPoint(int taskCount, long platformNanos, long virtualNanos) {
            dataPoints.add(new DataPoint(taskCount, platformNanos, virtualNanos));
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("\nScalability Test Results:\n");
            sb.append("Task Count | Platform (ms) | Virtual (ms) | Speedup\n");
            sb.append("-----------|---------------|--------------|--------\n");

            for (DataPoint dp : dataPoints) {
                double speedup = (double) dp.platformNanos / dp.virtualNanos;
                sb.append(String.format("%10d | %13.2f | %12.2f | %.2fx%n",
                        dp.taskCount,
                        dp.platformNanos / 1_000_000.0,
                        dp.virtualNanos / 1_000_000.0,
                        speedup));
            }

            return sb.toString();
        }

        private static class DataPoint {
            final int taskCount;
            final long platformNanos;
            final long virtualNanos;

            DataPoint(int taskCount, long platformNanos, long virtualNanos) {
                this.taskCount = taskCount;
                this.platformNanos = platformNanos;
                this.virtualNanos = virtualNanos;
            }
        }
    }
}
