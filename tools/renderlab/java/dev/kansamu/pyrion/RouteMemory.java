package dev.kansamu.pyrion;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.management.GarbageCollectionNotificationInfo;
import dev.engine_room.flywheel.lib.memory.FlwMemoryTracker;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.management.BufferPoolMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.management.ListenerNotFoundException;
import javax.management.Notification;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.NVXGPUMemoryInfo;

/** Render-thread samples. Sizes in bytes, GC times in JVM milliseconds, -1 if unavailable. */
final class RouteMemory implements AutoCloseable {
    private static final String HEADER = "seconds,heapUsed,heapCommitted,heapMax,gcCount,gcTimeMs,"
            + "postGcHeapUsed,postGcEndMs,directUsed,mappedUsed,rss,privateBytes,"
            + "flywheelNative,flywheelGpu,nvxDedicated,nvxAvailable\n";

    private final BufferedWriter out;
    private final MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
    private final List<GarbageCollectorMXBean> collectors = ManagementFactory.getGarbageCollectorMXBeans();
    private final List<NotificationEmitter> emitters = new ArrayList<>();
    private final NotificationListener listener = this::onGc;
    private final String[] heapPools = ManagementFactory.getMemoryPoolMXBeans().stream()
            .filter(pool -> pool.getType() == MemoryType.HEAP).map(pool -> pool.getName()).toArray(String[]::new);
    private final BufferPoolMXBean direct = bufferPool("direct");
    private final BufferPoolMXBean mapped = bufferPool("mapped");
    private volatile PostGc lastGc = new PostGc(-1, -1);
    private WindowsCounters windows;
    private long dedicated = -1;
    private boolean flywheel = true;
    private int pendingRows;
    private boolean closed;

    RouteMemory(Path csv) throws IOException {
        if (csv.getParent() != null) Files.createDirectories(csv.getParent());
        out = Files.newBufferedWriter(csv);
        try {
            out.write(HEADER);
            out.flush();
        } catch (IOException failure) {
            try { out.close(); } catch (IOException e) { failure.addSuppressed(e); }
            throw failure;
        }
        try {
            if (Platform.isWindows()) windows = new WindowsCounters();
        } catch (RuntimeException | LinkageError ignored) {
            // JNA or the Windows entry point is unavailable.
        }
        for (var collector : collectors) {
            if (collector instanceof NotificationEmitter emitter) {
                try {
                    emitter.addNotificationListener(listener, null, null);
                    emitters.add(emitter);
                } catch (RuntimeException | LinkageError ignored) {
                    // The standard cumulative counters can still be read.
                }
            }
        }
    }

    private record PostGc(long used, long endMs) {}

    // Includes young collections. This is observed heap occupancy, not a full-GC reachability test.
    private void onGc(Notification event, Object handback) {
        try {
            if (!GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(event.getType())) return;
            var notice = GarbageCollectionNotificationInfo.from((CompositeData) event.getUserData());
            String cause = notice.getGcCause();
            if (cause.startsWith("System.gc") || cause.startsWith("Diagnostic Command")
                    || cause.contains("ForceGarbageCollection") || cause.contains("Heap Inspection")
                    || cause.contains("Heap Dump")) return;
            var info = notice.getGcInfo();
            var after = info.getMemoryUsageAfterGc();
            if (heapPools.length == 0) return;
            long used = 0;
            for (String name : heapPools) {
                var usage = after.get(name);
                if (usage == null) return;
                used += usage.getUsed();
            }
            synchronized (this) {
                if (info.getEndTime() >= lastGc.endMs()) lastGc = new PostGc(used, info.getEndTime());
            }
        } catch (RuntimeException | LinkageError ignored) {
            // Keep the previous complete snapshot if this VM supplies a different payload.
        }
    }

    private static BufferPoolMXBean bufferPool(String name) {
        try {
            for (var pool : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) {
                if (name.equals(pool.getName())) return pool;
            }
        } catch (RuntimeException | LinkageError ignored) {}
        return null;
    }

