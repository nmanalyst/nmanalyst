package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * A mode load stopped while its worker waits for the mode-setup tasks (Loading.processAaLine), as stop test l3: 1CQZ's
 * workspace, replaced by a second load. The tasks run on the controller's init executor, a fixed pool every load
 * shares; here its threads are held until the stop has reached the load, so all 3,084 tasks are queued when it
 * comes. Once the pool is free, the stopped load's tasks return at once: none sets up its mode, the worker ends
 * within half a second, and nothing of the load is left on the pool when its worker has ended.
 */
public class ModeLoadSetupStopTest {

    private static final List<String> FAILURES = new CopyOnWriteArrayList<>();
    private static final Handler SEVERE = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getLevel().intValue() >= Level.SEVERE.intValue()) {
                FAILURES.add(r.getMessage() + (r.getThrown() != null ? ": " + r.getThrown() : ""));
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };
    private static Thread.UncaughtExceptionHandler previousHandler;
    private static Thread answerer;
    private static File large;
    private static File small;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        Logger.getLogger("").addHandler(SEVERE);
        previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            java.io.StringWriter trace = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(trace));
            if (trace.toString().contains("at cz.caver.nma.")) {
                FAILURES.add("uncaught in " + t.getName() + ": " + e);
            }
            System.err.print(trace);
        });
        // compNormalModes asks with a JOptionPane from its worker thread at 1,000 nodes or more (1CQZ): answered Yes
        answerer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    java.awt.Dialog d = ModalDriver.waitForTitle("NMA Computation");
                    SwingUtilities.invokeAndWait(() -> ModalDriver.press(d, "Yes"));
                    Thread.sleep(500);
                } catch (InterruptedException stop) {
                    return;
                } catch (Throwable notYet) {
                    // no dialog within the driver's wait: look again
                }
            }
        }, "setup-answerer");
        answerer.setDaemon(true);
        answerer.start();
        large = saved(NetworkFixture.cqz(), "setup_large", null);
        small = saved(NetworkFixture.t3r(), "setup_small", "A");
    }

    private static File saved(File pdb, String name, String chain) throws Exception {
        Structure s = chain == null ? NetworkFixture.open(pdb, name) : NetworkFixture.open(pdb, name, chain);
        NetworkFixture.modes(s);
        File cws = new File(RoundTrip.folder(name), name + ".cws");
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        try {
            assertTrue("the workspace was saved", RoundTrip.workspace.save(cws, true, true));
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        }
        NetworkFixture.close(s);
        return cws;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        answerer.interrupt();
        Logger.getLogger("").removeHandler(SEVERE);
        Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        NetworkFixture.uninstall();
    }

    /** A workspace load on its own thread, the controller listening as in the application, until it ends. */
    private static Future<Boolean> loadAsync(File cws) throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        ExecutorService loader = Executors.newSingleThreadExecutor();
        Future<Boolean> f = loader.submit(() -> {
            try {
                return RoundTrip.workspace.load(cws);
            } finally {
                RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
                RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
                RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
            }
        });
        loader.shutdown();
        return f;
    }

    private static void until(String what, java.util.function.BooleanSupplier condition, long ms) throws Exception {
        long end = System.currentTimeMillis() + ms;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > end) {
                throw new AssertionError("not within " + ms + " ms: " + what);
            }
            Thread.sleep(2);
        }
    }

    @Test
    public void aLoadStoppedWhileItsWorkerWaitsForTheModeSetupTasksEndsThemAtOnce() throws Exception {
        ThreadPoolExecutor pool = (ThreadPoolExecutor) NetworkFixture.nma.getNMAInitExecutor();
        int threads = pool.getMaximumPoolSize();
        CountDownLatch hold = new CountDownLatch(1);
        for (int i = 0; i < threads; i++) {
            pool.execute(() -> {
                try {
                    hold.await(120, TimeUnit.SECONDS);
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        try {
            until("every thread of the init executor held", () -> pool.getActiveCount() == threads, 10_000);
            FAILURES.clear();
            Future<Boolean> first = loadAsync(large);
            StopWorkTest.Worker w = StopWorkTest.Worker.inside("processAaLine", "java.util.concurrent.CompletableFuture$Signaller",
                    java.util.Collections.<Thread>emptySet());
            Structure back = RoundTrip.structure("setup_large");
            assertNotNull("the loaded structure", back);
            List<NMA> modes = new ArrayList<>(NMAController.getNmaListByStruct(back));
            int queued = pool.getQueue().size();
            int lines = StopWorkTest.stopLines("setup_large", "mode load");

            // as l3: a second load replaces the first while its worker waits for its mode-setup tasks
            Future<Boolean> second = loadAsync(small);
            until("the stop reached the load", () -> StopWorkTest.signalled(back) || StopWorkTest.handles(back, "ModeLoad") == 0, 60_000);
            long released = System.currentTimeMillis();
            hold.countDown();
            until("the load's worker ended", () -> StopWorkTest.handles(back, "ModeLoad") == 0, 120_000);
            long ended = System.currentTimeMillis();
            int queuedAtTheEnd = pool.getQueue().size();
            int activeAtTheEnd = pool.getActiveCount();
            int setUp = 0;
            for (NMA mode : modes) {
                setUp += mode.getModeArrayList() != null && !mode.getModeArrayList().isEmpty() ? 1 : 0;
            }
            assertTrue("the second load loaded", second.get(300, TimeUnit.SECONDS));
            first.get(300, TimeUnit.SECONDS);
            SwingUtilities.invokeAndWait(() -> {
            });

            String state = "queued at the stop " + queued + " of " + modes.size() + " modes; set up after it " + setUp
                    + "; worker ended " + (ended - released) + " ms after the pool was free; at its end, queued "
                    + queuedAtTheEnd + ", running " + activeAtTheEnd;
            assertTrue("the stop came while the load's mode-setup tasks waited in the pool (" + state + ")", queued >= modes.size() - threads);
            assertEquals("no mode-setup task of the stopped load did its work (" + state + ")", 0, setUp);
            assertTrue("the worker ended within 500 ms of the pool being free (" + state + ")", ended - released <= 500);
            assertEquals("nothing of the load left in the pool when its worker ended (" + state + ")", 0, queuedAtTheEnd + activeAtTheEnd);
            assertEquals("nothing logged at SEVERE or uncaught", new ArrayList<String>(), new ArrayList<>(FAILURES));
            assertEquals("one stop line", 1, StopWorkTest.stopLines("setup_large", "mode load") - lines);
        } finally {
            hold.countDown();
        }
    }
}
