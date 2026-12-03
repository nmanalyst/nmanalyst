package cz.caver.nma;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.After;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * NMAnalyst runs only on Java 8: at start, on any other Java, one message says that it needs Java 8, names the Java
 * found (its version and its folder) and points to READ-ME-FIRST.txt, then the application stops; on Java 8 nothing
 * happens. Only through the check's seams: no test shows a window or stops anything, and each test puts the seams
 * back.
 */
public class JavaCheckTest {

    private final List<String> calls = new ArrayList<>();

    /** Thrown by the test's stop, so that the installer's run ends there. */
    private static final class Stopped extends RuntimeException {

        private static final long serialVersionUID = 1L;
    }

    @After
    public void putTheSeamsBack() {
        JavaCheck.java = JavaCheck.SYSTEM_JAVA;
        JavaCheck.refusal = JavaCheck.DIALOG_THEN_EXIT;
        JavaCheck.exit = JavaCheck.LIFECYCLE_EXIT;
        JavaCheck.afterTheStart = JavaCheck.WHEN_THE_WINDOW_SHOWS;
    }

    /**
     * The check runs in the module's restored(), on the thread that starts the modules and holds the module system's
     * lock; the platform's exit waits for that lock on the screen's thread, so an exit asked for there never ends (the
     * application hung on Java 17 after the message). The stop only hands the exit on, to run once the start is over.
     */
    @Test
    public void theStopLeavesTheExitUntilTheStartIsOver() {
        List<Runnable> afterTheStart = new ArrayList<>();
        JavaCheck.afterTheStart = afterTheStart::add;
        JavaCheck.exit = () -> calls.add("exit");
        JavaCheck.DIALOG_THEN_EXIT.stop();
        assertEquals("no exit while the modules start", new ArrayList<String>(), calls);
        assertEquals("the exit handed on once", 1, afterTheStart.size());
        afterTheStart.get(0).run();
        assertEquals(Arrays.asList("exit"), calls);
    }

    private void runningOn(String spec, String version, String home) {
        JavaCheck.java = new JavaCheck.RunningJava() {
            @Override
            public String specificationVersion() {
                return spec;
            }

            @Override
            public String version() {
                return version;
            }

            @Override
            public String home() {
                return home;
            }
        };
        JavaCheck.refusal = new JavaCheck.Refusal() {
            @Override
            public void tell(String title, String message) {
                calls.add("tell|" + title + "|" + message);
            }

            @Override
            public void stop() {
                calls.add("stop");
            }
        };
    }

    @Test
    public void onJava8NothingHappens() {
        runningOn("1.8", "1.8.0_502", "/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/jre");
        assertTrue(JavaCheck.check());
        assertEquals(new ArrayList<String>(), calls);
    }

    @Test
    public void onJava17OneMessageNamesTheJavaAndItsFolderThenTheApplicationStops() {
        runningOn("17", "17.0.2", "/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home");
        assertFalse(JavaCheck.check());
        assertEquals("the message, then the stop: " + calls, 2, calls.size());
        String[] tell = calls.get(0).split("\\|", 3);
        assertEquals("tell", tell[0]);
        assertEquals("NMAnalyst needs Java 8", tell[1]);
        assertTrue(tell[2], tell[2].contains("needs Java 8"));
        assertTrue(tell[2], tell[2].contains("Java 17.0.2"));
        assertTrue(tell[2], tell[2].contains("/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home"));
        assertTrue(tell[2], tell[2].contains("READ-ME-FIRST.txt"));
        assertEquals("stop", calls.get(1));
    }

    @Test
    public void everyOtherJavaIsRefused() {
        for (String spec : new String[]{"9", "11", "21", "1.7", "", null}) {
            calls.clear();
            runningOn(spec, "x", "/somewhere");
            assertFalse(String.valueOf(spec), JavaCheck.check());
            assertEquals(spec + ": " + calls, 2, calls.size());
            assertEquals("stop", calls.get(1));
        }
    }

    @Test
    public void theModuleChecksTheJavaBeforeAnythingElse() {
        runningOn("17", "17.0.2", "/opt/java/17");
        JavaCheck.refusal = new JavaCheck.Refusal() {
            @Override
            public void tell(String title, String message) {
                calls.add("tell");
            }

            @Override
            public void stop() {
                calls.add("stop");
                throw new Stopped();
            }
        };
        try {
            new Installer().restored();
            fail("the module's start went on past the check: " + calls);
        } catch (Stopped expected) {
            assertEquals(Arrays.asList("tell", "stop"), calls);
        }
    }
}
