# Multithreaded Performance Testing Framework

A comprehensive, powerful framework for testing multithreaded code, performance, I/O operations, CPU utilization, and virtual threads in Java 21+.

## Features

### 🧵 Multithreading Tests
- **Thread Safety Testing**: Detect race conditions and thread-safety issues
- **Concurrency Testing**: Test concurrent operations with multiple threads
- **Lock Contention Analysis**: Measure contention and wait times
- **Deadlock Detection**: Automatic deadlock detection and reporting
- **Stress Testing**: Test with varying thread counts

### ⚡ Performance Benchmarking
- **Throughput Measurement**: Operations per second
- **Latency Analysis**: Min, max, average, P50, P95, P99 latencies
- **Warmup Support**: Eliminate JIT compilation effects
- **Real-time Metrics**: Concurrent metrics collection
- **Detailed Reports**: Comprehensive performance reports

### 💾 I/O Performance Testing
- **Sequential I/O**: Test sequential read/write performance
- **Random Access**: Test random access patterns
- **NIO Channels**: Test Java NIO channel performance
- **Concurrent I/O**: Test parallel I/O operations
- **Throughput Tracking**: MB/sec throughput measurement

### 🖥️ CPU Utilization Monitoring
- **Real-time Monitoring**: Continuous CPU sampling
- **Process CPU Load**: Track application CPU usage
- **Thread Metrics**: Monitor thread count and creation
- **System Load**: Track overall system load
- **Peak Detection**: Identify peak resource usage

### 🚀 Virtual Thread Testing (Java 21+)
- **Platform vs Virtual**: Compare platform and virtual threads
- **Scalability Tests**: Test scalability with increasing load
- **CPU-bound Tasks**: Compare performance for CPU-intensive work
- **I/O-bound Tasks**: Compare performance for I/O operations
- **Resource Efficiency**: Analyze thread count and resource usage

## Requirements

- Java 21 or higher (for virtual thread support)
- Maven 3.6+

## Installation

Clone the repository:
```bash
git clone <repository-url>
cd multithreaded-testing
```

Build the project:
```bash
mvn clean install
```

## Quick Start

### Basic Performance Test

```java
import com.testframework.core.PerformanceTestRunner;

PerformanceTestRunner runner = new PerformanceTestRunner();
PerformanceTestRunner.TestResult result = runner.runTest(
    "My Test",
    () -> {
        // Your code to test
        double sum = 0;
        for (int i = 0; i < 1000; i++) {
            sum += Math.sqrt(i);
        }
    }
);

System.out.println(result);
```

### Multithreaded Test

```java
// Test with 8 threads
PerformanceTestRunner.TestResult result = runner.runTest(
    "Parallel Test",
    8,  // thread count
    () -> {
        // Your parallel code
    }
);
```

### Thread Safety Test

```java
import com.testframework.concurrency.ConcurrencyTester;

ConcurrencyTester tester = new ConcurrencyTester(10, 10000);
ConcurrencyTester.ConcurrencyTestResult result = tester.testThreadSafety(
    () -> {
        // Code to test for thread safety
        myDataStructure.add(item);
    },
    "Thread Safety Test"
);

System.out.println(result);
tester.shutdown();
```

### Deadlock Detection

```java
import com.testframework.concurrency.DeadlockDetector;

DeadlockDetector detector = new DeadlockDetector(500); // Check every 500ms
detector.startMonitoring();

// Run your code that might deadlock

List<DeadlockDetector.DeadlockInfo> deadlocks = detector.stopMonitoring();
deadlocks.forEach(System.out::println);
```

### I/O Performance Test

```java
import com.testframework.io.IoPerformanceTester;
import java.nio.file.Path;

Path tempDir = Path.of("/tmp/test");
IoPerformanceTester ioTester = new IoPerformanceTester(tempDir);

// Sequential write: 100MB file, 64KB buffer
IoPerformanceTester.IoTestResult result =
    ioTester.testSequentialWrite(100, 64);
System.out.println(result);

// Concurrent I/O: 8 threads, 50MB each
IoPerformanceTester.IoTestResult concurrentResult =
    ioTester.testConcurrentIO(8, 50);
System.out.println(concurrentResult);
```

### Virtual Thread Comparison

```java
import com.testframework.virtualthreads.VirtualThreadTester;

VirtualThreadTester tester = new VirtualThreadTester(10000);

// Compare platform vs virtual threads for I/O-bound tasks
VirtualThreadTester.ComparisonResult result = tester.compareIoBoundTasks(
    () -> {
        Thread.sleep(10); // Simulate I/O
        return null;
    },
    100  // Platform thread pool size
);

System.out.println(result);
```

