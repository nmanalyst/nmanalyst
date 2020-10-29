package com.caversoft.log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;

/**
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @date $Id$
 */
public class ConsoleRedirecter implements Runnable {

    private BufferedReader reader;
    private SeverityLevel level;
    private static final Log log = new Log();

    private ConsoleRedirecter(SeverityLevel level, PipedOutputStream out) {
        this.level = level;
        try {
            PipedInputStream in = new PipedInputStream(out);
            reader = new BufferedReader(new InputStreamReader(in));
        } catch (IOException ex) {
        }
    }

    @Override
    public void run() {
        String line;
        try {
            while ((line = reader.readLine()) != null) {
                log.log(level, line);
            }
        } catch (IOException ex) {
            //log.error(ex.getMessage());
            if (level.equals(SeverityLevel.DEBUG)) {
                //log.debug("Recreating pipe for DEBUG output...");
                redirectOut();
            } else {
                //log.debug("Recreating pipe for ERROR output...");
                redirectErr();
            }
        }

        //log.info("Thread ended - " + level);
    }

    public static void redirectOutput() {
        ConsoleRedirecter.redirectOut();
        ConsoleRedirecter.redirectErr();
    }

    public static void redirectOut() {
        PipedOutputStream debugOut = new PipedOutputStream();
        System.setOut(new PrintStream(debugOut, true));

        ConsoleRedirecter console = new ConsoleRedirecter(SeverityLevel.DEBUG, debugOut);
        new Thread(console).start();
    }

    public static void redirectErr() {
        PipedOutputStream errorOut = new PipedOutputStream();
        System.setErr(new PrintStream(errorOut, true));

        ConsoleRedirecter console = new ConsoleRedirecter(SeverityLevel.ERROR, errorOut);
        new Thread(console).start();
    }
}
