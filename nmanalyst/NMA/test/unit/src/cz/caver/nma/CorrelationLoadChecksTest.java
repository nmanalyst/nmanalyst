package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import java.awt.Dialog;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/**
 * A correlation file is loaded whole or not at all: the loader reads it into structures of its own, checks the whole
 * set, and hands it back for the controller to publish, which it does only for the structure's newest load of a
 * structure still loaded. A file that fails a check, or a matrix the heap cannot hold, leaves nothing behind, and a
 * workspace load that fails says why in a message.
 * <p>
 * The real loader on files laid out as the writer lays them out, on structures of the threshold tests' fixture; the
 * application's controller. The heap's figures are the estimate's hooks where a test sets them.
 */
public class CorrelationLoadChecksTest {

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

    /** A render manager that cannot show a matrix. */
    static final class FailingRenderManager extends RenderManager {

        @Override
        public boolean isStructureRenderingTypePresent(RenderingType type) {
            return false;
        }

        @Override
        public void activateStructureRenderingType(Structure structure, RenderingType renderingType) {
            throw new IllegalStateException("no display in this test");
        }

        @Override
        public void deactivateStructureRenderingType(Structure structure, RenderingType renderingType) {
        }
    }

    private static final long MB = 1024L * 1024L;

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private final List<Structure> made = new ArrayList<>();
    private LongSupplier availableHeap;
    private LongSupplier maximumHeap;
    private Runnable collectGarbage;

    /** The stand-in window manager runs what waits for the window system on the event thread at once. */
    @BeforeClass
    public static void installServices() throws Exception {
        CorrelationPairsFixture.install(RecordingDialogs.class, StubWindowManager.class);
    }

    @AfterClass
    public static void removeTheHome() {
        CorrelationPairsFixture.uninstall();
    }

    @Before
    public void keepTheHeapHooks() {
        availableHeap = CorrelationMemoryEstimate.availableHeap;
        maximumHeap = CorrelationMemoryEstimate.maximumHeap;
        collectGarbage = CorrelationMemoryEstimate.collectGarbage;
        RecordingDialogs.MESSAGES.clear();
    }

    @After
    public void putThemBack() {
        CorrelationMemoryEstimate.availableHeap = availableHeap;
        CorrelationMemoryEstimate.maximumHeap = maximumHeap;
        CorrelationMemoryEstimate.collectGarbage = collectGarbage;
        for (Structure each : made) {
            CorrelationPairsFixture.forget(each);
        }
    }

