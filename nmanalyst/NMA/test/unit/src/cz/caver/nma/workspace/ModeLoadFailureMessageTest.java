package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/**
 * When a structure's normal modes fail to load, the user is told once, at the load's end, through the platform's
 * dialog displayer: one message naming each such structure, its file and the reason, and saying that the structure is
 * open without normal modes. The failure's stack is logged once, and not as a SEVERE record of the platform's reporter
 * ("The asynchronous task failed", which the platform shows as its "Unexpected Error" dialog). A load in which nothing
 * fails shows no message.
 *
 * <p>Two structures' mode files loaded at once as in ModeLoadsAtOnceTest, with its hold on the controller's map of
 * mode files: one file real, the other not a file of normal modes.</p>
 */
public class ModeLoadFailureMessageTest {

    /** Records the messages the application asks to show, and shows none. */
    public static final class RecordingDialogs extends DialogDisplayer {

        static final List<String> MESSAGES = new CopyOnWriteArrayList<>();

        @Override
        public Object notify(NotifyDescriptor descriptor) {
            MESSAGES.add(String.valueOf(descriptor.getMessage()));
            return NotifyDescriptor.OK_OPTION;
        }

        @Override
        public java.awt.Dialog createDialog(DialogDescriptor descriptor) {
            throw new UnsupportedOperationException("no dialog in this test");
        }
    }

