package com.caversoft.log;

import org.openide.util.Lookup;

/**
 * Log class. Instantiate this class in order to use logging.
 *
 * @author <a href="mailto:author15@nmanalyst.invalid">Martin Bezděka</a>
 */
public class Log {

    /**
     * String constant for "Unknown".
     */
    private static final String UNKNOWN = "Unknown";

    /**
     * The main Log service maintaining log messages for all listeners.
     */
    private static LogController logController = Lookup.getDefault().lookup(LogController.class);
    /**
     * Log name.
     */
    private String name = UNKNOWN;
    /**
     * Log text.
     */
    private String logText;
    /**
     * Per log level support.
     */
    private LogLevelSupport lls = new LogLevelSupport();

    /**
     * Creates an instance of Log and stores its module and class name.
     *
     * @param name
     */
    public Log(String name) {
        this.name = name;

        logText = "[" + name + "]";
        if (lls != null) {
            lls.initLevelForLog(name);
        }
    }

    /**
     * A dirty workaround to get fast access to log object.
     */
    public static Log get(Class<?> clazz) {
        return new Log(clazz);
    }

    /**
     * Creates an instance of Log and stores its module and class name.
     *
     * @param clazz
     */
    public Log(Class<?> clazz) {
        this(clazz.getName());
    }

    /**
     * Creates an instance of Log without module and class name.
     */
    public Log() {
        logText = "";
    }

    /**
     * Logs error message. The message is logged always.
     *
     * @param msg message to be logged
     */
    public void error(String msg) {
        log(SeverityLevel.ERROR, msg);
    }

    /**
     * Logs error cause. The message is logged always.
     *
     * @param cause cause
     */
    public void error(Throwable cause) {
        log(SeverityLevel.ERROR, cause);
    }

    /**
     * Logs error message with its cause. The message is logged always.
     *
     * @param msg   message to be logged
     * @param cause cause
     */
    public void error(String msg, Throwable cause) {
        error(msg);
        log(SeverityLevel.ERROR, cause);
    }

    /**
     * Logs warning message. The message is logged only if level is set at most to WARNING.
     *
     * @param msg message to be logged
     */
    public void warn(String msg) {
        log(SeverityLevel.WARN, msg);
    }

    /**
     * Logs warning cause. The message is logged only if level is set at most to WARNING.
     *
     * @param cause cause
     */
    public void warn(Throwable cause) {
        log(SeverityLevel.WARN, cause);
    }

    /**
     * Logs warning message with its cause. The message is logged only if level is set at most to WARNING.
     *
     * @param msg   message to be logged
     * @param cause cause
     */
    public void warn(String msg, Throwable cause) {
        warn(msg);
        log(SeverityLevel.WARN, cause);
    }

    /**
     * Information message.
     *
     * Message is logged only if level is set at most to INFO.
     *
     * @param msg message to be logged
     */
    public void info(String msg) {
        log(SeverityLevel.INFO, msg);
    }

    /**
     * Debug message. For debugging purposes.
     *
     * Message is logged only if level is set at most to WARNING.
     *
     * @param msg message to be logged
     */
    public void debug(String msg) {
        log(SeverityLevel.DEBUG, msg);
    }

    /**
     * Trace message. Mostly for TEMPORARY debugging purposes.
     *
     * Message is logged only if level is set at most to TRACE.
     *
     * @param msg message to be logged
     */
    public void trace(String msg) {
        log(SeverityLevel.TRACE, msg);
    }

    /**
     * Logs message.
     *
     * @param level a severity level to be set
     * @param msg   message to be logged
     */
    public void log(SeverityLevel level, String msg) {
        if (level.index() < lls.getLevel().index()) {
            // log level is disabled per log
            return;
        }
        if (logController == null) {
            // No LogController in the default Lookup. This is NOT reachable in the
            // running application, where the service is always present; it happens
            // outside the platform, e.g. in the standalone JUnit runner, where
            // LogController's constructor throws for want of a platform context and
            // MetaInfServicesLookup drops the service (see build-nma.sh, which
            // documents that trace as expected noise).
            //
            // Before this guard the field was resolved once, statically, and then
            // dereferenced unconditionally, so the first log call anywhere threw an
            // NPE from inside the logger. That made every class which logs on
            // construction or in its methods untestable, which is why NMAController
            // had no unit coverage of its sphere maths. Dropping the message is the
            // correct behaviour when there is nowhere to send it.
            //
            // The lookup is not retried: the field is static and the service cannot
            // appear later in the lifetime that matters here.
            return;
        }
        logController.log(logText, level, msg);
    }

    /**
     * Logs a throwable by logging its message and stack trace.
     *
     * @param level
     * @param cause
     */
    public void log(SeverityLevel level, Throwable cause) {
        if (level.index() < lls.getLevel().index()) {
            // log level is disabled per log
            return;
        }

        // exception header
        StringBuilder sb = new StringBuilder();
        sb.append(cause.getClass().getName());
        if (cause.getMessage() != null) {
            sb.append(": ").append(cause.getMessage());
        }
        log(level, sb.toString());

        // stack trace
        for (StackTraceElement ste : cause.getStackTrace()) {
            log(level, "at " + ste.toString());
        }
    }

}
