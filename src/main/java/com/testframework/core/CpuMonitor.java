package com.testframework.core;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Monitors CPU utilization and thread metrics in real-time
 */
public class CpuMonitor {
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final List<CpuSample> samples = new ArrayList<>();
    private final AtomicBoolean monitoring = new AtomicBoolean(false);
    private final OperatingSystemMXBean osBean;
    private final ThreadMXBean threadBean;
    private final long samplingIntervalMs;

    public CpuMonitor() {
        this(100); // Default 100ms sampling
    }

    public CpuMonitor(long samplingIntervalMs) {
        this.samplingIntervalMs = samplingIntervalMs;
        this.osBean = ManagementFactory.getOperatingSystemMXBean();
        this.threadBean = ManagementFactory.getThreadMXBean();
        threadBean.setThreadCpuTimeEnabled(true);
    }

    public void startMonitoring() {
        if (monitoring.compareAndSet(false, true)) {
            samples.clear();
            scheduler.scheduleAtFixedRate(this::sample, 0, samplingIntervalMs, TimeUnit.MILLISECONDS);
        }
    }

    public CpuReport stopMonitoring() {
        monitoring.set(false);
        scheduler.shutdown();
        try {
            scheduler.awaitTermination(1, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return generateReport();
    }

    private void sample() {
        double systemLoadAverage = osBean.getSystemLoadAverage();
        int availableProcessors = osBean.getAvailableProcessors();

        // Get process CPU load if available
        double processCpuLoad = 0;
        if (osBean instanceof com.sun.management.OperatingSystemMXBean sunBean) {
            processCpuLoad = sunBean.getProcessCpuLoad() * 100;
        }

        int threadCount = threadBean.getThreadCount();
        int peakThreadCount = threadBean.getPeakThreadCount();
        long totalStartedThreadCount = threadBean.getTotalStartedThreadCount();

        samples.add(new CpuSample(
                System.nanoTime(),
                systemLoadAverage,
                processCpuLoad,
                availableProcessors,
                threadCount,
                peakThreadCount,
                totalStartedThreadCount
        ));
    }

    private CpuReport generateReport() {
        if (samples.isEmpty()) {
            return new CpuReport(0, 0, 0, 0, 0, 0, 0);
        }

        double avgSystemLoad = samples.stream()
                .mapToDouble(s -> s.systemLoadAverage)
                .average()
                .orElse(0);

        double avgProcessCpu = samples.stream()
                .mapToDouble(s -> s.processCpuLoad)
                .filter(d -> d >= 0)
                .average()
                .orElse(0);

        double maxProcessCpu = samples.stream()
                .mapToDouble(s -> s.processCpuLoad)
                .filter(d -> d >= 0)
                .max()
                .orElse(0);

        double avgThreadCount = samples.stream()
                .mapToDouble(s -> s.threadCount)
                .average()
                .orElse(0);

        int peakThreadCount = samples.stream()
                .mapToInt(s -> s.peakThreadCount)
                .max()
                .orElse(0);

        long totalThreadsCreated = samples.isEmpty() ? 0 :
                samples.get(samples.size() - 1).totalStartedThreadCount;

        return new CpuReport(
                avgSystemLoad,
                avgProcessCpu,
                maxProcessCpu,
                avgThreadCount,
                peakThreadCount,
                totalThreadsCreated,
                samples.get(0).availableProcessors
        );
    }

    private static class CpuSample {
        final long timestamp;
        final double systemLoadAverage;
        final double processCpuLoad;
        final int availableProcessors;
        final int threadCount;
        final int peakThreadCount;
        final long totalStartedThreadCount;

        CpuSample(long timestamp, double systemLoadAverage, double processCpuLoad,
                  int availableProcessors, int threadCount, int peakThreadCount,
                  long totalStartedThreadCount) {
            this.timestamp = timestamp;
            this.systemLoadAverage = systemLoadAverage;
            this.processCpuLoad = processCpuLoad;
            this.availableProcessors = availableProcessors;
            this.threadCount = threadCount;
            this.peakThreadCount = peakThreadCount;
            this.totalStartedThreadCount = totalStartedThreadCount;
        }
    }

    public static class CpuReport {
        public final double avgSystemLoad;
        public final double avgProcessCpuPercent;
        public final double maxProcessCpuPercent;
        public final double avgThreadCount;
        public final int peakThreadCount;
        public final long totalThreadsCreated;
        public final int availableProcessors;

        public CpuReport(double avgSystemLoad, double avgProcessCpuPercent,
                        double maxProcessCpuPercent, double avgThreadCount,
                        int peakThreadCount, long totalThreadsCreated,
                        int availableProcessors) {
            this.avgSystemLoad = avgSystemLoad;
            this.avgProcessCpuPercent = avgProcessCpuPercent;
            this.maxProcessCpuPercent = maxProcessCpuPercent;
            this.avgThreadCount = avgThreadCount;
            this.peakThreadCount = peakThreadCount;
            this.totalThreadsCreated = totalThreadsCreated;
            this.availableProcessors = availableProcessors;
        }

        @Override
        public String toString() {
            return String.format("""
                    CPU Utilization Report:
                    ----------------------
                    Available Processors: %d
                    Avg System Load: %.2f
                    Avg Process CPU: %.2f%%
                    Max Process CPU: %.2f%%
                    Avg Thread Count: %.1f
                    Peak Thread Count: %d
                    Total Threads Created: %d
                    """,
                    availableProcessors,
                    avgSystemLoad,
                    avgProcessCpuPercent,
                    maxProcessCpuPercent,
                    avgThreadCount,
                    peakThreadCount,
                    totalThreadsCreated
            );
        }
    }
}
