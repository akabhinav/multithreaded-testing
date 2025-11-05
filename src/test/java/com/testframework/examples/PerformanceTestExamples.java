package com.testframework.examples;

import com.testframework.core.PerformanceTestRunner;
import com.testframework.concurrency.ConcurrencyTester;
import com.testframework.concurrency.DeadlockDetector;
import com.testframework.io.IoPerformanceTester;
import com.testframework.virtualthreads.VirtualThreadTester;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Comprehensive examples demonstrating the framework's capabilities
 */
public class PerformanceTestExamples {

    @Test
    public void testBasicPerformance() {
        PerformanceTestRunner runner = new PerformanceTestRunner(10, 1000);

        // Test a simple computation
        PerformanceTestRunner.TestResult result = runner.runTest(
                "Simple Computation",
                () -> {
                    double sum = 0;
                    for (int i = 0; i < 1000; i++) {
                        sum += Math.sqrt(i);
                    }
                }
        );

        System.out.println(result);
    }

    @Test
    public void testMultithreadedPerformance() {
        PerformanceTestRunner runner = new PerformanceTestRunner(5, 1000);

        // Test with different thread counts
        for (int threads : new int[]{1, 2, 4, 8, 16}) {
            PerformanceTestRunner.TestResult result = runner.runTest(
                    "Parallel Computation",
                    threads,
                    () -> {
                        double sum = 0;
                        for (int i = 0; i < 10000; i++) {
                            sum += Math.sqrt(i) * Math.sin(i);
                        }
                    }
            );

            System.out.println(result);
        }
    }

    @Test
    public void testThreadSafety() {
        // Test thread-safe data structure
        ConcurrentHashMap<String, Integer> map = new ConcurrentHashMap<>();
        ConcurrencyTester tester = new ConcurrencyTester(10, 10000);

        ConcurrencyTester.ConcurrencyTestResult result = tester.testThreadSafety(
                () -> {
                    String key = "key" + (int) (Math.random() * 100);
                    map.compute(key, (k, v) -> (v == null) ? 1 : v + 1);
                },
                "ConcurrentHashMap Operations"
        );

        System.out.println(result);
        System.out.println("Final map size: " + map.size());
        tester.shutdown();
    }

    @Test
    public void testLockContention() {
        ReentrantLock lock = new ReentrantLock();
        AtomicInteger counter = new AtomicInteger(0);

        ConcurrencyTester tester = new ConcurrencyTester(20, 1000);

        ConcurrencyTester.ContentionTestResult result = tester.testContention(
                () -> {
                    lock.lock();
                    try {
                        counter.incrementAndGet();
                        // Simulate some work
                        Thread.sleep(0, 100); // 100 nanoseconds
                    } finally {
                        lock.unlock();
                    }
                    return null;
                },
                "ReentrantLock Contention"
        );

        System.out.println(result);
        System.out.println("Final counter value: " + counter.get());
        tester.shutdown();
    }

    @Test
    public void testDeadlockDetection() {
        Object lock1 = new Object();
        Object lock2 = new Object();

        DeadlockDetector detector = new DeadlockDetector(500);
        detector.startMonitoring();

        // Create potential deadlock scenario
        Thread t1 = new Thread(() -> {
            synchronized (lock1) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                synchronized (lock2) {
                    System.out.println("Thread 1 acquired both locks");
                }
            }
        });

        Thread t2 = new Thread(() -> {
            synchronized (lock2) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                synchronized (lock1) {
                    System.out.println("Thread 2 acquired both locks");
                }
            }
        });

        t1.start();
        t2.start();

        try {
            Thread.sleep(2000); // Let detector run
            List<DeadlockDetector.DeadlockInfo> deadlocks = detector.stopMonitoring();

            if (!deadlocks.isEmpty()) {
                System.out.println("Deadlocks detected:");
                deadlocks.forEach(System.out::println);
            } else {
                System.out.println("No deadlocks detected");
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    public void testIoPerformance(@TempDir Path tempDir) {
        IoPerformanceTester ioTester = new IoPerformanceTester(tempDir);

        // Sequential write test
        IoPerformanceTester.IoTestResult writeResult =
                ioTester.testSequentialWrite(100, 64); // 100MB, 64KB buffer
        System.out.println(writeResult);

        // Sequential read test
        IoPerformanceTester.IoTestResult readResult =
                ioTester.testSequentialRead(100, 64);
        System.out.println(readResult);

        // Random access test
        IoPerformanceTester.IoTestResult randomResult =
                ioTester.testRandomAccess(50, 10000); // 50MB file, 10k operations
        System.out.println(randomResult);

        // NIO Channel test
        IoPerformanceTester.IoTestResult nioResult =
                ioTester.testNioChannelWrite(100, 64);
        System.out.println(nioResult);

        // Concurrent I/O test
        IoPerformanceTester.IoTestResult concurrentResult =
                ioTester.testConcurrentIO(8, 50); // 8 threads, 50MB each
        System.out.println(concurrentResult);
    }

    @Test
    public void testVirtualThreadsVsPlatformThreads() {
        VirtualThreadTester tester = new VirtualThreadTester(10000);

        // CPU-bound task
        VirtualThreadTester.ComparisonResult cpuResult = tester.compareCpuBoundTasks(
                () -> {
                    // Simulate CPU work
                    double sum = 0;
                    for (int i = 0; i < 1000; i++) {
                        sum += Math.sqrt(i) * Math.sin(i);
                    }
                    return null;
                },
                100 // Platform thread pool size
        );
        System.out.println(cpuResult);

        // I/O-bound task
        VirtualThreadTester tester2 = new VirtualThreadTester(10000);
        VirtualThreadTester.ComparisonResult ioResult = tester2.compareIoBoundTasks(
                () -> {
                    // Simulate I/O wait
                    Thread.sleep(1);
                    return null;
                },
                100
        );
        System.out.println(ioResult);
    }

    @Test
    public void testVirtualThreadScalability() {
        VirtualThreadTester tester = new VirtualThreadTester(1000);

        VirtualThreadTester.ScalabilityResult result = tester.testScalability(
                () -> {
                    Thread.sleep(10);
                    return null;
                },
                100, 500, 1000, 5000, 10000, 50000
        );

        System.out.println(result);
    }

    @Test
    public void testStressWithVariousThreadCounts() {
        AtomicInteger sharedCounter = new AtomicInteger(0);

        ConcurrencyTester tester = new ConcurrencyTester(1, 10000);
        List<ConcurrencyTester.ConcurrencyTestResult> results = tester.stressTest(
                sharedCounter::incrementAndGet,
                "Atomic Counter Stress Test",
                1, 2, 4, 8, 16, 32, 64
        );

        results.forEach(System.out::println);

        System.out.println("Final counter value: " + sharedCounter.get());
    }
}
