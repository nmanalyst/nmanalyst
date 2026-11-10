package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.CorrelationSticksFlow;
import cz.caver.nma.NMAController;
import cz.caver.nma.StorableCorrelations;
import cz.caver.nma.StorableNMAResultsAndActiveModes;
import cz.caver.nma.model.ModeType;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.caver.workspace.SaveContext;
import java.awt.Dialog;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;

/**
 * A workspace's own correlation file is kept for a save from the start of its load until the load publishes it: a
 * save made while the load runs, or after it failed, writes the file as it was read, where an exported one is written,
 * and records the folder the next load reads it from. Once the load has published, the save exports the loaded
 * correlations instead.
 * <p>
 * A load the memory check refuses is such a failed load: the save keeps the workspace's file and its sticks setting,
 * since the refusal belongs to this computer. A click the computation's memory check then refuses turns the sticks
 * off, and the save writes them off beside the same file; without a workspace file, the save writes them off alone.
 *
 * <p>Real files in a home of the test's own: a structure file read by the loader, the correlation files, and the
 * workspace saved by the workspace controller with the loader and the application's NMAController as its members. The
 * structure's normal modes are made in the test, as the threshold tests make them; a load can be held where it starts,
 * on its own thread, by the controller.</p>
 */
public class KeptCorrelationFileSaveTest {

    private static final List<String> CHAINS = Collections.singletonList("A");

    /** Records the messages the application shows, and shows none. */
    public static final class RecordingDialogs extends DialogDisplayer {

        static final List<String> MESSAGES = new CopyOnWriteArrayList<>();

        @Override
        public Object notify(NotifyDescriptor descriptor) {
            MESSAGES.add(String.valueOf(descriptor.getMessage()));
            return NotifyDescriptor.OK_OPTION;
        }

        @Override
        public Dialog createDialog(DialogDescriptor descriptor) {
            throw new UnsupportedOperationException("no dialog in this test");
        }
    }

    /**
     * The application's controller. A correlation load waits where it starts, on its own thread, while {@link #hold}
     * is closed; what the save returns is kept.
     */
    public static final class Controller extends NMAController {

        static volatile CountDownLatch hold;
        static volatile CountDownLatch held;
        volatile Object saved;

