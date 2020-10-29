package com.caversoft.core.utilities;

import java.util.Locale;

/**
 * JVM utility methods.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class JVMUtils {
    
    /**
     * Determines whether the current Java is 64-bit. The code was taken from
     * {@ocde nbi/engine/src/org/netbeans/installer/utils/SystemUtils.java}.
     * 
     * @return whether current Java is 64-bit
     */
    public static boolean isCurrentJava64Bit() {
        String osArch = System.getProperty("os.arch");
        return "64".equals(System.getProperty("sun.arch.data.model")) ||
                "64".equals(System.getProperty("com.ibm.vm.bitmode")) || //IBM`s JDK
                osArch.equals("ia64") ||        //Windows/Linux/? on Intel Itanium
                osArch.toLowerCase(Locale.ENGLISH).equals("ia64w") ||  //HP-UX on Intel Itanium
                osArch.equals("PA_RISC2.0W") || //HP-UX on PA-RISC 2.0
                osArch.equals("amd64") ||
                osArch.equals("sparcv9") ||
                osArch.equals("x86_64") ||
                osArch.equals("ppc64");
    }
    
}
