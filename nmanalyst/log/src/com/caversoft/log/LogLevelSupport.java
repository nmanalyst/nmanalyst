package com.caversoft.log;

import org.openide.util.Lookup;

/**
 * Provides support for setting severity level of logging per log.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurcik</a>
 */
public class LogLevelSupport {

    private static final SeverityLevel DEFAULT_LEVEL = SeverityLevel.ALL;

    private SeverityLevel level = DEFAULT_LEVEL;

    public SeverityLevel getLevel() {
        return level;
    }

    public void initLevelForLog(String logName) {
        LogController lc = Lookup.getDefault().lookup(LogController.class);
        if (lc != null) {
            // find log by name or package
            String logKey = logName;
            String logLevel = null;
            while (!logKey.isEmpty() && logLevel == null) {
                logLevel = lc.getLogProperties().getProperty("log." + logKey);
                int lastDot = logKey.lastIndexOf('.');
                if (lastDot >= 0) {
                    logKey = logKey.substring(0, lastDot);
                } else {
                    logKey = "";
                }
            }

            // set the level
            if (logLevel != null) {
                try {
                    level = SeverityLevel.valueOf(logLevel);
                } catch (IllegalArgumentException ex) {
                    lc.log("[log: " + getClass().getName() + "]", SeverityLevel.ERROR, "Invalid severity level " + logLevel);
                }
            }
        }
    }

    public void setLevel(SeverityLevel level) {
        this.level = level;
    }

}
