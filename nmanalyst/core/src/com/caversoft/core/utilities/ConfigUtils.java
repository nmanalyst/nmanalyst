package com.caversoft.core.utilities;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.io.FileUtils;

/**
 * Utility methods for manipulation with system and user
 * {@code application.conf} config files, i.e., {@code nmanalyst.conf}.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ConfigUtils {

    /**
     * The launcher config's file name.
     *
     * <p>MUST equal {@code app.conf} in {@code nbproject/project.properties},
     * which the build derives from {@code branding.token}. The Settings panel
     * reads and writes the heap size through this name; a mismatch is not an
     * error, it is a silent no-op — the file simply is not found.</p>
     */
    public static final String FILENAME = "nmanalyst.conf";
    
    /**
     * Returns the system config.
     * <p>
     * Note: The method generates warning about {@code netbeans.home} property
     * in the log.
     * 
     * @return system config
     */
    public static File getSystemConfig() {
        return new File(PlatformUtils.getInstallDir(), "etc/" + FILENAME);
    }
    
    /**
     * Returns the user config.
     * 
     * @return user config, note config might not exist
     */
    public static File getUserConfig() {
        // might be running in temporary user dir, see project boot
        return new File(PlatformUtils.getDefaultUserDir(), "etc/" + FILENAME);
    }
    
    public static long readMaximumHeapSize() throws IOException {
        File config = getUserConfig();
        if (!config.exists()) {
            config = getSystemConfig();
        }
        
        return readMaximumHeapSize(config);
    }
    
    public static long readMaximumHeapSize(File config) throws IOException {
        String cfg = FileUtils.readFileToString(config, StandardCharsets.US_ASCII);
        Matcher m = getXmxParameter(cfg);
        
        return parseMemorySize(m.group(1));
    }
    
    public static void writeMaximumHeapSize(File config, long value) throws IOException {
        String cfg = FileUtils.readFileToString(config, StandardCharsets.US_ASCII);
        Matcher m = getXmxParameter(cfg);
        
        String pre = cfg.substring(0, m.start(1));
        String post = cfg.substring(m.end(1));

        cfg = pre + toMemorySize(value) + post;
        
        FileUtils.write(config, cfg, StandardCharsets.US_ASCII);
    }
    
    private static Matcher getXmxParameter(String config) {
        Matcher m = Pattern.compile(".*default_options.*=.*Xmx(\\d+[kKmMgG]?)").matcher(config);
        if (!m.find()) {
            throw new IllegalArgumentException("Xmx parameter not found in " + config);
        }
        return m;
    }
    
    public static long parseMemorySize(String size) {
        char unit = Character.toLowerCase(size.charAt(size.length() - 1));
        if (Character.isAlphabetic(unit)
                && unit != 'k' && unit != 'm' && unit != 'g') {
            throw new IllegalArgumentException("unknown unit");
        }
        
        long value;
        if (Character.isAlphabetic(unit)) {
            // parse number without unit
            value = Long.parseLong(size.substring(0, size.length() - 1));
        } else {
            // assume no unit
            value = Long.parseLong(size);
        }
        
        long scale;
        switch (unit) {
            case 'k':
                scale = FileUtils.ONE_KB;
                break;
            case 'm':
                scale = FileUtils.ONE_MB;
                break;
            case 'g':
                scale = FileUtils.ONE_GB;
                break;
            default:
                scale = 1; // uknown, assume one B
        }
        
        return value * scale;
    }
    
    public static String toMemorySize(long value) {
        return value / FileUtils.ONE_MB + "m";
    }
    
}
