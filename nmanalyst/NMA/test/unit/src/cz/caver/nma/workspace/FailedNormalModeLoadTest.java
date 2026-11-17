package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.NoRenderManager;
import cz.caver.nma.StorableNMAChart;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/**
 * A structure whose normal modes fail to load is reported once (item D1): one message at the load's end, through the
 * dialog displayer, and never as a failed asynchronous task (the SEVERE record the platform shows as its "Unexpected
 * Error" dialog); the getter every window refresh calls, getLatestCompletedNMAResultByStructure, shows no dialog, and
 * the load's two chart steps do not add a failure of their own. In check 42's W4 the same failure gave about 27
 * identical messages and two "Unexpected Error" dialogs.
 *
 * <p>A real structure file read by the loader, a real file of normal modes that cannot be read, the application's
 * NMAController loading it for real. The dialogs are counted by a dialog displayer that records instead of showing;
 * the failed tasks by their SEVERE record on the controller's logger.</p>
 */
public class FailedNormalModeLoadTest {

    /** Counts the dialogs the application asks for, and shows none. */
    public static final class CountingDialogDisplayer extends DialogDisplayer {

        static final AtomicInteger NOTIFIED = new AtomicInteger();

        @Override
        public Object notify(NotifyDescriptor descriptor) {
            NOTIFIED.incrementAndGet();
            return NotifyDescriptor.OK_OPTION;
        }

        @Override
        public java.awt.Dialog createDialog(DialogDescriptor descriptor) {
            throw new UnsupportedOperationException("no dialog in this test");
        }
    }

    private static final AtomicInteger TASK_FAILURES = new AtomicInteger();
    private static final Handler COUNT_TASK_FAILURES = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getLevel() == Level.SEVERE && "The asynchronous task failed".equals(r.getMessage())) {
                TASK_FAILURES.incrementAndGet();
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @BeforeClass
    public static void installTheControllers() throws Exception {
        RoundTrip.install(CountingDialogDisplayer.class);
        Logger.getLogger(NMAController.class.getName()).addHandler(COUNT_TASK_FAILURES);
    }

    @AfterClass
    public static void putBack() throws Exception {
        Logger.getLogger(NMAController.class.getName()).removeHandler(COUNT_TASK_FAILURES);
        // the two structures the tests opened (outpd1a, outpd1b) leave the session; the class began with none loaded
        RoundTrip.clearSession();
        RoundTrip.uninstall();
    }

    @Test
    public void theGetterTheWindowsRefreshesCallShowsNoDialogForAFailedLoad() throws Exception {
        Object[] failed = aStructureWhoseNormalModesFailedToLoad("outpd1a");
        NMAController nma = (NMAController) failed[0];
        Structure structure = (Structure) failed[1];

        // what the windows' refreshes do after the load: the getter, many times
        CountingDialogDisplayer.NOTIFIED.set(0);
        boolean[] present = {false};
        SwingUtilities.invokeAndWait(() -> {
            for (int i = 0; i < 3; i++) {
                present[0] |= nma.getLatestCompletedNMAResultByStructure(structure).isPresent();
            }
        });
        assertFalse(present[0]);
        assertEquals("the getter showed dialogs for the failed load", 0, CountingDialogDisplayer.NOTIFIED.get());
    }

    @Test
    public void theLoadsChartStepsAddNoFailureOfTheirOwn() throws Exception {
        Object[] failed = aStructureWhoseNormalModesFailedToLoad("outpd1b");
        NMAController nma = (NMAController) failed[0];
        Structure structure = (Structure) failed[1];
        CountingDialogDisplayer.NOTIFIED.set(0);

        Promise<?> single = chartStep(nma, "processNMAChart", new Class<?>[]{Structure.class, StorableNMAChart.class,
            cz.caver.workspace.LoadContext.class}, structure, new StorableNMAChart(), null);
        Promise<?> combined = chartStep(nma, "processCombineNMAChart", new Class<?>[]{Structure.class,
            com.caversoft.structure.controller.StorableStructure.class, cz.caver.nma.StorableCombineNMAChart.class,
            cz.caver.nma.StorableNMAResultsAndActiveModes.class, cz.caver.workspace.LoadContext.class},
                structure, null, null, null, null);
        Throwable singleFailed = failureOf(single);
        Throwable combinedFailed = failureOf(combined);
        // the reports of failed tasks are made on the event thread after the tasks end: let them be made
        SwingUtilities.invokeAndWait(() -> {
        });

        assertEquals("the chart steps reported the failed load as a failed task: " + singleFailed + ", " + combinedFailed,
                0, TASK_FAILURES.get());
        assertEquals("a chart step asked for a dialog", 0, CountingDialogDisplayer.NOTIFIED.get());
    }

    /**
     * A structure read from a real file, and its normal modes loaded for real by a new controller from a real file
     * that cannot be read: the load fails, and tells it once, in one message at its end, not as a failed task.
     *
     * @return the controller and the structure
     */
    private static Object[] aStructureWhoseNormalModesFailedToLoad(String name) throws Exception {
        File pdb = RoundTrip.writePdb(new File(RoundTrip.folder(name + "/structures"), "output(1)_" + name + ".pdb"), false, 0);
        Structure structure = RoundTrip.open(pdb, name);
        File modes = new File(RoundTrip.folder(name + "/caver3/" + name + "_20261017"), name + "_nma.dat");
        Files.write(modes.toPath(), "this is not a file of normal modes\n".getBytes(StandardCharsets.US_ASCII));
        NMAController nma = new NMAController();
        NoRenderManager.installOn(nma);
        TASK_FAILURES.set(0);
        CountingDialogDisplayer.NOTIFIED.set(0);

        CountDownLatch loaded = new CountDownLatch(1);
        nma.loadNormalModesAsync(structure, modes, result -> loaded.countDown());
        assertTrue("the normal-mode load never ended", loaded.await(ModalDriver.WAIT_MS, TimeUnit.MILLISECONDS));
        // the controller's state type is its package's own: compared by name
        assertEquals("the normal modes did not fail to load", "FAILED", String.valueOf((Object) nma.getComputationStatesByStruct(structure)));
        assertTrue("the failed load was not told once at its end (" + CountingDialogDisplayer.NOTIFIED.get() + " messages):\n"
                + RoundTrip.linesWith("NMA file"), ModalDriver.waitUntil(() -> CountingDialogDisplayer.NOTIFIED.get() == 1));
        SwingUtilities.invokeAndWait(() -> {
        });
        assertEquals("the failed load was given to the platform's reporter", 0, TASK_FAILURES.get());
        assertEquals("the failed load was told more than once", 1, CountingDialogDisplayer.NOTIFIED.get());
        return new Object[]{nma, structure};
    }

    private static Promise<?> chartStep(NMAController nma, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = NMAController.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return (Promise<?>) m.invoke(nma, args);
    }

    private static Throwable failureOf(Promise<?> promise) {
        try {
            promise.get(ModalDriver.WAIT_MS, TimeUnit.MILLISECONDS);
            return null;
        } catch (Exception ex) {
            return ex;
        }
    }
}
