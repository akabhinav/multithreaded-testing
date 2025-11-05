package com.testframework.io;

import com.testframework.core.PerformanceMetrics;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.*;
import java.util.Random;

/**
 * Tests I/O performance for various operations
 */
public class IoPerformanceTester {
    private final Path testDirectory;
    private final Random random = new Random();

    public IoPerformanceTester(Path testDirectory) {
        this.testDirectory = testDirectory;
    }

    /**
     * Test sequential write performance
     */
    public IoTestResult testSequentialWrite(int fileSizeMB, int bufferSizeKB) {
        Path testFile = testDirectory.resolve("seq_write_test.dat");
        PerformanceMetrics metrics = new PerformanceMetrics();

        try {
            Files.deleteIfExists(testFile);
            byte[] buffer = new byte[bufferSizeKB * 1024];
            random.nextBytes(buffer);

            metrics.start();
            try (FileOutputStream fos = new FileOutputStream(testFile.toFile());
                 BufferedOutputStream bos = new BufferedOutputStream(fos, bufferSizeKB * 1024)) {

                int iterations = (fileSizeMB * 1024) / bufferSizeKB;
                for (int i = 0; i < iterations; i++) {
                    long start = System.nanoTime();
                    bos.write(buffer);
                    metrics.recordOperation(System.nanoTime() - start);
                    metrics.recordBytesProcessed(buffer.length);
                }
            }
            metrics.stop();

            Files.deleteIfExists(testFile);
            return new IoTestResult("Sequential Write", metrics.generateReport());

        } catch (IOException e) {
            throw new RuntimeException("I/O test failed", e);
        }
    }

    /**
     * Test sequential read performance
     */
    public IoTestResult testSequentialRead(int fileSizeMB, int bufferSizeKB) {
        Path testFile = testDirectory.resolve("seq_read_test.dat");
        PerformanceMetrics metrics = new PerformanceMetrics();

        try {
            // Create test file
            createTestFile(testFile, fileSizeMB);

            byte[] buffer = new byte[bufferSizeKB * 1024];
            metrics.start();

            try (FileInputStream fis = new FileInputStream(testFile.toFile());
                 BufferedInputStream bis = new BufferedInputStream(fis, bufferSizeKB * 1024)) {

                int bytesRead;
                while ((bytesRead = bis.read(buffer)) != -1) {
                    long start = System.nanoTime();
                    metrics.recordOperation(System.nanoTime() - start);
                    metrics.recordBytesProcessed(bytesRead);
                }
            }

            metrics.stop();
            Files.deleteIfExists(testFile);
            return new IoTestResult("Sequential Read", metrics.generateReport());

        } catch (IOException e) {
            throw new RuntimeException("I/O test failed", e);
        }
    }

    /**
     * Test random access performance
     */
    public IoTestResult testRandomAccess(int fileSizeMB, int operations) {
        Path testFile = testDirectory.resolve("random_access_test.dat");
        PerformanceMetrics metrics = new PerformanceMetrics();

        try {
            createTestFile(testFile, fileSizeMB);
            long fileSize = Files.size(testFile);

            metrics.start();
            try (RandomAccessFile raf = new RandomAccessFile(testFile.toFile(), "r")) {
                byte[] buffer = new byte[4096];

                for (int i = 0; i < operations; i++) {
                    long position = (long) (random.nextDouble() * (fileSize - buffer.length));
                    long start = System.nanoTime();
                    raf.seek(position);
                    int bytesRead = raf.read(buffer);
                    metrics.recordOperation(System.nanoTime() - start);
                    metrics.recordBytesProcessed(bytesRead);
                }
            }
            metrics.stop();

            Files.deleteIfExists(testFile);
            return new IoTestResult("Random Access", metrics.generateReport());

        } catch (IOException e) {
            throw new RuntimeException("I/O test failed", e);
        }
    }

    /**
     * Test NIO channel performance
     */
    public IoTestResult testNioChannelWrite(int fileSizeMB, int bufferSizeKB) {
        Path testFile = testDirectory.resolve("nio_write_test.dat");
        PerformanceMetrics metrics = new PerformanceMetrics();

        try {
            Files.deleteIfExists(testFile);
            ByteBuffer buffer = ByteBuffer.allocateDirect(bufferSizeKB * 1024);
            byte[] data = new byte[bufferSizeKB * 1024];
            random.nextBytes(data);
            buffer.put(data);

            metrics.start();
            try (FileChannel channel = FileChannel.open(testFile,
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {

                int iterations = (fileSizeMB * 1024) / bufferSizeKB;
                for (int i = 0; i < iterations; i++) {
                    buffer.flip();
                    long start = System.nanoTime();
                    int written = channel.write(buffer);
                    metrics.recordOperation(System.nanoTime() - start);
                    metrics.recordBytesProcessed(written);
                    buffer.clear();
                    buffer.put(data);
                }
            }
            metrics.stop();

            Files.deleteIfExists(testFile);
            return new IoTestResult("NIO Channel Write", metrics.generateReport());

        } catch (IOException e) {
            throw new RuntimeException("I/O test failed", e);
        }
    }

    /**
     * Test concurrent I/O operations
     */
    public IoTestResult testConcurrentIO(int threadCount, int fileSizeMB) {
        PerformanceMetrics metrics = new PerformanceMetrics();
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        metrics.start();

        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            executor.submit(() -> {
                try {
                    Path threadFile = testDirectory.resolve("concurrent_test_" + threadId + ".dat");
                    byte[] buffer = new byte[64 * 1024]; // 64KB buffer
                    random.nextBytes(buffer);

                    try (FileOutputStream fos = new FileOutputStream(threadFile.toFile())) {
                        int iterations = (fileSizeMB * 1024) / 64;
                        for (int j = 0; j < iterations; j++) {
                            long start = System.nanoTime();
                            fos.write(buffer);
                            metrics.recordOperation(System.nanoTime() - start);
                            metrics.recordBytesProcessed(buffer.length);
                        }
                    }

                    Files.deleteIfExists(threadFile);
                } catch (IOException e) {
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
        }

        metrics.stop();
        return new IoTestResult("Concurrent I/O (" + threadCount + " threads)", metrics.generateReport());
    }

    private void createTestFile(Path file, int sizeMB) throws IOException {
        Files.deleteIfExists(file);
        byte[] buffer = new byte[1024 * 1024]; // 1MB buffer
        random.nextBytes(buffer);

        try (FileOutputStream fos = new FileOutputStream(file.toFile())) {
            for (int i = 0; i < sizeMB; i++) {
                fos.write(buffer);
            }
        }
    }

    public static class IoTestResult {
        public final String testName;
        public final PerformanceMetrics.MetricsReport metrics;

        public IoTestResult(String testName, PerformanceMetrics.MetricsReport metrics) {
            this.testName = testName;
            this.metrics = metrics;
        }

        @Override
        public String toString() {
            return String.format("""

                    =====================================
                    I/O Test: %s
                    =====================================
                    %s
                    =====================================
                    """,
                    testName,
                    metrics.toString()
            );
        }
    }
}
