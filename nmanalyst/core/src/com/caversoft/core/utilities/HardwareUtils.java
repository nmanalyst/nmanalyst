package com.caversoft.core.utilities;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.openide.util.Utilities;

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
     * Returns total system memory in bytes (B). The method employs
     * {@code wmic.exe} on Windows and {@code /proc/meminfo} on *nixes.
     * 
     * @return total system memory (RAM)
     * 
     * @throws IOException when native execution fails
     * @throws NumberFormatException when output parsing fails
     */
    public static long getTotalMemory() throws IOException {
        if (Utilities.isWindows()) {
            return getTotalMemoryWin();
        } else { // Unix or Mac
            return getTotalMemoryUnix();
        }
    }
    
    private static long getTotalMemoryUnix() throws IOException {
        Process p = new ProcessBuilder("awk",  "/MemTotal/ {print $2}", "/proc/meminfo")
                .start();
        
        String out = IOUtils.toString(p.getInputStream(), StandardCharsets.US_ASCII);
        
        return Long.parseLong(out.trim()) * FileUtils.ONE_KB;
    }
    
    private static long getTotalMemoryWin() throws IOException {
        Process p = new ProcessBuilder("Wmic.exe", "computersystem", "get", "TotalPhysicalMemory")
                    .start();
            
        String out = IOUtils.toString(p.getInputStream(), StandardCharsets.US_ASCII);
        
        Matcher m = Pattern.compile("\\d+").matcher(out);
        if (m.find()) {
            return Long.parseLong(m.group());
        } else {
            throw new NumberFormatException(out + " does not contain number");
        }
    }
    
}
