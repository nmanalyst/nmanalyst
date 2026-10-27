package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.FastAtomPositions;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A correlation computation's memory check counts the residues the computation puts in its matrix, its chains' amino
 * acids, as the load's check does; before, it counted every residue of the structure, waters and ligands included.
 * <p>
 * The application's controller, on a structure built as the threshold tests' fixture builds them; the heap's figures
 * are the estimate's hooks.
 */
public class CorrelationComputationMemoryTest {

    private static final long MB = 1024L * 1024L;

    private final List<Structure> made = new ArrayList<>();
    private LongSupplier availableHeap;
    private LongSupplier maximumHeap;
    private Runnable collectGarbage;

    @BeforeClass
    public static void installServices() throws Exception {
        CorrelationPairsFixture.install();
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
}
