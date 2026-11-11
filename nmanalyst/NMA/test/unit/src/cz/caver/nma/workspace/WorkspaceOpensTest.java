package cz.caver.nma.workspace;

import com.caversoft.loader.LoaderController;
import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import java.awt.Dialog;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

/**
 * The workspaces the Supporting Information ships (Figures 1, 2 and S1-2) and the frozen workspace open, each from a
 * copy in the test's home, as File, Open Workspace opens it: the load succeeds with no Workspace Load Error, the
 * structure is there with its atom count, its NMA result is loaded, and the load logs no error but the known lines of a
 * test session (KNOWN). The test session is given the workspace types and members the application registers at its
 * start (TestWorkspace.registerAsTheApplicationDoes); without them, every workspace the application saved fails here.
 * The SI files come from the folder NMA_SI_WORKSPACES names (unset: the class skips, or fails under
 * NMA_CORPUS_REQUIRED, as CorpusAndSiFilesTest); the frozen workspace from the file NMA_FROZEN_WORKSPACE names
 * (build-nma.sh hands it on as nma.frozen.workspace; unset, that test skips, or fails under NMA_CORPUS_REQUIRED).
 *
 * @author Pierre Bedoucha
 */
public class WorkspaceOpensTest {

    /**
     * The error lines a test session logs while opening these workspaces, each with its reason; any other error line
     * fails the test.
     */
    private static final String[][] KNOWN = {
        {"ERROR|RenderableStructure is null for structure: ",
            "RenderManager (Renderer, line 1639): a test JVM renders nothing, so no structure has a RenderableStructure"},
        {"ERROR|Adding structure(s) failed",
            "LoaderController (line 1052) logs the structure listener's NullPointerException at "
            + "MissingAtomsWarningManager.missingAtoms (structure module, line 100): AmberAminoAcids.getDefault() is null "
            + "because its constructor reads the Amber libraries through ResourceUtils.getModuleResourceAsStream (core, "
            + "line 182), whose Modules.ownerOf(class) is null outside the NetBeans module system; in the application "
            + "the structure module owns the class and ships the libraries. The structure is added all the same"},
    };
    private static final String MISSING_ATOMS_FRAME = "ERROR|at com.caversoft.structure.gui.MissingAtomsWarningManager.missingAtoms(";
    private static final String NMA_LOADED = "(NMA load part) completed successfully";
    private static final String NMA_FAILED = "Error in async processing chain for structure: ";
    /** The CNMV chart's restore stopping at a stored tunnel the session does not hold (headless: no tunnels loaded). */
    private static final String CNMV_SKIPPED = "No stored active tunnel found for CNMV";

