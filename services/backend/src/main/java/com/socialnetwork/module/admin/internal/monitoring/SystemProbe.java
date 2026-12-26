package com.socialnetwork.module.admin.internal.monitoring;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.OperatingSystemMXBean;

/** Đọc RAM, CPU, thread, pool kết nối DB, số kết nối WebSocket. Không cần thư viện ngoài. */
@Component
public class SystemProbe {

    private static final long MB = 1024L * 1024L;

    private final ObjectProvider<DataSource> dataSource;
    private final ObjectProvider<SimpUserRegistry> userRegistry;

    public SystemProbe(ObjectProvider<DataSource> dataSource, ObjectProvider<SimpUserRegistry> userRegistry) {
        this.dataSource = dataSource;
        this.userRegistry = userRegistry;
    }

    public SystemSnapshot snapshot() {
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        long heapUsed = mem.getHeapMemoryUsage().getUsed();
        long heapMax = mem.getHeapMemoryUsage().getMax();
        if (heapMax <= 0) {
            heapMax = mem.getHeapMemoryUsage().getCommitted();
        }
        long nonHeap = mem.getNonHeapMemoryUsage().getUsed();
        int threads = ManagementFactory.getThreadMXBean().getThreadCount();

        int active = 0, idle = 0, pending = 0, max = 0;
        HikariPoolMXBean pool = pool();
        if (pool != null) {
            active = pool.getActiveConnections();
            idle = pool.getIdleConnections();
            pending = pool.getThreadsAwaitingConnection();
        }
        HikariDataSource hikari = hikari();
        if (hikari != null) {
            max = hikari.getMaximumPoolSize();
        }

        return new SystemSnapshot(
                (int) (heapUsed / MB), (int) (heapMax / MB), (int) (nonHeap / MB), threads, cpuPercent(),
                active, idle, pending, max, wsSessions(),
                ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
    }

    private float cpuPercent() {
        OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
        if (os instanceof com.sun.management.OperatingSystemMXBean sun) {
            double load = sun.getProcessCpuLoad();
            return load < 0 ? 0f : (float) Math.round(load * 1000) / 10f;
        }
        return 0f;
    }

    private HikariDataSource hikari() {
        DataSource ds = dataSource.getIfAvailable();
        try {
            if (ds != null && ds.isWrapperFor(HikariDataSource.class)) {
                return ds.unwrap(HikariDataSource.class);
            }
        } catch (Exception ignored) {
            // không phải Hikari
        }
        return null;
    }

    private HikariPoolMXBean pool() {
        HikariDataSource h = hikari();
        return h == null ? null : h.getHikariPoolMXBean();
    }

    private int wsSessions() {
        SimpUserRegistry reg = userRegistry.getIfAvailable();
        if (reg == null) {
            return 0;
        }
        int n = 0;
        for (SimpUser u : reg.getUsers()) {
            n += u.getSessions().size();
        }
        return n;
    }
}
