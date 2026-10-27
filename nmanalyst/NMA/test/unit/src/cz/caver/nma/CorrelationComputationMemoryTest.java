package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.FastAtomPositions;
import java.awt.Dialog;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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
 * A correlation computation's memory check counts the residues the computation puts in its matrix, its chains' amino
 * acids, as the load's check does; before, it counted every residue of the structure, waters and ligands included. A
 * computation request the check refuses says so in one dialog naming every refused structure with the check's
 * figures; a request that fits shows none.
 * <p>
 * The application's controller and computation, on structures of the threshold tests' fixture, made active as a user
 * selects them; the heap's figures are the estimate's hooks; dialogs recorded, none shown.
 */
public class CorrelationComputationMemoryTest {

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

    private static final long MB = 1024L * 1024L;

    private final List<Structure> made = new ArrayList<>();
    private LongSupplier availableHeap;
    private LongSupplier maximumHeap;
    private Runnable collectGarbage;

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
        CorrelationMemoryEstimate.collectGarbage = () -> {
        };
        CorrelationMemoryEstimate.maximumHeap = () -> 4096 * MB;
        RecordingDialogs.MESSAGES.clear();
    }

    @After
    public void putThemBack() {
        CorrelationMemoryEstimate.availableHeap = availableHeap;
        CorrelationMemoryEstimate.maximumHeap = maximumHeap;
        CorrelationMemoryEstimate.collectGarbage = collectGarbage;
        structures().getActiveStructures().removeAll(made);
        for (Structure each : made) {
            CorrelationPairsFixture.forget(each);
        }
    }

    private static StructureController structures() {
        return Lookup.getDefault().lookup(StructureController.class);
    }

    /** A helix of five alanines in chain A, with its normal modes, made active. */
    private Structure activeHelix() throws Exception {
        Structure structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(5),
                Collections.<Integer>emptySet());
        made.add(structure);
        CorrelationPairsFixture.modes(structure);
        structures().getActiveStructures().add(structure);
        return structure;
    }

    /**
     * Chain A of five alanines, three waters and a heme, as a structure file brings them, with normal modes over its
     * residues.
     */
    private Structure withWatersAndALigand() throws Exception {
        String[] names = {"ALA", "ALA", "ALA", "ALA", "ALA", "HOH", "HOH", "HOH", "HEM"};
        String[] atoms = {"CA", "CA", "CA", "CA", "CA", "O", "O", "O", "FE"};
        byte[] elements = {6, 6, 6, 6, 6, 8, 8, 8, 26};
        Structure structure = new Structure();
        structure.setId(9600 + made.size());
        structure.setName("waters" + structure.getId());
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);
        List<Vector3f> frame = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            Residue residue = new Residue();
            residue.setSequenceNumber(i + 1);
            residue.setIdentifier(names[i]);
            residue.setChain(chain);
            chain.addResidue(residue);
            Atom atom = new Atom();
            atom.setName(atoms[i]);
            atom.setElement(elements[i]);
            residue.addAtom(atom);
            if (i < 5) {
                atom.setAlphaCarbon(true);
            }
            frame.add(atom.getId(), new Vector3f(3.8f * i, 0f, 0f));
        }
        FastAtomPositions positions = new FastAtomPositions();
        positions.addSnapshot(frame);
        structure.setAtomPositions(positions);
        structure.refreshAllAtoms();
        made.add(structure);
        CorrelationPairsFixture.modes(structure);
        return structure;
    }

    private static Object call(String name, Class<?>[] types, Object... arguments) throws Exception {
        Method m = NMAController.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(CorrelationPairsFixture.controller, arguments);
    }

    /** Lets the event thread run what was posted to it, twice over. */
    private static void flushEventThread() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    /**
     * Five alanines, three waters and a heme: the matrix holds 25 pairs, not 81, so a heap that holds 25 is enough,
     * and a heap a byte short of it is refused naming 25 pairs.
     */
    @Test
    public void theCheckCountsTheComputedAminoAcidsOnly() throws Exception {
        Structure structure = withWatersAndALigand();
        assertEquals(9, structure.getResidueCount());

        CorrelationMemoryEstimate.availableHeap = () -> CorrelationMemoryEstimate.requiredBytes(25);
        assertTrue("a heap for the 25 pairs of the amino acids was refused",
                (Boolean) call("hasEnoughMemoryForComputation", new Class<?>[]{Structure.class}, structure));

        CorrelationMemoryEstimate.availableHeap = () -> CorrelationMemoryEstimate.requiredBytes(25) - 1;
        String refusal = (String) call("memoryRefusalForComputation", new Class<?>[]{Structure.class, List.class},
                structure, CorrelationPairsFixture.CHAINS);
        assertTrue(refusal, refusal.startsWith("The correlations of " + structure.getName() + " (25 pairs of residues)"));
    }

    /** A request whose two structures the check refuses: one dialog, naming both with the check's figures. */
    @Test
    public void aRequestWithTwoRefusedStructuresShowsOneDialog() throws Exception {
        Structure first = activeHelix();
        Structure second = activeHelix();
        CorrelationMemoryEstimate.availableHeap = () -> 0L;
        Map<Structure, List<String>> request = new LinkedHashMap<>();
        request.put(first, CorrelationPairsFixture.CHAINS);
        request.put(second, CorrelationPairsFixture.CHAINS);

        CorrelationPairsFixture.controller.computeCorrelationsForChains(request, () -> {
        }).get(60, TimeUnit.SECONDS);
        long end = System.currentTimeMillis() + 10_000;
        while (RecordingDialogs.MESSAGES.isEmpty() && System.currentTimeMillis() < end) {
            flushEventThread();
            Thread.sleep(20);
        }
        flushEventThread();

        assertEquals(RecordingDialogs.MESSAGES.toString(), 1, RecordingDialogs.MESSAGES.size());
        String message = RecordingDialogs.MESSAGES.get(0);
        // the dialog's title says the correlations were not computed; the message does not say it again
        assertTrue(message, message.startsWith("The correlations of "));
        assertFalse(message, message.contains("not computed"));
        for (Structure refused : new Structure[]{first, second}) {
            assertTrue(message, message.contains("The correlations of " + refused.getName()
                    + " (25 pairs of residues) need about 0 MB of memory (1,800 bytes per pair x 1.5), but only 0 MB of"
                    + " the 4,096 MB maximum is free. Raise the Maximum Heap Size (File > Application Settings >"
                    + " General) and start NMAnalyst again."));
        }
        assertTrue(CorrelationPairsFixture.chartResults(first).isEmpty());
        assertTrue(CorrelationPairsFixture.chartResults(second).isEmpty());
    }

    /** A request that fits: the correlations are computed, and no dialog shows. */
    @Test
    public void aRequestThatFitsShowsNoDialog() throws Exception {
        Structure structure = activeHelix();
        CorrelationMemoryEstimate.availableHeap = () -> 4096 * MB;

        CorrelationPairsFixture.controller.computeCorrelationsForChains(
                Collections.singletonMap(structure, CorrelationPairsFixture.CHAINS), () -> {
        }).get(60, TimeUnit.SECONDS);
        flushEventThread();

        assertTrue(RecordingDialogs.MESSAGES.toString(), RecordingDialogs.MESSAGES.isEmpty());
        assertFalse("the correlations were not computed", CorrelationPairsFixture.chartResults(structure).isEmpty());
        assertNull(call("memoryRefusalForComputation", new Class<?>[]{Structure.class, List.class},
                structure, CorrelationPairsFixture.CHAINS));
    }
}
