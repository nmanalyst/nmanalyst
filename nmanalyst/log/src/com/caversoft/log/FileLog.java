package com.caversoft.log;

import com.caversoft.configuration.Configuration;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

/**
 * Log written into a file.
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class FileLog implements LogListener {

    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    /**
     * Stream that writes log messages into a log file.
     */
    private BufferedWriter outWriter = null;

    /**
     * Constructor of FileLog. Creates new file named /log-"time"/ and
     * initialize output stream writer.
     */
    public FileLog() {
        String CAVER_LOG_DIR = ((String) configuration.getParameter("CAVER_HOME_DIR")) + System.getProperty("file.separator") + "log";
        String CAVER_LOG_FILE = CAVER_LOG_DIR + System.getProperty("file.separator") + "log_";
        DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss");
        File dir = new File(CAVER_LOG_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File logFile = new File(CAVER_LOG_FILE + dateFormat.format(new Date()) + ".txt");
        try {
            if (!logFile.exists()) {
                logFile.createNewFile();
            }

            outWriter = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(logFile)));

        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    @Override
    public void messageLogged(String logMessage, SeverityLevel level) {
        try {
            outWriter.write(logMessage);
            outWriter.flush();
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    public void moveLog() {
        try {
            outWriter.flush();
            outWriter.close();
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
        String CAVER_LOG_DIR = ((String) configuration.getParameter("CAVER_HOME_DIR")) + System.getProperty("file.separator") + "log";
        String CAVER_LOG_FILE = CAVER_LOG_DIR + System.getProperty("file.separator") + "log_";
        DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss");
        File dir = new File(CAVER_LOG_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File logFile = new File(CAVER_LOG_FILE + dateFormat.format(new Date()) + ".txt");
        try {
            if (!logFile.exists()) {
                logFile.createNewFile();
            }

            outWriter = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(logFile)));
            LogController logController = Lookup.getDefault().lookup(LogController.class);
            ReportLog l = (ReportLog) logController.getLogListener(ReportLog.class);
            outWriter.write(l.getLog());
            outWriter.flush();

        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }
}
