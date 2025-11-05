package com.testframework;

import com.testframework.core.PerformanceTestRunner;
import com.testframework.concurrency.ConcurrencyTester;
import com.testframework.concurrency.DeadlockDetector;
import com.testframework.io.IoPerformanceTester;
import com.testframework.virtualthreads.VirtualThreadTester;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Standalone benchmark runner demonstrating all framework capabilities
 * Run with: mvn exec:java -Dexec.mainClass="com.testframework.BenchmarkRunner"
 */
public class BenchmarkRunner {

    public static void main(String[] args) throws Exception {
        System.out.println("=".repeat(80));
        System.out.println("Multithreaded Performance Testing Framework - Comprehensive Benchmark");
        System.out.println("=".repeat(80));
        System.out.println();

        // 1. Basic Performance Test
        runBasicPerformanceTest();

        // 2. Multithreaded Scalability Test
        runScalabilityTest();

        // 3. Thread Safety Test
        runThreadSafetyTest();

        // 4. Lock Contention Test
        runLockContentionTest();

        // 5. I/O Performance Test
        runIoPerformanceTest();

        // 6. Virtual Threads Comparison
        runVirtualThreadsTest();

        System.out.println("\n" + "=".repeat(80));
        System.out.println("Benchmark Complete!");
        System.out.println("=".repeat(80));
    }

    private static void runBasicPerformanceTest() {
        System.out.println("\n>>> 1. Basic Performance Test");
        System.out.println("-".repeat(80));

        PerformanceTestRunner runner = new PerformanceTestRunner(10, 1000);
        PerformanceTestRunner.TestResult result = runner.runTest(
                "CPU-bound Computation",
                () -> {
                    double sum = 0;
                    for (int i = 0; i < 10000; i++) {
                        sum += Math.sqrt(i) * Math.sin(i) * Math.cos(i);
                    }
                }
        );

        System.out.println(result);
    }

    private static void runScalabilityTest() {
        System.out.println("\n>>> 2. Multithreaded Scalability Test");
        System.out.println("-".repeat(80));

        PerformanceTestRunner runner = new PerformanceTestRunner(5, 500);

        System.out.println("Testing with 1, 2, 4, 8, 16 threads...\n");
        for (int threads : new int[]{1, 2, 4, 8, 16}) {
            PerformanceTestRunner.TestResult result = runner.runTest(
                    "Parallel Matrix Multiplication",
                    threads,
                    () -> {
                        // Simulate matrix computation
                        double[][] matrix = new double[50][50];
                        for (int i = 0; i < 50; i++) {
                            for (int j = 0; j < 50; j++) {
                                for (int k = 0; k < 50; k++) {
                                    matrix[i][j] += Math.random() * Math.random();
                                }
                            }
                        }
                    }
            );

            System.out.printf("Threads: %2d | Throughput: %.2f ops/sec | Avg Latency: %.3f ms%n",
                    threads,
                    result.metrics.throughputOpsPerSec,
                    result.metrics.latencyStats.getAverage() / 1_000_000.0);
        }
    }

    private static void runThreadSafetyTest() {
        System.out.println("\n>>> 3. Thread Safety Test");
        System.out.println("-".repeat(80));

        ConcurrentHashMap<String, AtomicInteger> map = new ConcurrentHashMap<>();
        ConcurrencyTester tester = new ConcurrencyTester(16, 10000);

        ConcurrencyTester.ConcurrencyTestResult result = tester.testThreadSafety(
                () -> {
                    String key = "key" + (int) (Math.random() * 100);
                    map.computeIfAbsent(key, k -> new AtomicInteger(0)).incrementAndGet();
                },
                "ConcurrentHashMap with 16 threads"
        );

        System.out.println(result);
        System.out.println("Final map size: " + map.size());
        System.out.println("Total increments: " + map.values().stream().mapToInt(AtomicInteger::get).sum());

        tester.shutdown();
    }

