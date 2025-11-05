package com.testframework.core;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LongSummaryStatistics;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;

/**
 * Comprehensive performance metrics collection and analysis
 */
public class PerformanceMetrics {
    private final ConcurrentLinkedQueue<Long> latencies = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<Long> operationTimes = new ConcurrentLinkedQueue<>();
    private volatile long startTime;
    private volatile long endTime;
    private volatile long operationCount = 0;
    private volatile long errorCount = 0;
    private volatile long totalBytesProcessed = 0;

    public void start() {
        this.startTime = System.nanoTime();
    }

    public void stop() {
        this.endTime = System.nanoTime();
    }

    public void recordLatency(long nanos) {
        latencies.add(nanos);
    }

    public void recordOperation(long durationNanos) {
        operationTimes.add(durationNanos);
        operationCount++;
    }

    public void recordError() {
        errorCount++;
    }

    public void recordBytesProcessed(long bytes) {
        totalBytesProcessed += bytes;
    }

    public MetricsReport generateReport() {
        List<Long> latencyList = new ArrayList<>(latencies);
        List<Long> operationList = new ArrayList<>(operationTimes);

        Collections.sort(latencyList);
        Collections.sort(operationList);

        long totalDuration = endTime - startTime;
        double durationSeconds = totalDuration / 1_000_000_000.0;

        return new MetricsReport(
                totalDuration,
                operationCount,
                errorCount,
                calculateThroughput(operationCount, durationSeconds),
                calculateStatistics(latencyList),
                calculateStatistics(operationList),
                calculatePercentile(latencyList, 50),
                calculatePercentile(latencyList, 95),
                calculatePercentile(latencyList, 99),
                totalBytesProcessed,
                totalBytesProcessed / durationSeconds
        );
    }

    private double calculateThroughput(long operations, double seconds) {
        return seconds > 0 ? operations / seconds : 0;
    }

    private LongSummaryStatistics calculateStatistics(List<Long> values) {
        return values.stream().collect(Collectors.summarizingLong(Long::longValue));
    }

    private long calculatePercentile(List<Long> sortedValues, int percentile) {
        if (sortedValues.isEmpty()) return 0;
        int index = (int) Math.ceil(sortedValues.size() * percentile / 100.0) - 1;
        return sortedValues.get(Math.max(0, Math.min(index, sortedValues.size() - 1)));
    }

    public static class MetricsReport {
        public final long totalDurationNanos;
        public final long operationCount;
        public final long errorCount;
        public final double throughputOpsPerSec;
        public final LongSummaryStatistics latencyStats;
        public final LongSummaryStatistics operationStats;
        public final long p50LatencyNanos;
        public final long p95LatencyNanos;
        public final long p99LatencyNanos;
        public final long totalBytesProcessed;
        public final double throughputBytesPerSec;

        public MetricsReport(long totalDurationNanos, long operationCount, long errorCount,
                           double throughputOpsPerSec, LongSummaryStatistics latencyStats,
                           LongSummaryStatistics operationStats, long p50LatencyNanos,
                           long p95LatencyNanos, long p99LatencyNanos, long totalBytesProcessed,
                           double throughputBytesPerSec) {
            this.totalDurationNanos = totalDurationNanos;
            this.operationCount = operationCount;
            this.errorCount = errorCount;
            this.throughputOpsPerSec = throughputOpsPerSec;
            this.latencyStats = latencyStats;
            this.operationStats = operationStats;
            this.p50LatencyNanos = p50LatencyNanos;
            this.p95LatencyNanos = p95LatencyNanos;
            this.p99LatencyNanos = p99LatencyNanos;
            this.totalBytesProcessed = totalBytesProcessed;
            this.throughputBytesPerSec = throughputBytesPerSec;
        }

        @Override
        public String toString() {
            return String.format("""
                    Performance Metrics Report:
                    ---------------------------
                    Total Duration: %.2f seconds
                    Operations: %d (Errors: %d, Success Rate: %.2f%%)
                    Throughput: %.2f ops/sec

                    Latency Statistics (ms):
                      Min: %.3f
                      Max: %.3f
                      Avg: %.3f
                      P50: %.3f
                      P95: %.3f
                      P99: %.3f

                    Data Processed: %.2f MB
                    I/O Throughput: %.2f MB/sec
                    """,
                    totalDurationNanos / 1_000_000_000.0,
                    operationCount,
                    errorCount,
                    operationCount > 0 ? (operationCount - errorCount) * 100.0 / operationCount : 0,
                    throughputOpsPerSec,
                    latencyStats.getMin() / 1_000_000.0,
                    latencyStats.getMax() / 1_000_000.0,
                    latencyStats.getAverage() / 1_000_000.0,
                    p50LatencyNanos / 1_000_000.0,
                    p95LatencyNanos / 1_000_000.0,
                    p99LatencyNanos / 1_000_000.0,
                    totalBytesProcessed / (1024.0 * 1024.0),
                    throughputBytesPerSec / (1024.0 * 1024.0)
            );
        }
    }
}
