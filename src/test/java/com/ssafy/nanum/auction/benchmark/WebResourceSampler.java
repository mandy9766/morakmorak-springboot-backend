package com.ssafy.nanum.auction.benchmark;

import com.sun.management.OperatingSystemMXBean;
import com.zaxxer.hikari.HikariDataSource;
import java.io.BufferedWriter;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Server-JVM-only samples; the HTTP load generator runs in another process. */
final class WebResourceSampler implements AutoCloseable {
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final BufferedWriter writer;
    private volatile Throwable failure;

    WebResourceSampler(Path file, HikariDataSource pool, Supplier<String> phase) throws Exception {
        writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
        writer.write("at,phase,processCpuPercent,hostCpuPercent,processCpuTimeNs,heapUsedBytes,heapCommittedBytes,heapMaxBytes,nonHeapUsedBytes,hostFreeMemoryBytes,hostTotalMemoryBytes,liveThreads,daemonThreads,peakThreads,gcCount,gcTimeMs,hikariActive,hikariIdle,hikariPending\n");
        var operatingSystem = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        var memory = ManagementFactory.getMemoryMXBean();
        var threads = ManagementFactory.getThreadMXBean();
        scheduler.scheduleAtFixedRate(() -> {
            try {
                var heap = memory.getHeapMemoryUsage();
                var hikari = pool.getHikariPoolMXBean();
                long gcCount = ManagementFactory.getGarbageCollectorMXBeans().stream()
                    .mapToLong(g -> Math.max(0, g.getCollectionCount())).sum();
                long gcTime = ManagementFactory.getGarbageCollectorMXBeans().stream()
                    .mapToLong(g -> Math.max(0, g.getCollectionTime())).sum();
                writer.write(String.format(Locale.ROOT,
                    "%s,%s,%.4f,%.4f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
                    Instant.now(), phase.get(), operatingSystem.getProcessCpuLoad() * 100,
                    operatingSystem.getCpuLoad() * 100, operatingSystem.getProcessCpuTime(),
                    heap.getUsed(), heap.getCommitted(), heap.getMax(), memory.getNonHeapMemoryUsage().getUsed(),
                    operatingSystem.getFreeMemorySize(), operatingSystem.getTotalMemorySize(),
                    threads.getThreadCount(), threads.getDaemonThreadCount(), threads.getPeakThreadCount(),
                    gcCount, gcTime, hikari.getActiveConnections(), hikari.getIdleConnections(),
                    hikari.getThreadsAwaitingConnection()));
                writer.flush();
            } catch (Throwable error) {
                failure = error;
            }
        }, 0, 1, TimeUnit.SECONDS);
    }

    @Override
    public void close() throws Exception {
        scheduler.shutdown();
        if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) scheduler.shutdownNow();
        writer.close();
        if (failure != null) throw new IllegalStateException("JVM sampling failed", failure);
    }
}