    /** A helix of the given residues of chain A, with its normal modes. */
    private Structure structure(int residues) throws Exception {
        Structure structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(residues),
                Collections.<Integer>emptySet());
        made.add(structure);
        CorrelationPairsFixture.modes(structure);
        return structure;
    }

    /** Every pair of the residues once, row by row, each at a value of its own, the same both ways. */
    private static List<String> matrix(int residues) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < residues; i++) {
            for (int j = 0; j < residues; j++) {
                lines.add(i + " " + j + " " + value(i, j) + " true");
            }
        }
        return lines;
    }

    private static String value(int i, int j) {
        return i == j ? "1.0" : String.format(Locale.ROOT, "%.4f", ((i * j + i + j) % 199) / 99.0 - 1.0);
    }

    private File file(String name, int residues, List<String> lines) throws Exception {
        return CorrelationPairsFixture.rawFile(folder.getRoot(), name, residues, lines);
    }

    private static CorrelationLoader.Loaded load(Structure structure, File file, CorrelationLoader.Control control)
            throws Exception {
        return new CorrelationLoader().load(structure, file, control).get(120, TimeUnit.SECONDS);
    }

    /** The reason the load of the file ended without a heat map. */
    private static CorrelationLoadException failure(Structure structure, File file, CorrelationLoader.Control control)
            throws Exception {
        try {
            load(structure, file, control);
        } catch (ExecutionException ex) {
            assertTrue("the load failed otherwise: " + ex.getCause(), ex.getCause() instanceof CorrelationLoadException);
            return (CorrelationLoadException) ex.getCause();
        }
        fail("the load of " + file.getName() + " did not fail");
        return null;
    }

    private static CorrelationLoadException refused(Structure structure, File file) throws Exception {
        CorrelationLoadException refusal = failure(structure, file, () -> true);
        assertEquals(CorrelationLoadException.Kind.FAILED, refusal.getKind());
        assertTrue(refusal.getMessage(), refusal.getMessage().startsWith(
                "The correlations of " + structure.getName() + " were not loaded: "));
        return refusal;
    }

    private static void assertNothingStored(Structure structure) {
        assertEquals("the controller holds correlations of " + structure.getName(),
                Collections.emptySet(), CorrelationPairsFixture.chartResults(structure));
    }

    private static void waitUntil(String what, java.util.function.BooleanSupplier condition) throws Exception {
        long end = System.currentTimeMillis() + 60_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > end) {
                fail("not within a minute: " + what);
            }
            Thread.sleep(20);
        }
    }

    @Test
    public void theWholeMatrixLoadsAndIsPublishedOnce() throws Exception {
        Structure structure = structure(5);
        File file = file("whole_corr.dat", 5, matrix(5));
        long generation = CorrelationPairsFixture.controller.nextCorrelationGeneration(structure);

        CorrelationLoader.Loaded loaded = load(structure, file,
                () -> CorrelationPairsFixture.controller.isCurrentCorrelationGeneration(structure, generation));
        assertNothingStored(structure);
        CorrelationPairsFixture.controller.publishLoadedCorrelations(loaded, generation);

        assertEquals(25, loaded.dataset.size());
        NMAResult result = CorrelationPairsFixture.controller.getLatestCompletedNMAResultByStructure(structure).get();
        assertEquals(Double.parseDouble(value(1, 3)), CorrelationPairsFixture.corrMapValue(result,
                structure.getResidues().get(1), structure.getResidues().get(3)), 1e-6);
        assertEquals(1, CorrelationPairsFixture.chartResults(structure).size());
        assertTrue(RecordingDialogs.MESSAGES.isEmpty());
    }

    @Test
    public void aMissingPairIsRefusedAndNamed() throws Exception {
        Structure structure = structure(5);
        List<String> lines = matrix(5);
        lines.remove(2 * 5 + 3);

        assertEquals("The correlations of " + structure.getName() + " were not loaded: 1 of the 25 pairs of its 5"
                + " residues are missing, the first that of ALA 3 (chain A) and ALA 4 (chain A).",
                refused(structure, file("missing_corr.dat", 5, lines)).getMessage());
        assertNothingStored(structure);
    }

    @Test
    public void aRepeatedPairIsRefused() throws Exception {
        Structure structure = structure(5);
        List<String> lines = matrix(5);
        lines.add("1 2 " + value(1, 2) + " true");

        assertTrue(refused(structure, file("repeated_corr.dat", 5, lines)).getMessage()
                .endsWith("the pair of ALA 2 (chain A) and ALA 3 (chain A) appears twice."));
        assertNothingStored(structure);
    }

    @Test
    public void aResidueTheStructureHasNotIsRefused() throws Exception {
        Structure structure = structure(5);
        List<String> lines = matrix(5);
        lines.set(24, "4 7 1.0 true");

        assertTrue(refused(structure, file("unknown_corr.dat", 5, lines)).getMessage()
                .endsWith("the file names residue id 7 (line 25 of its pairs), which " + structure.getName()
                        + " does not have."));
        assertNothingStored(structure);
    }

    @Test
    public void aPairOfTwoValuesIsRefused() throws Exception {
        Structure structure = structure(5);
        List<String> lines = matrix(5);
        lines.set(2 * 5, "2 0 0.9 true");

        assertTrue(refused(structure, file("asymmetric_corr.dat", 5, lines)).getMessage()
                .endsWith("ALA 1 (chain A) and ALA 3 (chain A) have " + Float.parseFloat(value(0, 2))
                        + " one way and 0.9 the other."));
        assertNothingStored(structure);
    }

    @Test
    public void aValueOutsideMinusOneAndOneIsRefused() throws Exception {
        for (String bad : new String[]{"1.5", "-1.2", "NaN"}) {
            Structure structure = structure(5);
            List<String> lines = matrix(5);
            lines.set(5 + 1, "1 1 " + bad + " true");

            assertTrue(bad, refused(structure, file("outside_corr.dat", 5, lines)).getMessage()
                    .endsWith("the value " + bad + " of ALA 2 (chain A) and ALA 2 (chain A) is not a correlation"
                            + " (finite, within -1 and 1)."));
            assertNothingStored(structure);
        }
    }

    /** A workspace load that fails says why, once, and the structure keeps no correlations. */
    @Test
    public void aWorkspaceLoadThatFailsSaysWhyInAMessage() throws Exception {
        Structure structure = structure(5);
        List<String> lines = matrix(5);
        lines.add("1 2 " + value(1, 2) + " true");
        File file = file("failed_corr.dat", 5, lines);

        CorrelationPairsFixture.controller.loadCorrelationFileFromWs(file, structure);
        waitUntil("a message", () -> !RecordingDialogs.MESSAGES.isEmpty());
        SwingUtilities.invokeAndWait(() -> {
        });

        assertEquals(Collections.singletonList("The correlations of " + structure.getName() + " were not loaded:"
                + " the pair of ALA 2 (chain A) and ALA 3 (chain A) appears twice."), RecordingDialogs.MESSAGES);
        assertNothingStored(structure);
    }

    @Test
    public void aWorkspaceLoadPublishesTheWholeMatrix() throws Exception {
        Structure structure = structure(5);
        File file = file("workspace_corr.dat", 5, matrix(5));

        CorrelationPairsFixture.controller.loadCorrelationFileFromWs(file, structure);
        waitUntil("the publish", () -> !CorrelationPairsFixture.chartResults(structure).isEmpty());
        SwingUtilities.invokeAndWait(() -> {
        });

        NMAResult result = CorrelationPairsFixture.controller.getLatestCompletedNMAResultByStructure(structure).get();
        assertEquals(Double.parseDouble(value(4, 2)), CorrelationPairsFixture.corrMapValue(result,
                structure.getResidues().get(4), structure.getResidues().get(2)), 1e-6);
        assertTrue(RecordingDialogs.MESSAGES.isEmpty());
    }

    /** A publish that fails before the matrix is stored leaves the controller's maps as they were, and says why. */
    @Test
    public void aPublishThatFailsBeforeTheMatrixIsStoredKeepsNothing() throws Exception {
        Structure structure = structure(5);
        File file = file("unstored_corr.dat", 5, matrix(5));
        long generation = CorrelationPairsFixture.controller.nextCorrelationGeneration(structure);
        CorrelationLoader.Loaded loaded = load(structure, file, () -> true);
        CorrelationLoader.Loaded ofChainB = new CorrelationLoader.Loaded(structure, file, Collections.singletonList("B"),
                loaded.dataset, loaded.correlationMap, loaded.positiveThresholdList, loaded.negativeThresholdList);

        CorrelationPairsFixture.controller.publishLoadedCorrelations(ofChainB, generation);

        assertNothingStored(structure);
        assertEquals(1, RecordingDialogs.MESSAGES.size());
        assertTrue(RecordingDialogs.MESSAGES.get(0), RecordingDialogs.MESSAGES.get(0).startsWith(
                "The correlations of " + structure.getName() + " were not loaded: "));
    }

    /** A publish that fails after the matrix is stored, in showing it, keeps the whole matrix and says so. */
    @Test
    public void aPublishThatFailsInShowingTheMatrixKeepsItWhole() throws Exception {
        Structure structure = structure(5);
        File file = file("unshown_corr.dat", 5, matrix(5));
        long generation = CorrelationPairsFixture.controller.nextCorrelationGeneration(structure);
        CorrelationLoader.Loaded loaded = load(structure, file, () -> true);
        Field renderManager = NMAController.class.getDeclaredField("renderManager");
        renderManager.setAccessible(true);
        Object quiet = renderManager.get(CorrelationPairsFixture.controller);
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        renderManager.set(CorrelationPairsFixture.controller,
                ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(FailingRenderManager.class));
        try {
            CorrelationPairsFixture.controller.publishLoadedCorrelations(loaded, generation);
        } finally {
            renderManager.set(CorrelationPairsFixture.controller, quiet);
        }

        assertEquals(Collections.singletonList("The correlations of " + structure.getName() + " were loaded, but"
                + " showing them failed: no display in this test"), RecordingDialogs.MESSAGES);
        NMAResult result = CorrelationPairsFixture.controller.getLatestCompletedNMAResultByStructure(structure).get();
        assertEquals(Double.parseDouble(value(1, 3)), CorrelationPairsFixture.corrMapValue(result,
                structure.getResidues().get(1), structure.getResidues().get(3)), 1e-6);
        assertEquals(1, CorrelationPairsFixture.chartResults(structure).size());
    }

    /** A newer load or computation of the structure's correlations stops the older load at its next batch. */
    @Test
    public void aNewerLoadStopsTheOlderOne() throws Exception {
        Structure structure = structure(5);
        File file = file("older_corr.dat", 5, matrix(5));
        long generation = CorrelationPairsFixture.controller.nextCorrelationGeneration(structure);

        CorrelationLoadException stopped = failure(structure, file, new CorrelationLoader.Control() {
            @Override
            public boolean stillWanted() {
                return CorrelationPairsFixture.controller.isCurrentCorrelationGeneration(structure, generation);
            }

            @Override
            public void batchRead(long lines, long expectedLines) {
                CorrelationPairsFixture.controller.nextCorrelationGeneration(structure);
            }
        });

        assertEquals(CorrelationLoadException.Kind.STALE, stopped.getKind());
        assertNothingStored(structure);
    }

    /** A load that finished after a newer one started is not published. */
    @Test
    public void aLoadReplacedBeforeItsPublishIsNotPublished() throws Exception {
        Structure structure = structure(5);
        File file = file("replaced_corr.dat", 5, matrix(5));
        long generation = CorrelationPairsFixture.controller.nextCorrelationGeneration(structure);
        CorrelationLoader.Loaded loaded = load(structure, file,
                () -> CorrelationPairsFixture.controller.isCurrentCorrelationGeneration(structure, generation));

        CorrelationPairsFixture.controller.nextCorrelationGeneration(structure);
        CorrelationPairsFixture.controller.publishLoadedCorrelations(loaded, generation);

        assertNothingStored(structure);
    }

    /** A structure removed during its load gets nothing: the load stops, and its result is not published. */
    @Test
    public void aRemovedStructureGetsNoCorrelations() throws Exception {
        Structure structure = structure(5);
        File file = file("removed_corr.dat", 5, matrix(5));
        long generation = CorrelationPairsFixture.controller.nextCorrelationGeneration(structure);
        CorrelationLoader.Control wanted
                = () -> CorrelationPairsFixture.controller.isCurrentCorrelationGeneration(structure, generation);
        CorrelationLoader.Loaded loaded = load(structure, file, wanted);

        CorrelationPairsFixture.controller.markStructureRemoved(structure);

        assertEquals(CorrelationLoadException.Kind.STALE, failure(structure, file, wanted).getKind());
        CorrelationPairsFixture.controller.publishLoadedCorrelations(loaded, generation);
        assertNothingStored(structure);
    }

    /** The load reports every batch of lines it read, and a load no longer wanted stops at the next batch. */
    @Test
    public void everyBatchIsReportedAndALoadStopsAtTheNextOne() throws Exception {
        Structure structure = structure(230);
        File file = CorrelationPairsFixture.file(folder.getRoot(), "batches_corr.dat", 230);
        List<String> batches = new CopyOnWriteArrayList<>();
        CorrelationLoader.Control reporting = new CorrelationLoader.Control() {
            @Override
            public boolean stillWanted() {
                return true;
            }

            @Override
            public void batchRead(long lines, long expectedLines) {
                batches.add(lines + "/" + expectedLines);
            }
        };

        assertEquals(230 * 230, load(structure, file, reporting).dataset.size());
        assertEquals(Arrays.asList(CorrelationLoader.BATCH_LINES + "/52900", "52900/52900"), batches);

        batches.clear();
        CorrelationLoadException stopped = failure(structure, file, new CorrelationLoader.Control() {
            @Override
            public boolean stillWanted() {
                return batches.isEmpty();
            }

            @Override
            public void batchRead(long lines, long expectedLines) {
                batches.add(lines + "/" + expectedLines);
            }
        });
        assertEquals(CorrelationLoadException.Kind.STALE, stopped.getKind());
        assertEquals(Collections.singletonList(CorrelationLoader.BATCH_LINES + "/52900"), batches);
        assertNothingStored(structure);
    }

    /**
     * A matrix the heap cannot give is refused before anything is built, after one garbage collection, with what it
     * needs, what is free, the maximum and the setting to raise.
     */
    @Test
    public void theMemoryGateRefusesWithItsFigures() throws Exception {
        Structure structure = structure(230);
        File file = CorrelationPairsFixture.file(folder.getRoot(), "gate_corr.dat", 230);
        AtomicInteger collections = new AtomicInteger();
        CorrelationMemoryEstimate.availableHeap = () -> 100 * MB;
        CorrelationMemoryEstimate.maximumHeap = () -> 4096 * MB;
        CorrelationMemoryEstimate.collectGarbage = collections::incrementAndGet;

        assertEquals("The correlations of " + structure.getName() + " (52,900 pairs of residues) need about 136 MB of"
                + " memory (1,800 bytes per pair x 1.5), but only 100 MB of the 4,096 MB maximum is free. Raise the"
                + " Maximum Heap Size (File > Application Settings > General) and start NMAnalyst again.",
                refusedByTheGate(structure, file).getMessage());
        assertEquals(1, collections.get());
        assertNothingStored(structure);
    }

    private static CorrelationLoadException refusedByTheGate(Structure structure, File file) throws Exception {
        CorrelationLoadException refusal = failure(structure, file, () -> true);
        assertEquals(CorrelationLoadException.Kind.FAILED, refusal.getKind());
        return refusal;
    }

    /** A matrix that fits, at once or after the collection, is loaded. */
    @Test
    public void aMatrixThatFitsIsNotRefused() throws Exception {
        Structure structure = structure(230);
        File file = CorrelationPairsFixture.file(folder.getRoot(), "fits_corr.dat", 230);
        AtomicInteger collections = new AtomicInteger();
        CorrelationMemoryEstimate.collectGarbage = collections::incrementAndGet;
        long required = CorrelationMemoryEstimate.requiredBytes(230 * 230);
        assertEquals(142_830_000L, required);

        CorrelationMemoryEstimate.availableHeap = () -> required;
        assertEquals(230 * 230, load(structure, file, () -> true).dataset.size());
        assertEquals(0, collections.get());

        AtomicInteger asked = new AtomicInteger();
        CorrelationMemoryEstimate.availableHeap = () -> asked.incrementAndGet() == 1 ? required - 1 : required;
        assertEquals(230 * 230, load(structure, file, () -> true).dataset.size());
        assertEquals(1, collections.get());
    }

    /** The computation of correlations is let through on the same figures as a load. */
    @Test
    public void theComputationTakesTheSameFigures() throws Exception {
        Structure structure = structure(230);
        CorrelationMemoryEstimate.collectGarbage = () -> {
        };
        Method enough = NMAController.class.getDeclaredMethod("hasEnoughMemoryForComputation", Structure.class);
        enough.setAccessible(true);
        long required = CorrelationMemoryEstimate.requiredBytes(230 * 230);

        CorrelationMemoryEstimate.availableHeap = () -> required - 1;
        assertFalse((Boolean) enough.invoke(CorrelationPairsFixture.controller, structure));
        CorrelationMemoryEstimate.availableHeap = () -> required;
        assertTrue((Boolean) enough.invoke(CorrelationPairsFixture.controller, structure));
    }

    /**
     * A build that runs out of memory fails the load with the memory message; what it built is gone, and the next
     * load works. (The error is thrown where the build reports a batch; a real one, in a small heap, is the round's
     * check outside the suite.)
     */
    @Test
    public void runningOutOfMemoryFailsTheLoadWithTheMemoryMessage() throws Exception {
        Structure structure = structure(5);
        File file = file("memory_corr.dat", 5, matrix(5));

        CorrelationLoadException failed = failure(structure, file, new CorrelationLoader.Control() {
            @Override
            public boolean stillWanted() {
                return true;
            }

            @Override
            public void batchRead(long lines, long expectedLines) {
                throw new OutOfMemoryError("Java heap space");
            }
        });

        assertEquals(CorrelationLoadException.Kind.FAILED, failed.getKind());
        assertTrue(failed.getMessage(), failed.getMessage().startsWith("The correlations of " + structure.getName()
                + " (25 pairs of residues) ran out of memory while they were built"));
        assertTrue(failed.getMessage(), failed.getMessage().endsWith("Nothing was kept. Raise the Maximum Heap Size"
                + " (File > Application Settings > General) and start NMAnalyst again."));
        assertNothingStored(structure);
        assertEquals(25, load(structure, file, () -> true).dataset.size());
    }

    /** Any other error of the build ends the load with a message too: a load that never ends would leave the window waiting. */
    @Test
    public void anyOtherErrorEndsTheLoadWithAMessage() throws Exception {
        Structure structure = structure(5);
        File file = file("error_corr.dat", 5, matrix(5));

        CorrelationLoadException failed = failure(structure, file, new CorrelationLoader.Control() {
            @Override
            public boolean stillWanted() {
                return true;
            }

            @Override
            public void batchRead(long lines, long expectedLines) {
                throw new StackOverflowError();
            }
        });

        assertEquals(CorrelationLoadException.Kind.FAILED, failed.getKind());
        assertEquals("The correlations of " + structure.getName() + " could not be read from error_corr.dat:"
                + " java.lang.StackOverflowError", failed.getMessage());
        assertNothingStored(structure);
    }

    /** A thousand residues, a million pairs, are loaded whole within a minute. */
    @Test
    public void aThousandResiduesLoadWholeWithinAMinute() throws Exception {
        Structure structure = structure(1000);
        File file = file("thousand_corr.dat", 1000, matrix(1000));

        long start = System.nanoTime();
        CorrelationLoader.Loaded loaded = load(structure, file, () -> true);
        long seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start);

        CorrelationDataset heatMap = loaded.dataset;
        assertEquals(1_000_000, heatMap.size());
        assertEquals(1_000_000, heatMap.getDataItems().size());
        assertEquals(Float.parseFloat(value(998, 17)), CorrelationPairsFixture.heatMapValue(heatMap,
                structure.getResidues().get(998), structure.getResidues().get(17)), 0f);
        assertEquals(Double.parseDouble(value(17, 998)), loaded.correlationMap
                .get(structure.getResidues().get(17)).get(structure.getResidues().get(998)), 1e-6);
        assertTrue("the load took " + seconds + " s", seconds < 60);
    }
}
