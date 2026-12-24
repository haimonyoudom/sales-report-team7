package edu.itc.salesreport.engine;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;

/**
 * Measures how busy THIS JVM kept the CPUs between start() and now.
 * 1.0 means all logical CPUs were busy all the time.
 */
public final class CpuMeter {
    private static final OperatingSystemMXBean OS = (OperatingSystemMXBean)
            ManagementFactory.getOperatingSystemMXBean();

    private final long cpuStart = OS.getProcessCpuTime();
    private final long wallStart = System.nanoTime();

    public static CpuMeter start() {
        return new CpuMeter();
    }

    /** CPU time used / (elapsed time x number of logical CPUs). */
    public double utilisation() {
        double cpu = OS.getProcessCpuTime() - cpuStart;
        double wall = System.nanoTime() - wallStart;
        return cpu / (wall * OS.getAvailableProcessors());
    }
}
