package com.caversoft.core.utilities;

import java.util.Arrays;

/**
 * Common place for debugging utilities such as access to the
 * {@code caver_analyst.debug} property.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class DebugUtils {
    
    public static final String DEBUG_PROPERTY = "caver_analyst.debug";
    
    /**
     * Returns whether debug is enabled. The debug is enabled when the property
     * {@code caver_analyst.debug} is set.
     * 
     * @return {@true} if debug is enable, {@code false} otherwise
     */
    public static boolean isDebugEnabled() {
        return System.getProperty("caver_analyst.debug") != null;
    }
    
    public static StackTraceElement getCaller() {
        // skip us (getCaller)
        return getCaller(1);
    }
    
    public static StackTraceElement getCaller(int index) {
        StackTraceElement[] callers = getCallers();
        if (index >= callers.length - 1) {
            // fail-safe, return root caller
            return callers[callers.length - 1];
        }
        // skip us (getCaller)
        return callers[index + 1];
    }
    
    public static StackTraceElement[] getCallers() {
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
        // skip Thread.getStackTrace and us (getCallers)
        return Arrays.copyOfRange(stackTrace, 2, stackTrace.length);
    }
    
}
