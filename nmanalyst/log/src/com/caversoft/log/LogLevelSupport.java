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
            // find log by name or package. A -D system property overrides the log.properties value,
            // so logging can be toggled at launch (e.g. -Dlog.cz.caver.nma=ALL in caver_analyst.conf)
            // without rebuilding the application.
            String logKey = logName;
            String logLevel = null;
            while (!logKey.isEmpty() && logLevel == null) {
                String key = "log." + logKey;
                logLevel = System.getProperty(key);
                if (logLevel == null) {
                    logLevel = lc.getLogProperties().getProperty(key);
                }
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
