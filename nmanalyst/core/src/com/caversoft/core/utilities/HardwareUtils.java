package com.caversoft.core.utilities;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;

/**
 * Provides very limited hardware utility methods. More proper providers are:
 * <ul>
 *   <li>OSHI - <a href="https://github.com/oshi/oshi">https://github.com/oshi/oshi</a></li>
 *   <li>jHardware - <a href="https://github.com/profesorfalken/jHardware">https://github.com/profesorfalken/jHardware</a></li>
 * </ul>
 * but they are not tiny and they have dependencies.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class HardwareUtils {
    
    /**
     * Returns total system memory in bytes (B), as the Java virtual machine
     * reports it ({@code com.sun.management.OperatingSystemMXBean}), on every
     * operating system.
     *
     * @return total system memory (RAM)
     *
     * @throws IOException when the Java virtual machine does not report it
     */
    public static long getTotalMemory() throws IOException {
        OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
        if (os instanceof com.sun.management.OperatingSystemMXBean) {
            long total = ((com.sun.management.OperatingSystemMXBean) os).getTotalPhysicalMemorySize();
            if (total > 0) {
                return total;
            }
        }
        throw new IOException("The Java virtual machine does not report the total physical memory");
    }

}
