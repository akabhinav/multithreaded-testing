package com.testframework.concurrency;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Detects deadlocks in running applications
 */
public class DeadlockDetector {
    private final ThreadMXBean threadMXBean;
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean monitoring = new AtomicBoolean(false);
    private final List<DeadlockInfo> detectedDeadlocks = new ArrayList<>();
    private final long checkIntervalMs;

    public DeadlockDetector() {
        this(1000); // Check every second by default
    }

    public DeadlockDetector(long checkIntervalMs) {
        this.threadMXBean = ManagementFactory.getThreadMXBean();
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        this.checkIntervalMs = checkIntervalMs;
    }

    /**
     * Start continuous deadlock monitoring
     */
    public void startMonitoring() {
        if (monitoring.compareAndSet(false, true)) {
            detectedDeadlocks.clear();
            scheduler.scheduleAtFixedRate(this::checkForDeadlocks, 0, checkIntervalMs, TimeUnit.MILLISECONDS);
        }
    }

    /**
     * Stop deadlock monitoring
     */
    public List<DeadlockInfo> stopMonitoring() {
        monitoring.set(false);
        scheduler.shutdown();
        try {
            scheduler.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return new ArrayList<>(detectedDeadlocks);
    }

    /**
     * Check for deadlocks once
     */
    public DeadlockInfo checkForDeadlocks() {
        long[] deadlockedThreads = threadMXBean.findDeadlockedThreads();

        if (deadlockedThreads != null && deadlockedThreads.length > 0) {
            ThreadInfo[] threadInfos = threadMXBean.getThreadInfo(deadlockedThreads, true, true);
            DeadlockInfo info = new DeadlockInfo(System.currentTimeMillis(), threadInfos);
            detectedDeadlocks.add(info);
            return info;
        }

        return null;
    }

    /**
     * Check for monitor deadlocks (simpler, faster check)
     */
    public DeadlockInfo checkForMonitorDeadlocks() {
        long[] deadlockedThreads = threadMXBean.findMonitorDeadlockedThreads();

        if (deadlockedThreads != null && deadlockedThreads.length > 0) {
            ThreadInfo[] threadInfos = threadMXBean.getThreadInfo(deadlockedThreads, true, true);
            return new DeadlockInfo(System.currentTimeMillis(), threadInfos);
        }

        return null;
    }

    public static class DeadlockInfo {
        public final long timestamp;
        public final ThreadInfo[] deadlockedThreads;

        public DeadlockInfo(long timestamp, ThreadInfo[] deadlockedThreads) {
            this.timestamp = timestamp;
            this.deadlockedThreads = deadlockedThreads;
        }

        public int getDeadlockedThreadCount() {
            return deadlockedThreads.length;
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("Deadlock detected at %tF %<tT%n", timestamp));
            sb.append(String.format("Number of deadlocked threads: %d%n%n", deadlockedThreads.length));

            for (ThreadInfo threadInfo : deadlockedThreads) {
                sb.append(formatThreadInfo(threadInfo));
                sb.append("\n");
            }

            return sb.toString();
        }

        private String formatThreadInfo(ThreadInfo info) {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("Thread \"%s\" (ID: %d, State: %s)%n",
                    info.getThreadName(), info.getThreadId(), info.getThreadState()));

            if (info.getLockName() != null) {
                sb.append(String.format("  Waiting on lock: %s%n", info.getLockName()));
            }

            if (info.getLockOwnerId() >= 0) {
                sb.append(String.format("  Lock owned by thread: %d (%s)%n",
                        info.getLockOwnerId(), info.getLockOwnerName()));
            }

            StackTraceElement[] stackTrace = info.getStackTrace();
            if (stackTrace.length > 0) {
                sb.append("  Stack trace:\n");
                for (int i = 0; i < Math.min(10, stackTrace.length); i++) {
                    sb.append(String.format("    at %s%n", stackTrace[i]));
                }
            }

            return sb.toString();
        }
    }
}