        @Override
        public Optional<NMAResult> getLatestCompletedNMAResultByStructure(Structure struct) {
            CountDownLatch h = hold;
            if (h != null && Thread.currentThread().getName().startsWith("Correlation-Load")) {
                held.countDown();
                try {
                    h.await(ModalDriver.WAIT_MS, TimeUnit.MILLISECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
            return super.getLatestCompletedNMAResultByStructure(struct);
        }

        @Override
        public Object save(SaveContext context) throws Exception {
            saved = super.save(context);
            return saved;
        }
    }

    /**
     * A render manager with nothing to draw, which also accepts the rendering type the publish of correlations
     * activates (the shared NoRenderManager answers only the question changedRenderManager asks).
     */
    static final class QuietRenderManager extends RenderManager {

        @Override
        public boolean isStructureRenderingTypePresent(RenderingType type) {
            return false;
        }

        @Override
        public void activateStructureRenderingType(Structure structure, RenderingType renderingType) {
        }

        @Override
        public void deactivateStructureRenderingType(Structure structure, RenderingType renderingType) {
        }

        /** No scene to refresh: allocated without its constructor, its fields are unset (B2m, an alignment's end). */
        @Override
        public void refresh() {
        }
    }

    private static Controller nma;

    @BeforeClass
    public static void installTheControllers() throws Exception {
        RoundTrip.install(Controller.class, RecordingDialogs.class);
        nma = (Controller) Lookup.getDefault().lookup(NMAController.class);
        assertNotNull(nma);
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Field renderManager = NMAController.class.getDeclaredField("renderManager");
        renderManager.setAccessible(true);
        renderManager.set(nma, ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(QuietRenderManager.class));
    }

    @AfterClass
    public static void putBack() {
        RoundTrip.uninstall();
    }

    @Before
    public void noMessages() {
        RecordingDialogs.MESSAGES.clear();
        Controller.hold = null;
    }

    @After
    public void emptyTheSession() throws Exception {
        Controller.hold = null;
        if (heapBefore != null) {
            heapHook("availableHeap").set(null, heapBefore);
            heapBefore = null;
        }
        RoundTrip.clearSession();
    }

    private static LongSupplier heapBefore;

    private static Field heapHook(String name) throws Exception {
        Field f = Class.forName("cz.caver.nma.CorrelationMemoryEstimate").getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    /** The heap the memory checks see as free, until the test ends. */
    private static void freeHeap(long bytes) throws Exception {
        if (heapBefore == null) {
            heapBefore = (LongSupplier) heapHook("availableHeap").get(null);
        }
        LongSupplier free = () -> bytes;
        heapHook("availableHeap").set(null, free);
    }

    /** The sticks setting the last save stored for its one structure. */
    private static Boolean savedSticks() {
        StorableNMAResultsAndActiveModes saved = (StorableNMAResultsAndActiveModes) nma.saved;
        assertEquals(1, saved.correlations.size());
        return saved.correlations.values().iterator().next().correlationStrategyButton1State;
    }

    /**
     * A load the memory check refuses, of a workspace saved with its sticks on: a save writes the workspace's own
     * correlation file, as it was read, and the sticks on, as the workspace had them.
     */
    @Test
    public void aSaveAfterALoadTheMemoryCheckRefusedKeepsTheWorkspace() throws Exception {
        String name = "keptrefused";
        Structure structure = aStructureWithNormalModes(name);
        File file = correlationFile(name, matrix(structure));
        // as the load sets the sticks from the workspace before it reads the file
        SwingUtilities.invokeAndWait(() -> nma.setCorrelationStickBooleanStructMap(structure, true));
        freeHeap(0);

        nma.loadCorrelationFileFromWs(file, structure);
        assertTrue("the refused load was not told", ModalDriver.waitUntil(() -> !RecordingDialogs.MESSAGES.isEmpty()));
        assertTrue(RecordingDialogs.MESSAGES.get(0), RecordingDialogs.MESSAGES.get(0).contains("Maximum Heap Size"));

        File saved = save(name, "after-refusal");
        assertArrayEquals(Files.readAllBytes(file.toPath()), savedCorrelationFile(saved, name));
        assertRecordedFolder(structure, name);
        assertEquals(Boolean.TRUE, savedSticks());
        assertTrue("the refused load turned the sticks off", nma.isCorrelationToggleOn(structure));
    }

    /**
     * A click the computation's memory check refuses, with no correlations before it: a save writes the sticks off, as
     * the buttons show them, and no correlation file.
     */
    @Test
    public void aSaveAfterARefusedClickStoresTheSticksOff() throws Exception {
        String name = "refusedclick";
        Structure structure = aStructureWithNormalModes(name);
        freeHeap(0);
        Lookup.getDefault().lookup(StructureController.class).getActiveStructures().add(structure);

        SwingUtilities.invokeAndWait(() -> new CorrelationSticksFlow(nma).apply(Collections.singleton(structure), true,
                () -> {
                }));
        assertTrue("the refused computation was not told", ModalDriver.waitUntil(() -> RecordingDialogs.MESSAGES.size() == 1));
        assertTrue("the sticks stayed on after the refused click", ModalDriver.waitUntil(() -> !nma.isCorrelationToggleOn(structure)));

        File saved = save(name, "after-refused-click");
        assertEquals(Boolean.FALSE, savedSticks());
        assertEquals(null, savedCorrelationFile(saved, name));
        Lookup.getDefault().lookup(StructureController.class).getActiveStructures().remove(structure);
    }

    /**
     * A refused load, then a click the computation's memory check refuses: the sticks go off, and a save writes them
     * off beside the workspace's own correlation file, still as it was read.
     */
    @Test
    public void aSaveAfterARefusedLoadAndARefusedClickKeepsTheFileWithTheSticksOff() throws Exception {
        String name = "keptclicked";
        Structure structure = aStructureWithNormalModes(name);
        File file = correlationFile(name, matrix(structure));
        SwingUtilities.invokeAndWait(() -> nma.setCorrelationStickBooleanStructMap(structure, true));
        freeHeap(0);
        nma.loadCorrelationFileFromWs(file, structure);
        assertTrue("the refused load was not told", ModalDriver.waitUntil(() -> RecordingDialogs.MESSAGES.size() == 1));
        Lookup.getDefault().lookup(StructureController.class).getActiveStructures().add(structure);

        SwingUtilities.invokeAndWait(() -> new CorrelationSticksFlow(nma).apply(Collections.singleton(structure), true,
                () -> {
                }));
        assertTrue("the refused computation was not told: " + RecordingDialogs.MESSAGES,
                ModalDriver.waitUntil(() -> RecordingDialogs.MESSAGES.size() == 2));
        assertTrue(RecordingDialogs.MESSAGES.get(1), RecordingDialogs.MESSAGES.get(1).contains("The correlations of " + name));
        assertTrue("the sticks stayed on after the refused click", ModalDriver.waitUntil(() -> !nma.isCorrelationToggleOn(structure)));

        File saved = save(name, "after-click");
        assertArrayEquals(Files.readAllBytes(file.toPath()), savedCorrelationFile(saved, name));
        assertRecordedFolder(structure, name);
        assertEquals(Boolean.FALSE, savedSticks());
        Lookup.getDefault().lookup(StructureController.class).getActiveStructures().remove(structure);
    }

    /** A save after a failed load writes the workspace's own correlation file, as it was read. */
    @Test
    public void aSaveAfterAFailedLoadWritesTheWorkspacesOwnFile() throws Exception {
        String name = "keptfailed";
        Structure structure = aStructureWithNormalModes(name);
        List<String> lines = matrix(structure);
        lines.set(3, lines.get(3).replaceAll(" [^ ]+ true$", " 0.9 true"));
        File file = correlationFile(name, lines);

        nma.loadCorrelationFileFromWs(file, structure);
        assertTrue("the failed load was not told", ModalDriver.waitUntil(() -> !RecordingDialogs.MESSAGES.isEmpty()));
        assertTrue(RecordingDialogs.MESSAGES.get(0), RecordingDialogs.MESSAGES.get(0).contains("one way"));

        File saved = save(name, "after-failure");
        assertArrayEquals(Files.readAllBytes(file.toPath()), savedCorrelationFile(saved, name));
        assertRecordedFolder(structure, name);
        assertEquals(1, savedFromTheWorkspacesFile(name));
    }

    /**
     * A save while the load runs writes the workspace's own file; once the load has published, a save exports the
     * loaded correlations.
     */
    @Test
    public void aSaveWhileTheLoadRunsKeepsTheFile() throws Exception {
        String name = "keptrunning";
        Structure structure = aStructureWithNormalModes(name);
        File file = correlationFile(name, matrix(structure));
        Controller.held = new CountDownLatch(1);
        Controller.hold = new CountDownLatch(1);

        nma.loadCorrelationFileFromWs(file, structure);
        assertTrue("the load did not start", Controller.held.await(ModalDriver.WAIT_MS, TimeUnit.MILLISECONDS));

        File whileRunning = save(name, "while-running");
        assertArrayEquals(Files.readAllBytes(file.toPath()), savedCorrelationFile(whileRunning, name));
        assertRecordedFolder(structure, name);
        assertEquals(1, savedFromTheWorkspacesFile(name));

        Controller.hold.countDown();
        assertTrue("the load did not publish: " + RecordingDialogs.MESSAGES,
                ModalDriver.waitUntil(() -> nma.hasCorrelations(structure)));
        File afterPublish = save(name, "after-publish");
        assertNotNull("the published correlations were not saved", savedCorrelationFile(afterPublish, name));
        assertRecordedFolder(structure, name);
        assertEquals("the save after the publish wrote the workspace's file again", 1, savedFromTheWorkspacesFile(name));
        assertTrue(RecordingDialogs.MESSAGES.isEmpty());
    }

    /** A structure read from a PDB file of three residues, with eight normal modes over them, computed for chain A. */
    private static Structure aStructureWithNormalModes(String name) throws Exception {
        File pdb = RoundTrip.writePdb(new File(RoundTrip.folder(name + "/structures"), name + ".pdb"), false, 0);
        Structure structure = RoundTrip.open(pdb, name);
        int residues = structure.getResidues().size();
        NMAResult result = new NMAResult(structure.getId(), structure);
        NMAs nmas = new NMAs(structure.getId(), result, ModeType.COMPUTED);
        result.setNMAs(nmas);
        ArrayList<Double> eigenvalues = new ArrayList<>();
        for (int m = 0; m < 8; m++) {
            NMA mode = new NMA(m, m, nmas);
            double[] vectors = new double[3 * residues];
            for (int r = 0; r < residues; r++) {
                for (int k = 0; k < 3; k++) {
                    vectors[3 * r + k] = Math.sin(0.7 * (r + 1) * (m + 1) + 1.3 * k + 0.2 * m);
                }
            }
            mode.initModeArrayFromVectors(vectors);
            mode.setIsVibrational(Boolean.TRUE);
            nmas.add(mode);
            eigenvalues.add(m < 6 ? 1e-8 : 0.8 + 1.5 * (m - 6));
        }
        nmas.setEigenvalues(eigenvalues);
        nmas.setComputedForChainList(CHAINS);
        latestResults().put(structure, result);
        nma.setTempComputedForChainListByStruct(structure, CHAINS);
        return structure;
    }

    @SuppressWarnings("unchecked")
    private static Map<Structure, NMAResult> latestResults() throws ReflectiveOperationException {
        Field field = NMAController.class.getDeclaredField("latestCompletedNMAResultMap");
        field.setAccessible(true);
        return (Map<Structure, NMAResult>) field.get(nma);
    }

    /** Every pair of the structure's residues, by id, row by row, as the writer writes them. */
    private static List<String> matrix(Structure structure) {
        List<String> lines = new ArrayList<>();
        List<Residue> residues = structure.getResidues();
        for (int i = 0; i < residues.size(); i++) {
            for (int j = 0; j < residues.size(); j++) {
                double value = i == j ? 1.0 : 0.1 * (i + j) - 0.25;
                lines.add(residues.get(i).getId() + " " + residues.get(j).getId() + " "
                        + String.format(Locale.ROOT, "%.4f", value) + " true");
            }
        }
        return lines;
    }

    /** The workspace's correlation file, where a load moved its data to. */
    private static File correlationFile(String name, List<String> lines) throws Exception {
        File file = new File(RoundTrip.folder(name + "/caver3/" + name + "_20261026120000"), name + "_corr.dat");
        List<String> text = new ArrayList<>(Arrays.asList(
                "# Cross-correlation matrix of normal modes from NMAnalyst",
                "# Matrix size: " + (int) Math.round(Math.sqrt(lines.size())),
                "# Format: Residue1 Residue2 CorrelationValue within8Angstroms"));
        text.addAll(lines);
        Files.write(file.toPath(), text);
        return file;
    }

    /** Saves the session's workspace, with the NMAController as a member after the loader. */
    private static File save(String name, String label) throws Exception {
        File target = new File(RoundTrip.folder("saved"), name + "-" + label + ".cws");
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(nma);
        try {
            assertTrue("the save failed:\n" + RoundTrip.linesWith("rror"), RoundTrip.workspace.save(target, false, true));
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(nma);
        }
        return target;
    }

    /** The structure's correlation file in the saved workspace's data, or null. */
    private static byte[] savedCorrelationFile(File cws, String name) throws Exception {
        byte[] data = member(Files.readAllBytes(cws.toPath()), "data");
        assertNotNull("the workspace has no data", data);
        return member(data, name + "/" + name + "_corr.dat");
    }

    /** The saved structure's correlations name the folder the save wrote them to. */
    private static void assertRecordedFolder(Structure structure, String name) {
        StorableNMAResultsAndActiveModes saved = (StorableNMAResultsAndActiveModes) nma.saved;
        assertNotNull(saved);
        assertEquals(1, saved.correlations.size());
        StorableCorrelations correlations = saved.correlations.values().iterator().next();
        assertNotNull("the save recorded no folder for the correlations", correlations.computationDirectory);
        assertTrue(correlations.computationDirectory.getName(), correlations.computationDirectory.getName().startsWith(name + "_"));
        assertNotNull(correlations.relativeComputationPath);
    }

    private static int savedFromTheWorkspacesFile(String name) {
        int count = 0;
        for (String line : RoundTrip.log.lines) {
            if (line.contains("Saved the workspace correlation file of " + name + ",")) {
                count++;
            }
        }
        return count;
    }

    private static byte[] member(byte[] zip, String name) throws Exception {
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null;) {
                if (e.getName().equals(name) || e.getName().endsWith("/" + name)) {
                    return readAll(in);
                }
            }
        }
        return null;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) > 0;) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }
}
