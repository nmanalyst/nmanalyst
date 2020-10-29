package com.caversoft.log;

import com.caversoft.configuration.Configuration;
import java.io.IOException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.prefs.Preferences;
import org.apache.commons.io.FileUtils;
import org.openide.modules.Places;
import org.openide.util.Lookup;
import org.openide.util.NbPreferences;
import org.openide.util.lookup.ServiceProvider;

/**
 * Class responsible for creating and managing application logs.
 *
 * @author <a href="mailto:author15@nmanalyst.invalid">Martin Bezděka</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = LogController.class)
public class LogController {

    /**
     * String constant for severity level.
     */
    private static final String SEVERITY_LEVEL = "level";
    
    /**
     * Registered listeners for log events.
     */
    private List<LogListener> listeners;
    /**
     * Current root severity level.
     */
    private SeverityLevel level = SeverityLevel.ALL;
    /**
     * Time format used in log messages.
     */
    private DateFormat dateFormat = new SimpleDateFormat("HH:mm:ss");
    /**
     * Date when the log service was instantiated.
     */
    private Date date = new Date();
    /**
     * String buffer to gather log data before listeners are ready to receive
     * messages.
     */
    private StringBuilder buffer = new StringBuilder();
    /**
     * Buffer flag.
     */
    private boolean bufferEnabled = true;
    /**
     * Configuration.
     */
    private Configuration configuration;
    /**
     * Logging properties. Currently per log severity levels.
     */
    private Properties logProperties;

    /**
     * Log constructor. Sets severity level used in previous session and
     * initializes logging to file.
     */
    public LogController() {
        configuration = Lookup.getDefault().lookup(Configuration.class);
        listeners = new ArrayList<>();
        
        // restore level from preferences
        Preferences pref = NbPreferences.forModule(LogController.class);
        level = SeverityLevel.values()[pref.getInt(SEVERITY_LEVEL, SeverityLevel.ALL.index())];
        
        init();
    }

    /**
     * Initialization of FileLog.
     */
    private void init() {
        // log basic info
        buffer.append(getCaverInfo());
        // add log listeners
        addLogListener(new FileLog());
        addLogListener(new ReportLog());
    }

    public Properties getLogProperties() {
        if (logProperties == null) {
            // load log (package) levels from properties
            logProperties = new Properties();
            try {
                logProperties.load(LogController.class.getResourceAsStream("/resources/log.properties"));
            } catch (IOException ex) {
                // never happens
            }
        }
        return logProperties;
    }
    
    /**
     * Base log message. Formats input strings and sends the result to all
     * listeners.
     *
     * @param source source component
     * @param level a severity level to be set
     * @param msg message to be logged
     */
    public void log(String source, SeverityLevel level, String msg) {
        if (level.index() >= this.level.index()) {
            StringBuilder sb = new StringBuilder("[");
            sb.append(dateFormat.format(System.currentTimeMillis())).append("][").append(level).append("]");
            sb.append(source);
            sb.append(": ").append(msg).append("\n");

            synchronized (this) {
                fireMessageLogged(sb.toString(), level);
                if (bufferEnabled) {
                    buffer.append(sb.toString());
                }
            }
        }
    }

    /**
     * Sets what kind of messages will be logged. If a specific level is set,
     * then all messages with current or higher level will be logged. Priority
     * order: ALL -> TRACE -> DEBUG -> INFO -> WARN -> ERROR -> OFF.
     *
     * Example: OFF means no logging. ALL means that every message will be
     * logged. INFO means that info messages and every message with higher level
     * will be logged (WARNING, ERROR).
     *
     * @param level a severity level to be set
     */
    public void setLevel(SeverityLevel level) {
        this.level = level;
        // update preferences
        Preferences pref = NbPreferences.forModule(LogController.class);
        pref.putInt(SEVERITY_LEVEL, level.index());
    }

    public SeverityLevel getLevel() {
        return level;
    }

    /**
     * Adds a log event listener to the collection of listeners.
     *
     * @param eventListener given log event listener to be added
     */
    public void addLogListener(LogListener eventListener) {
        eventListener.messageLogged(buffer.toString(), SeverityLevel.ALL);
        listeners.add(eventListener);
    }

    /**
     * Returns log event listener of type t.
     *
     * @param t Class type of the LogListener to be returned
     * @return instance of LogListener of type t
     */
    public LogListener getLogListener(Class<?> t) {
        for (LogListener l: listeners) {
            if (l.getClass() == t) {
                return l;
            }
        }
        return null; 
    }

    /**
     * Sends a log message to all registered listeners.
     *
     * @param msg
     */
    private void fireMessageLogged(String msg, SeverityLevel level) {
        for (LogListener l : listeners) {
            l.messageLogged(msg, level);
        }
    }

    /**
     * Sets whether buffer is used.
     *
     * @param bufferEnabled set to true to use buffer, false otherwise
     */
    public void setUseBuffer(boolean bufferEnabled) {
        this.bufferEnabled = bufferEnabled;
    }

    /**
     * Returns text info about current caver run.
     *
     * @return a string containing info about current caver run including time
     */
    private String getCaverInfo() {
        StringBuilder result = new StringBuilder();
        DateFormat logSessionFormat = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss");
        long memory = Runtime.getRuntime().maxMemory();
        result.append("----------------------------------------------------\n");
        result.append("Log session:    ").append(logSessionFormat.format(date)).append("\n");
        result.append("Severity level: ").append(level).append("\n");
        result.append("Version:        ").append(System.getProperty("app.version")).append("\n");
        result.append("User dir:       ").append(Places.getUserDirectory().getAbsolutePath()).append("\n");
        result.append("CAVER home dir: ").append(configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR)).append("\n");
        result.append("System:         ").append(System.getProperty("os.name")).append(" ")
                .append(System.getProperty("os.version")).append("\n");
        result.append("Java version:   ").append(System.getProperty("java.version")).append("\n");
        result.append("Architecture:   ").append(System.getProperty("os.arch")).append("\n");
        result.append("Processors:     ").append(Runtime.getRuntime().availableProcessors()).append("\n");
        result.append("Memory:         ").append(memory < Long.MAX_VALUE
                ? String.format("%d MB", memory / FileUtils.ONE_MB) : "unlimited").append("\n");
        result.append("----------------------------------------------------\n");
        return result.toString();
    }
    
}
