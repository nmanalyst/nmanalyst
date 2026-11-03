package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMADataType;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * A workspace load after a correlation chart. NMAController.load clears the charts' datasets in one task on the
 * event thread, the CORRELATION slot among them, which holds a CorrelationDataset: the clearing must not throw, the
 * slot must be empty after it, and the rest of that task (the plots' reset and the loading message) must run.
 */
public class LoadAfterCorrelationChartTest {

    private static final List<String> UNCAUGHT = new CopyOnWriteArrayList<>();
    private static Thread.UncaughtExceptionHandler previousHandler;
    private static File saved;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            java.io.StringWriter trace = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(trace));
            if (trace.toString().contains("at cz.caver.nma.")) {
                UNCAUGHT.add("uncaught in " + t.getName() + ": " + e);
            }
            System.err.print(trace);
        });
        Structure small = NetworkFixture.open(NetworkFixture.t3r(), "chart_saved", "A");
        NetworkFixture.modes(small);
        saved = new File(RoundTrip.folder("chart_load"), "saved.cws");
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        try {
            assertTrue("the workspace was saved", RoundTrip.workspace.save(saved, true, true));
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        }
        NetworkFixture.close(small);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.nma.setDataset(NMADataType.CORRELATION, null);
        Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        NetworkFixture.uninstall();
    }

    private static void waitForTheEventThread() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    /** The lines the task's end writes when no single-mode window exists: the plots' reset and the loading message. */
    private static int tailLines() {
        String all = RoundTrip.linesWith("SingleNMATopComponent not found");
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    @Test
    public void aLoadAfterACorrelationChartClearsTheChartAndEndsItsTask() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "chart_outp");
        NMAResult r = NetworkFixture.modes(s);
        CorrelationDataset chart = NetworkFixture.correlations(r, NetworkFixture.chosenChains(s));
        RoundTrip.structures.setActiveStructure(s);
        // the correlation chart shown, as computeCorrelations publishes it
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setCorrelationDataset(chart));
        assertSame("the correlation chart is in its slot", chart, NetworkFixture.nma.getDataset(NMADataType.CORRELATION));
        boolean noWindow = org.openide.windows.WindowManager.getDefault()
                .findTopComponent(cz.caver.nma.gui.SingleNMATopComponent.UNIQUE_NAME) == null;
        int before = tailLines();
        UNCAUGHT.clear();

        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        boolean loaded;
        ExecutorService loader = Executors.newSingleThreadExecutor();
        try {
            loaded = loader.submit(() -> RoundTrip.workspace.load(saved)).get(300, TimeUnit.SECONDS);
        } finally {
            loader.shutdown();
            RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        }
        waitForTheEventThread();
        Thread.sleep(500);
        waitForTheEventThread();

        assertTrue("the workspace loaded", loaded);
        assertEquals("no exception on the event thread", new ArrayList<String>(), new ArrayList<>(UNCAUGHT));
        assertNull("the correlation chart's slot is empty after the load", NetworkFixture.nma.getDataset(NMADataType.CORRELATION));
        assertTrue("headless, no single-mode window exists", noWindow);
        // resetSingleNMAPlotState (DEBUG) and setSingleNMAPlotNoDataMessage (WARN), the task's first and last calls
        // after the clearing, each write their line when no single-mode window exists
        assertEquals("the rest of the task ran: the plots' reset and the loading message", before + 2, tailLines());
    }
}
