package org.slf4j.impl;

import com.caversoft.log.LogController;
import com.caversoft.log.LogLevelSupport;
import com.caversoft.log.SeverityLevel;
import org.openide.util.Lookup;
import org.slf4j.helpers.FormattingTuple;
import org.slf4j.helpers.MarkerIgnoringBase;
import org.slf4j.helpers.MessageFormatter;

/**
 * Implementation of SLF4J logger which logs to application logs using
 * {@link LogController}.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class LogLogger extends MarkerIgnoringBase {
    
    /**
     * Delegate Log service.
     */
    private final LogController lc = Lookup.getDefault().lookup(LogController.class);
    /**
     * Per log level support.
     */
    private LogLevelSupport lls = new LogLevelSupport();

    public LogLogger(String name) {
        this.name = new StringBuilder("[").append(name).append("]").toString();
        lls.initLevelForLog(name);
    }
    
    @Override
    public boolean isTraceEnabled() {
        return isLevelEnabled(SeverityLevel.TRACE);
    }

    @Override
    public void trace(String msg) {
        if (!isLevelEnabled(SeverityLevel.TRACE)) {
            return;
        }
        log(SeverityLevel.TRACE, msg, null);
    }

    @Override
    public void trace(String format, Object param) {
        formatAndLog(SeverityLevel.TRACE, format, param, null);
    }

    @Override
    public void trace(String format, Object param1, Object param2) {
        formatAndLog(SeverityLevel.TRACE, format, param1, param2);
    }

    @Override
    public void trace(String msg, Object... params) {
        formatAndLog(SeverityLevel.TRACE, msg, params);
    }

    @Override
    public void trace(String msg, Throwable t) {
        if (!isLevelEnabled(SeverityLevel.TRACE)) {
            return;
        }
        log(SeverityLevel.TRACE, msg, t);
    }

    @Override
    public boolean isDebugEnabled() {
        return isLevelEnabled(SeverityLevel.DEBUG);
    }

    @Override
    public void debug(String msg) {
        if (!isLevelEnabled(SeverityLevel.DEBUG)) {
            return;
        }
        log(SeverityLevel.DEBUG, msg, null);
    }

    @Override
    public void debug(String format, Object param) {
        formatAndLog(SeverityLevel.DEBUG, format, param, null);
    }

    @Override
    public void debug(String format, Object param1, Object param2) {
        formatAndLog(SeverityLevel.DEBUG, format, param1, param2);
    }

    @Override
    public void debug(String format, Object... params) {
        formatAndLog(SeverityLevel.DEBUG, format, params);
    }

    @Override
    public void debug(String msg, Throwable t) {
        if (!isLevelEnabled(SeverityLevel.DEBUG)) {
            return;
        }
        log(SeverityLevel.DEBUG, msg, t);
    }

    @Override
    public boolean isInfoEnabled() {
        return isLevelEnabled(SeverityLevel.INFO);
    }

    @Override
    public void info(String msg) {
        if (!isLevelEnabled(SeverityLevel.INFO)) {
            return;
        }
        log(SeverityLevel.INFO, msg, null);
    }

    @Override
    public void info(String format, Object param) {
        formatAndLog(SeverityLevel.INFO, format, param);
    }

    @Override
    public void info(String format, Object param1, Object param2) {
        formatAndLog(SeverityLevel.INFO, format, param1, param2);
    }

    @Override
    public void info(String format, Object... params) {
        formatAndLog(SeverityLevel.INFO, format, params);
    }

    @Override
    public void info(String msg, Throwable t) {
        if (!isLevelEnabled(SeverityLevel.INFO)) {
            return;
        }
        log(SeverityLevel.INFO, msg, t);
    }

    @Override
    public boolean isWarnEnabled() {
        return isLevelEnabled(SeverityLevel.WARN);
    }

    @Override
    public void warn(String msg) {
        if (!isLevelEnabled(SeverityLevel.WARN)) {
            return;
        }
        log(SeverityLevel.WARN, msg, null);
    }

    @Override
    public void warn(String format, Object param) {
        formatAndLog(SeverityLevel.WARN, format, param);
    }

    @Override
    public void warn(String format, Object... params) {
        formatAndLog(SeverityLevel.WARN, format, params);
    }

    @Override
    public void warn(String format, Object param1, Object param2) {
        formatAndLog(SeverityLevel.WARN, format, param1, param2);
    }

    @Override
    public void warn(String msg, Throwable t) {
        if (!isLevelEnabled(SeverityLevel.WARN)) {
            return;
        }
        log(SeverityLevel.WARN, msg, t);
    }

    @Override
    public boolean isErrorEnabled() {
        return isLevelEnabled(SeverityLevel.ERROR);
    }

    @Override
    public void error(String msg) {
        if (!isLevelEnabled(SeverityLevel.ERROR)) {
            return;
        }
        log(SeverityLevel.ERROR, msg, null);
    }

    @Override
    public void error(String format, Object param) {
        formatAndLog(SeverityLevel.ERROR, format, param, null);
    }

    @Override
    public void error(String format, Object param1, Object param2) {
        formatAndLog(SeverityLevel.ERROR, format, param1, param2);
    }

    @Override
    public void error(String format, Object... params) {
        formatAndLog(SeverityLevel.ERROR, format, params);
    }

    @Override
    public void error(String msg, Throwable t) {
        if (!isLevelEnabled(SeverityLevel.ERROR)) {
            return;
        }
        log(SeverityLevel.ERROR, msg, t);
    }
    
    /**
     * For formatted messages, first substitute arguments and then log.
     *
     * @param level
     * @param format
     * @param arg1
     * @param arg2
     */
    private void formatAndLog(SeverityLevel level, String format, Object arg1,
            Object arg2) {
        if (!isLevelEnabled(level)) {
            return;
        }
        FormattingTuple tp = MessageFormatter.format(format, arg1, arg2);
        log(level, tp.getMessage(), tp.getThrowable());
    }

    /**
     * For formatted messages, first substitute arguments and then log.
     *
     * @param level
     * @param format
     * @param arguments a list of 3 ore more arguments
     */
    private void formatAndLog(SeverityLevel level, String format, Object... arguments) {
        if (!isLevelEnabled(level)) {
            return;
        }
        FormattingTuple tp = MessageFormatter.arrayFormat(format, arguments);
        log(level, tp.getMessage(), tp.getThrowable());
    }

    private void log(SeverityLevel level, String message, Throwable throwable) {
        StringBuilder msg = new StringBuilder(message);
        if (throwable != null) {
            msg.append(". ");
            msg.append(throwable.getMessage());
            msg.append("\n");
            for (StackTraceElement ste : throwable.getStackTrace()) {
                msg.append(ste);
                msg.append("\n");
            }
        }
        
        lc.log(name, level, msg.toString());
    }
    
    private boolean isLevelEnabled(SeverityLevel level) {
        return level.index() >= lls.getLevel().index()
                && level.index() >= lc.getLevel().index();
    }
    
}