### Virtual Thread Scalability

```java
VirtualThreadTester.ScalabilityResult result = tester.testScalability(
    () -> {
        Thread.sleep(5);
        return null;
    },
    100, 500, 1000, 5000, 10000  // Task counts to test
);

System.out.println(result);
```

### Lock Contention Analysis

```java
import java.util.concurrent.locks.ReentrantLock;

ReentrantLock lock = new ReentrantLock();
ConcurrencyTester tester = new ConcurrencyTester(20, 1000);

ConcurrencyTester.ContentionTestResult result = tester.testContention(
    () -> {
        lock.lock();
        try {
            // Critical section
            counter.incrementAndGet();
        } finally {
            lock.unlock();
        }
        return null;
    },
    "Lock Contention Test"
);

System.out.println(result);
```

## Architecture

### Core Components

- **PerformanceMetrics**: Collects and analyzes performance metrics (latency, throughput, percentiles)
- **CpuMonitor**: Monitors CPU usage and thread metrics in real-time
- **PerformanceTestRunner**: Main test runner coordinating tests with metrics collection

### Concurrency Components

- **ConcurrencyTester**: Tests thread safety and concurrent operations
- **DeadlockDetector**: Detects and reports deadlocks

### I/O Components

- **IoPerformanceTester**: Comprehensive I/O performance testing

### Virtual Thread Components

- **VirtualThreadTester**: Compares and tests virtual vs platform threads

## Running Tests

Run all example tests:
```bash
mvn test
```

Run specific test class:
```bash
mvn test -Dtest=PerformanceTestExamples
```

Run with specific test:
```bash
mvn test -Dtest=PerformanceTestExamples#testVirtualThreadsVsPlatformThreads
```

## Example Output

```
Performance Metrics Report:
---------------------------
Total Duration: 5.23 seconds
Operations: 10000 (Errors: 0, Success Rate: 100.00%)
Throughput: 1912.05 ops/sec

Latency Statistics (ms):
  Min: 0.045
  Max: 2.341
  Avg: 0.523
  P50: 0.487
  P95: 0.892
  P99: 1.234

CPU Utilization Report:
----------------------
Available Processors: 8
Avg System Load: 2.34
Avg Process CPU: 45.67%
Max Process CPU: 78.23%
Avg Thread Count: 12.5
Peak Thread Count: 16
Total Threads Created: 45
```

## Best Practices

1. **Warmup**: Always include warmup iterations to eliminate JIT effects
2. **Isolation**: Run tests in isolation to avoid interference
3. **Multiple Runs**: Run tests multiple times and compare results
4. **Resource Cleanup**: Always call `shutdown()` on testers
5. **Realistic Workloads**: Use realistic workloads that match production scenarios

## Advanced Usage

### Custom Metrics Collection

```java
PerformanceMetrics metrics = new PerformanceMetrics();
metrics.start();

// Your code
long opStart = System.nanoTime();
performOperation();
metrics.recordOperation(System.nanoTime() - opStart);
metrics.recordBytesProcessed(bytesProcessed);

metrics.stop();
PerformanceMetrics.MetricsReport report = metrics.generateReport();
```

### Continuous Monitoring

```java
CpuMonitor monitor = new CpuMonitor(100); // Sample every 100ms
monitor.startMonitoring();

// Run your application

CpuMonitor.CpuReport report = monitor.stopMonitoring();
System.out.println(report);
```

## Performance Tips

1. Use virtual threads for I/O-bound tasks (10-100x more scalable)
2. Use platform threads for CPU-bound tasks
3. Monitor lock contention - high contention indicates bottlenecks
4. Use NIO for high-throughput I/O operations
5. Tune thread pool sizes based on workload characteristics

## Troubleshooting

### High CPU Usage
- Check for tight loops without yielding
- Verify thread pool sizes aren't excessive
- Monitor contention ratios

### Low Throughput
- Check for lock contention
- Verify I/O isn't blocking threads
- Consider using virtual threads for I/O operations

### Deadlocks
- Use DeadlockDetector to identify problem areas
- Review lock acquisition order
- Consider using timeout-based locks

## Contributing

Contributions are welcome! Please ensure:
- Code follows Java conventions
- Tests are included
- Documentation is updated

## License

[Your License Here]

## Support

For issues and questions, please open an issue on GitHub.