    static final List<LogRecord> SEVERE = new CopyOnWriteArrayList<>();
    static final Handler RECORDS = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getLevel().intValue() >= Level.SEVERE.intValue()) {
                SEVERE.add(r);
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    /** The head line of a logged stack: the exception's class name, maybe its message. */
    private static final Pattern STACK_HEAD = Pattern.compile("^[A-Z]+\\|[A-Za-z_$][\\w$]*(\\.[\\w$]+)+(Exception|Error)(: .*)?$");

    private static Map<Map.Entry<Integer, File>, Structure> controllersOwn;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(RecordingDialogs.class);
        Logger.getLogger("").addHandler(RECORDS);
        controllersOwn = NetworkFixture.nma.getActiveModeFileStructMap();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (controllersOwn != null) {
            NetworkFixture.nma.setActiveModeFileStructMap(controllersOwn);
        }
        Logger.getLogger("").removeHandler(RECORDS);
        NetworkFixture.uninstall();
    }

    @Test
    public void aLoadInWhichOneStructuresModesFailShowsOneMessageNamingIt() throws Exception {
        File fx = ModeLoadsAtOnceTest.written("fails_x", "A");
        File bad = new File(RoundTrip.folder("mode_load_failure"), "fails_y_nma.dat");
        Files.write(bad.toPath(), "this is not a file of normal modes\n".getBytes(StandardCharsets.US_ASCII));
        Seen seen = twoLoadsAtOnce("fails_x", fx, "fails_y", bad);

        assertNotNull("the other structure's modes did not load " + seen, seen.got[0]);
        assertNull("the failed structure got modes " + seen, seen.got[1]);
        assertTrue("no message at the load's end " + seen, ModalDriver.waitUntil(() -> !RecordingDialogs.MESSAGES.isEmpty()));
        settle();
        System.out.println("MODELOADMESSAGE|" + RecordingDialogs.MESSAGES);
        assertEquals("not one message " + seen + ": " + RecordingDialogs.MESSAGES, 1, RecordingDialogs.MESSAGES.size());
        String message = RecordingDialogs.MESSAGES.get(0);
        assertTrue("the message does not name the structure: " + message, message.contains("fails_y"));
        assertTrue("the message names the other structure: " + message, !message.contains("fails_x"));
        assertTrue("the message does not name the file: " + message, message.contains(bad.getAbsolutePath()));
        assertTrue("the message gives no reason after the file: " + message,
                Pattern.compile(Pattern.quote(bad.getAbsolutePath()) + ": \\S").matcher(message).find());
        assertTrue("the message does not say the structure is open without normal modes: " + message,
                message.contains("open without normal modes"));
        assertEquals("the platform's reporter was given the failure " + seen, 0, seen.taskFailures);
        assertEquals("the failure's stack was not logged once " + seen, 1, seen.stacks.size());
    }

    @Test
    public void aLoadInWhichNothingFailsShowsNoMessage() throws Exception {
        File fx = ModeLoadsAtOnceTest.written("loads_ok_x", "A");
        File fy = ModeLoadsAtOnceTest.written("loads_ok_y", "B");
        Seen seen = twoLoadsAtOnce("loads_ok_x", fx, "loads_ok_y", fy);

        assertNotNull("the first structure's modes " + seen, seen.got[0]);
        assertNotNull("the second structure's modes " + seen, seen.got[1]);
        settle();
        assertTrue("a message for a load in which nothing failed: " + RecordingDialogs.MESSAGES, RecordingDialogs.MESSAGES.isEmpty());
        assertEquals("a stack logged " + seen, 0, seen.stacks.size());
        assertEquals("the platform's reporter was given a failure " + seen, 0, seen.taskFailures);
    }

    /** What two loads at once gave: each structure's modes, the stacks logged and the reporter's records. */
    static final class Seen {
        final NMAResult[] got = new NMAResult[2];
        boolean held;
        List<String> stacks = new ArrayList<>();
        int taskFailures;
        List<String> severe = new ArrayList<>();

        @Override
        public String toString() {
            return "(a walk held: " + held + "; stacks " + stacks + "; SEVERE " + severe + ")";
        }
    }

    private static Seen twoLoadsAtOnce(String nameX, File fx, String nameY, File fy) throws Exception {
        Structure x = NetworkFixture.open(NetworkFixture.t3r(), nameX, "A");
        Structure y = NetworkFixture.open(NetworkFixture.t3r(), nameY, "B");
        ModeLoadsAtOnceTest.HoldingMap map = new ModeLoadsAtOnceTest.HoldingMap(controllersOwn);
        NetworkFixture.nma.setActiveModeFileStructMap(map);
        Seen seen = new Seen();
        try {
            RecordingDialogs.MESSAGES.clear();
            int severeBefore = SEVERE.size();
            int logBefore = RoundTrip.log.lines.size();
            CountDownLatch xDone = new CountDownLatch(1);
            CountDownLatch yDone = new CountDownLatch(1);
            map.armed = true;
            NetworkFixture.nma.loadNormalModesAsync(x, fx, r -> {
                seen.got[0] = r;
                xDone.countDown();
            });
            long until = System.currentTimeMillis() + 120_000;
            while (System.currentTimeMillis() < until && map.reached.getCount() > 0 && xDone.getCount() > 0) {
                Thread.sleep(20);
            }
            seen.held = map.reached.getCount() == 0;
            NetworkFixture.nma.loadNormalModesAsync(y, fy, r -> {
                seen.got[1] = r;
                yDone.countDown();
            });
            assertTrue("the first load ended", xDone.await(120, TimeUnit.SECONDS));
            assertTrue("the second load ended", yDone.await(120, TimeUnit.SECONDS));
            settle();
            for (String l : RoundTrip.log.lines.subList(logBefore, RoundTrip.log.lines.size())) {
                if (STACK_HEAD.matcher(l).matches()) {
                    seen.stacks.add(l);
                }
            }
            for (LogRecord r : SEVERE.subList(severeBefore, SEVERE.size())) {
                seen.severe.add(r.getMessage() + (r.getThrown() == null ? "" : ": " + r.getThrown()));
                if ("The asynchronous task failed".equals(r.getMessage())) {
                    seen.taskFailures++;
                }
            }
            return seen;
        } finally {
            map.release();
            NetworkFixture.nma.setActiveModeFileStructMap(controllersOwn);
            NetworkFixture.close(x);
            NetworkFixture.close(y);
        }
    }

    /** Lets what the loads' ends post to the screen thread run, and the reporter's records be made. */
    private static void settle() throws Exception {
        for (int i = 0; i < 3; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
            Thread.sleep(300);
        }
    }
}
