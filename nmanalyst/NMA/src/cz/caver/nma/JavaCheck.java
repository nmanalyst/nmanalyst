package cz.caver.nma;

import java.awt.GraphicsEnvironment;
import java.lang.reflect.InvocationTargetException;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import org.openide.LifecycleManager;

/**
 * NMAnalyst runs only on Java 8: the NetBeans 12.4 platform it is built on needs reflection that Java 9 and later
 * refuse, and on them the application opens an empty window and says nothing. At start, on any other Java, one message
 * says that NMAnalyst needs Java 8, names the Java found (its version and its folder) and points to READ-ME-FIRST.txt;
 * then the application stops. On Java 8 nothing happens. The running Java and what the check does on another one are
 * seams, so that a test never shows a window or stops anything.
 */
final class JavaCheck {

    /** The running Java, as the check reads it. */
    interface RunningJava {

        /** java.specification.version: "1.8" on Java 8. */
        String specificationVersion();

        /** java.version, for the message. */
        String version();

        /** java.home, the Java's folder, for the message. */
        String home();
    }

    /** What the check does on another Java: show the message, then stop the application. */
    interface Refusal {

        void tell(String title, String message);

        void stop();
    }

    static final RunningJava SYSTEM_JAVA = new RunningJava() {
        @Override
        public String specificationVersion() {
            return System.getProperty("java.specification.version");
        }

        @Override
        public String version() {
            return System.getProperty("java.version");
        }

        @Override
        public String home() {
            return System.getProperty("java.home");
        }
    };

    /** The message in a dialog (and on the error stream, which the platform's log keeps), then the application's exit. */
    static final Refusal DIALOG_THEN_EXIT = new Refusal() {
        @Override
        public void tell(String title, String message) {
            System.err.println(title + ": " + message.replace('\n', ' '));
            if (GraphicsEnvironment.isHeadless()) {
                return;
            }
            Runnable show = () -> JOptionPane.showMessageDialog(null, message, title, JOptionPane.ERROR_MESSAGE);
            if (SwingUtilities.isEventDispatchThread()) {
                show.run();
                return;
            }
            try {
                SwingUtilities.invokeAndWait(show);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (InvocationTargetException e) {
                System.err.println(title + ": the message could not be shown: " + e.getCause());
            }
        }

        @Override
        public void stop() {
            LifecycleManager.getDefault().exit(1);
        }
    };

    static volatile RunningJava java = SYSTEM_JAVA;
    static volatile Refusal refusal = DIALOG_THEN_EXIT;

    static final String TITLE = "NMAnalyst needs Java 8";

    private JavaCheck() {
    }

    /** True on Java 8, where nothing happens; on any other Java, the message, then the stop, and false. */
    static boolean check() {
        RunningJava running = java;
        if ("1.8".equals(running.specificationVersion())) {
            return true;
        }
        Refusal r = refusal;
        r.tell(TITLE, message(running));
        r.stop();
        return false;
    }

    /** The message: that NMAnalyst needs Java 8, the Java found with its folder, and where to read more. */
    static String message(RunningJava running) {
        return "NMAnalyst needs Java 8 and cannot run on the Java it was started with:\n"
                + "    Java " + running.version() + "\n"
                + "    in " + running.home() + "\n\n"
                + "READ-ME-FIRST.txt, next to the application, says how to install Java 8\n"
                + "and how to point NMAnalyst to it.";
    }
}
