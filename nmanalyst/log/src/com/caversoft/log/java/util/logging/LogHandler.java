package com.caversoft.log.java.util.logging;

import com.caversoft.log.LogController;
import com.caversoft.log.SeverityLevel;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.SimpleFormatter;
import org.openide.util.Lookup;

/**
 * Custom {@link Handler} implementation which forwards {@link LogRecord}-s from
 * {@code java.util.logging} framework to {@link LogController}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class LogHandler extends Handler {

    /**
     * {@link SeverityLevel}-s mapped by {@link Level}-s.
     */
    private static final Map<Level, SeverityLevel> LEVELS = new HashMap<>();
    /**
     * Log controller.
     */
    private LogController lc = Lookup.getDefault().lookup(LogController.class);;
    /**
     * Log message formatter.
     */
    private SimpleFormatter formatter = new SimpleFormatter();
    
    static {
        LEVELS.put(Level.OFF, SeverityLevel.OFF);
        LEVELS.put(Level.SEVERE, SeverityLevel.ERROR);
        LEVELS.put(Level.WARNING, SeverityLevel.WARN);
        LEVELS.put(Level.INFO, SeverityLevel.INFO);
        LEVELS.put(Level.CONFIG, SeverityLevel.DEBUG);
        LEVELS.put(Level.FINE, SeverityLevel.TRACE);
        LEVELS.put(Level.FINER, SeverityLevel.TRACE);
        LEVELS.put(Level.FINEST, SeverityLevel.TRACE);
        LEVELS.put(Level.ALL, SeverityLevel.ALL);
    }
    
    @Override
    public void publish(LogRecord record) {
        if (lc == null) {
            // No LogController in the default Lookup, so there is nowhere to
            // forward this record. Same situation as the guard in Log.log: not
            // reachable in the running application, only outside the platform
            // (the standalone JUnit runner), where LogController cannot be
            // constructed. Dropping the record beats throwing out of a Handler,
            // which surfaces as an NPE inside whatever happened to log.
            return;
        }
        String className = record.getSourceClassName();
        if (className != null &&
                (className.startsWith("org.openide") || className.startsWith("org.netbeans"))) {
            // exclude NetBeans RCP messages
            return;
        }

        String loggerName = record.getLoggerName() != null
                ? record.getLoggerName() : "Unknown";
        
        String source = String.format("[%s]", loggerName);
        SeverityLevel level = LEVELS.get(record.getLevel());
        String message = formatter.formatMessage(record);
        
        // log message
        if (message != null && !message.isEmpty()) {
            lc.log(source, level, message);
        }
        
        // log exception
        Throwable thrown = record.getThrown();
        if (thrown != null) {
            lc.log(source, level, thrown.toString());
            lc.log(source, level, "[Thread]");
            lc.log(source, level, getThreadName(record.getThreadID()));
            lc.log(source, level, "[Stack Trace]");

            StringWriter sw = new StringWriter();
            try (PrintWriter pw = new PrintWriter(sw)) {
                thrown.printStackTrace(pw);
            }
            
            Arrays.stream(sw.toString().split("\n"))
                    .forEach(l -> lc.log(source, level, l.trim()));
        }
    }

    private String getThreadName(long id) {
        ThreadMXBean tmxb = ManagementFactory.getThreadMXBean();
        try {
            return tmxb.getThreadInfo(id).getThreadName();
        } catch (SecurityException ex) {
            return "unknown";
        }
    }
    
    @Override
    public void flush() {
        // nothing
    }

    @Override
    public void close() throws SecurityException {
        // nothing
    }
    
}