    private static long used(BufferPoolMXBean pool) {
        try {
            return pool == null ? -1 : pool.getMemoryUsed();
        } catch (RuntimeException | LinkageError ignored) {
            return -1;
        }
    }

    void sample(double seconds) throws IOException {
        if (closed) throw new IOException("RouteMemory is closed");
        var heap = memory.getHeapMemoryUsage();
        long count = collectors.isEmpty() ? -1 : 0;
        long time = count;
        for (var collector : collectors) {
            long n = collector.getCollectionCount();
            long ms = collector.getCollectionTime();
            count = count < 0 || n < 0 ? -1 : count + n;
            time = time < 0 || ms < 0 ? -1 : time + ms;
        }
        PostGc gc = lastGc;
        long rss = -1, privateBytes = -1;
        if (windows != null) {
            try {
                if (windows.read()) {
                    rss = windows.workingSet();
                    privateBytes = windows.privateUsage();
                }
            } catch (RuntimeException | LinkageError ignored) {
                windows.close();
                windows = null;
            }
        }
        long cpu = -1, gpu = -1;
        if (flywheel) {
            try {
                cpu = FlwMemoryTracker.getCpuMemory();
                gpu = FlwMemoryTracker.getGpuMemory();
            } catch (RuntimeException | LinkageError ignored) {
                flywheel = false;
            }
        }
        long total = -1, available = -1;
        try {
            if (GL.getCapabilities().GL_NVX_gpu_memory_info) {
                if (dedicated < 0) {
                    int kib = GL11.glGetInteger(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_DEDICATED_VIDMEM_NVX);
                    if (kib > 0) dedicated = kib * 1024L;
                }
                total = dedicated;
                int kib = GL11.glGetInteger(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_CURRENT_AVAILABLE_VIDMEM_NVX);
                if (kib >= 0) available = kib * 1024L;
            }
        } catch (RuntimeException | LinkageError ignored) {
            // No current GL context. Retry on the next sample.
        }
        out.write(seconds + "," + heap.getUsed() + "," + heap.getCommitted() + "," + heap.getMax()
                + "," + count + "," + time + "," + gc.used() + "," + gc.endMs()
                + "," + used(direct) + "," + used(mapped) + "," + rss + "," + privateBytes
                + "," + cpu + "," + gpu + "," + total + "," + available + "\n");
        if (++pendingRows >= 8) {
            out.flush();
            pendingRows = 0;
        }
    }

    @Override public void close() throws IOException {
        if (closed) return;
        closed = true;
        try {
            for (var emitter : emitters) {
                try {
                    emitter.removeNotificationListener(listener);
                } catch (ListenerNotFoundException | RuntimeException | LinkageError ignored) {}
            }
            emitters.clear();
            if (windows != null) windows.close();
        } finally {
            out.close();
        }
    }

    // PROCESS_MEMORY_COUNTERS_EX has two DWORDs followed by nine SIZE_T fields.
    private static final class WindowsCounters {
        private static final int WORD = Native.SIZE_T_SIZE;
        private static final int SIZE = 8 + 9 * WORD;
        private final Function query = Function.getFunction("kernel32", "K32GetProcessMemoryInfo",
                Function.ALT_CONVENTION);
        private final Memory data = new Memory(SIZE);
        // GetCurrentProcess() pseudo-handle, valid for the life of this process.
        private final Object[] args = {Pointer.createConstant(-1L), data, SIZE};

        boolean read() {
            data.setInt(0, SIZE);
            return query.invokeInt(args) != 0;
        }

        private long sizeAt(int index) {
            int offset = 8 + index * WORD;
            return WORD == 8 ? data.getLong(offset) : Integer.toUnsignedLong(data.getInt(offset));
        }

        long workingSet() { return sizeAt(1); }
        long privateUsage() { return sizeAt(8); }
        void close() { data.close(); }
    }
}