    private static void runLockContentionTest() {
        System.out.println("\n>>> 4. Lock Contention Analysis");
        System.out.println("-".repeat(80));

        AtomicInteger counter = new AtomicInteger(0);
        ConcurrencyTester tester = new ConcurrencyTester(10, 5000);

        ConcurrencyTester.ContentionTestResult result = tester.testContention(
                () -> {
                    // Simulate critical section
                    int value = counter.incrementAndGet();
                    if (value % 1000 == 0) {
                        Thread.sleep(0, 1000); // 1 microsecond
                    }
                    return null;
                },
                "Contended Counter Operations"
        );

        System.out.println(result);
        tester.shutdown();
    }

    private static void runIoPerformanceTest() throws Exception {
        System.out.println("\n>>> 5. I/O Performance Test");
        System.out.println("-".repeat(80));

        Path tempDir = Files.createTempDirectory("benchmark");
        IoPerformanceTester ioTester = new IoPerformanceTester(tempDir);

        System.out.println("Testing Sequential Write...");
        IoPerformanceTester.IoTestResult writeResult =
                ioTester.testSequentialWrite(50, 64);
        System.out.printf("Sequential Write: %.2f MB/sec%n",
                writeResult.metrics.throughputBytesPerSec / (1024.0 * 1024.0));

        System.out.println("\nTesting Sequential Read...");
        IoPerformanceTester.IoTestResult readResult =
                ioTester.testSequentialRead(50, 64);
        System.out.printf("Sequential Read: %.2f MB/sec%n",
                readResult.metrics.throughputBytesPerSec / (1024.0 * 1024.0));

        System.out.println("\nTesting NIO Channel Write...");
        IoPerformanceTester.IoTestResult nioResult =
                ioTester.testNioChannelWrite(50, 64);
        System.out.printf("NIO Channel Write: %.2f MB/sec%n",
                nioResult.metrics.throughputBytesPerSec / (1024.0 * 1024.0));

        System.out.println("\nTesting Concurrent I/O (4 threads)...");
        IoPerformanceTester.IoTestResult concurrentResult =
                ioTester.testConcurrentIO(4, 25);
        System.out.printf("Concurrent I/O: %.2f MB/sec%n",
                concurrentResult.metrics.throughputBytesPerSec / (1024.0 * 1024.0));

        // Cleanup
        deleteDirectory(tempDir);
    }

    private static void runVirtualThreadsTest() {
        System.out.println("\n>>> 6. Virtual Threads vs Platform Threads");
        System.out.println("-".repeat(80));

        System.out.println("\n--- I/O-bound Task Test (1000 tasks) ---");
        VirtualThreadTester tester1 = new VirtualThreadTester(1000);
        VirtualThreadTester.ComparisonResult ioResult = tester1.compareIoBoundTasks(
                () -> {
                    Thread.sleep(10); // Simulate I/O wait
                    return null;
                },
                50  // Platform thread pool size
        );

        System.out.printf("Platform Threads: %.2f sec, %.0f tasks/sec%n",
                ioResult.platformResult.totalDurationNanos / 1_000_000_000.0,
                ioResult.platformResult.taskCount / (ioResult.platformResult.totalDurationNanos / 1_000_000_000.0));

        System.out.printf("Virtual Threads:  %.2f sec, %.0f tasks/sec%n",
                ioResult.virtualResult.totalDurationNanos / 1_000_000_000.0,
                ioResult.virtualResult.taskCount / (ioResult.virtualResult.totalDurationNanos / 1_000_000_000.0));

        System.out.printf("Speedup: %.2fx | Throughput Improvement: %.1f%%%n",
                ioResult.getSpeedup(),
                ioResult.getThroughputImprovement());

        System.out.println("\n--- Scalability Test ---");
        VirtualThreadTester tester2 = new VirtualThreadTester(1000);
        VirtualThreadTester.ScalabilityResult scalability = tester2.testScalability(
                () -> {
                    Thread.sleep(5);
                    return null;
                },
                100, 500, 1000, 5000
        );
        System.out.println(scalability);
    }

    private static void deleteDirectory(Path path) throws Exception {
        if (Files.exists(path)) {
            Files.walk(path)
                    .sorted((a, b) -> b.compareTo(a))
                    .forEach(p -> {
                        try {
                            Files.delete(p);
                        } catch (Exception e) {
                            // Ignore
                        }
                    });
        }
    }
}