    private static final List<String> DIALOGS = new CopyOnWriteArrayList<>();
    private static Thread closer;
    private static List<Object> members;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        members = TestWorkspace.registerAsTheApplicationDoes(RoundTrip.workspace, LoaderController.class, NMAController.class);
        // the load's error dialog is a window of its own: recorded and closed
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof Dialog && w.isShowing()) {
                            DIALOGS.add(String.valueOf(((Dialog) w).getTitle()));
                            SwingUtilities.invokeAndWait(w::dispose);
                        }
                    }
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                } catch (Exception again) {
                    // look again
                }
            }
        }, "workspace-opens-dialog-closer");
        closer.setDaemon(true);
        closer.start();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (closer != null) {
            closer.interrupt();
        }
        NetworkFixture.uninstall();
    }

    /** The SI workspace whose name starts with NMAnalyst_ and the tag, in the folder NMA_SI_WORKSPACES names. */
    private static File siFile(String tag) {
        String named = System.getProperty("nma.si.workspaces", System.getenv("NMA_SI_WORKSPACES"));
        File folder = named == null || named.isEmpty() ? null : new File(named);
        File[] files = folder == null ? null : folder.listFiles((d, n) -> n.startsWith("NMAnalyst_" + tag) && n.endsWith(".cws"));
        boolean present = files != null && files.length == 1;
        String absent = folder == null ? "NMA_SI_WORKSPACES is not set" : "no " + tag + " workspace in " + folder;
        if (Boolean.getBoolean("nma.batch.required")) {
            assertTrue(absent, present);
        }
        assumeTrue(absent, present);
        return files[0];
    }

    private static int count(String fragment) {
        int n = 0;
        for (String line : new ArrayList<>(RoundTrip.log.lines)) {
            n += line.contains(fragment) ? 1 : 0;
        }
        return n;
    }

    /** The error lines from index from on that KNOWN does not name. */
    private static List<String> unknownErrors(int from) {
        List<String> all = new ArrayList<>(RoundTrip.log.lines);
        return unknownErrors(all.subList(Math.min(from, all.size()), all.size()));
    }

    /** The error lines of the log lines that KNOWN does not name (an exception's lines follow its header). */
    static List<String> unknownErrors(List<String> lines) {
        List<String> errors = new ArrayList<>();
        for (String line : lines) {
            if (line.startsWith("ERROR|")) {
                errors.add(line);
            }
        }
        List<String> unknown = new ArrayList<>();
        for (int i = 0; i < errors.size(); i++) {
            String line = errors.get(i);
            if (line.startsWith(KNOWN[0][0])) {
                continue;
            }
            if (line.equals(KNOWN[1][0]) && i + 2 < errors.size()
                    && errors.get(i + 1).equals("ERROR|java.lang.NullPointerException")
                    && errors.get(i + 2).startsWith(MISSING_ATOMS_FRAME)) {
                i += 2;
                while (i + 1 < errors.size() && errors.get(i + 1).startsWith("ERROR|at ")) {
                    i++;
                }
                continue;
            }
            unknown.add(line);
        }
        return unknown;
    }

    /** Loads the workspace as the application does, its loader and NMA controller receiving their own states. */
    private static boolean load(File cws) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
        TestWorkspace.registerMembers(RoundTrip.workspace, members);
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        ExecutorService loader = Executors.newSingleThreadExecutor();
        try {
            return loader.submit(() -> RoundTrip.workspace.load(cws)).get(600, TimeUnit.SECONDS);
        } finally {
            loader.shutdown();
            RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
            // the session as RoundTrip keeps it: the loader a plain listener, no member
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(RoundTrip.loader);
            RoundTrip.workspace.addWorkspaceDataListener(RoundTrip.loader);
        }
    }

    private static void assertOpens(File source, String structureName, int atoms) throws Exception {
        assertOpens(source, structureName, atoms, false);
    }

    /** The guard's reason lines from the line numbered from on (apply 97 B2-1): a table said to meet modes of the other sign. */
    private static int guardLines(int from) {
        int n = 0;
        for (String line : new ArrayList<>(RoundTrip.log.lines).subList(from, RoundTrip.log.lines.size())) {
            n += line.contains("gate-scan") && line.contains("sign") ? 1 : 0;
        }
        return n;
    }

    private static void assertOpens(File source, String structureName, int atoms, boolean storesGateTable) throws Exception {
        File copy = new File(RoundTrip.folder("opens/" + structureName + "_" + source.length()), source.getName());
        Files.copy(source.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
        RoundTrip.clearSession();
        RoundTrip.asAFreshStart();
        DIALOGS.clear();
        int from = RoundTrip.log.lines.size();
        int loadedBefore = count("structure " + structureName + " " + NMA_LOADED);
        int failedBefore = count(NMA_FAILED + structureName);
        int noBuildBefore = count("The workspace records no build");
        int skippedBefore = count(CNMV_SKIPPED);
        try {
            boolean loaded = load(copy);
            SwingUtilities.invokeAndWait(() -> {
            });
            String what = source.getName() + ": ";
            assertTrue(what + "the load failed: " + unknownErrors(from), loaded);
            assertFalse(what + "a Workspace Load Error: " + DIALOGS, DIALOGS.contains("Workspace Load Error"));
            List<Structure> structures = new ArrayList<>(RoundTrip.structures.getStructures());
            assertEquals(what + "the structures", 1, structures.size());
            Structure s = structures.get(0);
            assertEquals(what + "the structure's name", structureName, s.getName());
            assertEquals(what + "the structure's atoms", atoms, s.getAtomCount());
            // the NMA result is read on the load's own thread after load returns: its end is logged
            long end = System.currentTimeMillis() + 300_000;
            while (count("structure " + structureName + " " + NMA_LOADED) == loadedBefore
                    && count(NMA_FAILED + structureName) == failedBefore && System.currentTimeMillis() < end) {
                Thread.sleep(50);
            }
            SwingUtilities.invokeAndWait(() -> {
            });
            assertEquals(what + "the NMA result's end", failedBefore, count(NMA_FAILED + structureName));
            assertTrue(what + "the NMA result loaded", NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).isPresent());
            assertEquals(what + "error lines other than the known ones", new ArrayList<String>(), unknownErrors(from));
            // the gate table's sign guard (apply 97 B2-1): saved before it, the workspace opens as today. Figure 2's stored
            // table is restored and reads beside the loaded combination, the structure selected as a user selects it to
            // see its CNMV; no table is said to meet modes of the other sign
            // Headless, the loader brings back no tunnels, so the CNMV chart's restore stops at its stored tunnel and no
            // table is restored, as before the guard; wherever the chart is restored, its table must read
            if (storesGateTable) {
                long until = System.currentTimeMillis() + 60_000;
                while (NetworkFixture.nma.getGateScanTableByStruct(s) == null && count(CNMV_SKIPPED) == skippedBefore
                        && System.currentTimeMillis() < until) {
                    Thread.sleep(50);
                }
                boolean skipped = count(CNMV_SKIPPED) > skippedBefore;
                System.out.println("WorkspaceOpensTest: " + source.getName() + ": the CNMV chart's restore "
                        + (skipped ? "skipped for want of its stored tunnel (headless), so no gate-scan table, as before"
                                : "ran") + "; table restored " + (NetworkFixture.nma.getGateScanTableByStruct(s) != null));
                if (!skipped) {
                    assertTrue(what + "its gate-scan table restored", NetworkFixture.nma.getGateScanTableByStruct(s) != null);
                    if (NetworkFixture.nma.getSelectedStructure() != s) {
                        RoundTrip.structures.setActiveStructure(s);
                    }
                    assertTrue(what + "its gate-scan table reads beside the loaded combination",
                            cz.caver.nma.GateScanLookup.tableMatchesChart(NetworkFixture.nma.getActiveCombinationByStruct(s)));
                }
            }
            assertEquals(what + "lines saying a gate-scan table meets modes of the other sign", 0, guardLines(from));
            // saved before builds were recorded (T24): the load says the file records none
            assertEquals(what + "the line saying it records no build", noBuildBefore + 1,
                    count("The workspace records no build"));
            int errors = 0;
            for (String line : new ArrayList<>(RoundTrip.log.lines).subList(from, RoundTrip.log.lines.size())) {
                errors += line.startsWith("ERROR|") ? 1 : 0;
            }
            System.out.println("WorkspaceOpensTest: " + source.getName() + " opened: " + s.getName() + ", "
                    + s.getAtomCount() + " atoms, NMA result loaded; " + errors + " known error lines; dialogs " + DIALOGS
                    + "; records no build: " + (count("The workspace records no build") - noBuildBefore));
        } finally {
            RoundTrip.clearSession();
        }
    }

    /** The known lines are recognised as they are logged (Figure 2's, check 111), and nothing else is. */
    @Test
    public void onlyTheKnownLinesAreAllowed() {
        List<String> logged = java.util.Arrays.asList(
                "INFO|Workspace loading",
                "ERROR|RenderableStructure is null for structure: outp",
                "ERROR|Adding structure(s) failed",
                "ERROR|java.lang.NullPointerException",
                "ERROR|at com.caversoft.structure.gui.MissingAtomsWarningManager.missingAtoms(MissingAtomsWarningManager.java:100)",
                "ERROR|at com.caversoft.structure.gui.MissingAtomsWarningManager.lambda$structureAdded$0(MissingAtomsWarningManager.java:52)",
                "ERROR|at java.awt.EventDispatchThread.run(EventDispatchThread.java:82)",
                "ERROR|RenderableStructure is null for structure: 1Z8O");
        assertEquals(new ArrayList<String>(), unknownErrors(logged));
        // the same header over another exception, or over another frame, is not known
        List<String> other = java.util.Arrays.asList(
                "ERROR|Adding structure(s) failed",
                "ERROR|java.lang.NullPointerException",
                "ERROR|at com.caversoft.structure.Structure.getAtoms(Structure.java:1)",
                "ERROR|Failed to load workspace from w.cws");
        assertEquals(other, unknownErrors(other));
    }

    @Test
    public void figure1Opens() throws Exception {
        assertOpens(siFile("Figure-1_"), "outp", 3173);
    }

    @Test
    public void figure2Opens() throws Exception {
        assertOpens(siFile("Figure-2_"), "outp", 3173, true);
    }

    @Test
    public void figureS12Opens() throws Exception {
        assertOpens(siFile("Figure-S1-2_"), "1Z8O", 3515);
    }

    /**
     * The frozen workspace (the frozen set's copy), the file NMA_FROZEN_WORKSPACE names (build-nma.sh hands it on as
     * nma.frozen.workspace); unset or absent, this test skips, or fails under NMA_CORPUS_REQUIRED, as the SI files.
     */
    @Test
    public void frozenWorkspaceOpens() throws Exception {
        String named = System.getProperty("nma.frozen.workspace", System.getenv("NMA_FROZEN_WORKSPACE"));
        File file = named == null || named.isEmpty() ? null : new File(named);
        boolean present = file != null && file.isFile();
        String absent = file == null ? "NMA_FROZEN_WORKSPACE is not set" : "no frozen workspace at " + file;
        if (Boolean.getBoolean("nma.batch.required")) {
            assertTrue(absent, present);
        }
        assumeTrue(absent, present);
        assertOpens(file, "outp", 3173);
    }
}
