package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.FastAtomPositions;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

/**
 * "Select distance cutoff" in the correlation window expands the active selection to the residues
 * near it; the tooltip says "include residues within the distance threshold" and the slider runs
 * from 1 to 10 A.
 *
 * <p><b>WHY THIS EXISTS.</b> The rule that decides which residues are kept was copied from the
 * tunnel sphere-shell rule ({@code NMAController.compSphereVecLocal}: atoms from the sphere surface
 * to 2.8 A outside it) with the comparison turned round, so it kept atoms from 2.8 A INSIDE the
 * cutoff up to the cutoff. Everything closer than (cutoff - 2.8 A) to a selected atom fell in the
 * hole. At the 5 A the rule was first written for, the hole is 2.2 A deep and holds little more than
 * bonded neighbours; at 10 A it is 7.2 A deep, and a small selection loses itself and its closest
 * contacts.</p>
 *
 * <p>Headless, real classes: the real {@code CorrelationTopComponent.findAndAddAtomsWithinDistance}
 * is called for every selected atom, as {@code distanceCutoffJButtonActionPerformed} calls it. The
 * window's constructor is skipped (Unsafe.allocateInstance) because it needs the controllers and a
 * window system; the method reads only its arguments.</p>
 */
public class CorrelationDistanceCutoffTest {

    /** The slider's own bounds, {@code distanceSelectionSlider.setMinimum(1)} and {@code setMaximum(10)}. */
    private static final int SLIDER_MIN = 1;
    private static final int SLIDER_MAX = 10;

    /**
     * One single-atom glycine per distance from the origin, along +x. Every value is exactly
     * representable, so a residue AT the cutoff is at the cutoff.
     */
    private static final float[] DISTANCES = {0f, 1.5f, 3f, 4.5f, 6f, 7f, 9f, 10f, 10.5f, 12f};

    private Structure structure;
    private Chain chain;
    private Map<Atom, Vector3f> home;
    private CorrelationTopComponent window;
    private Method findAndAdd;

    @Before
    public void buildFixture() throws Exception {
        structure = new Structure();
        chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);
        home = new LinkedHashMap<>();

        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        window = (CorrelationTopComponent) ((sun.misc.Unsafe) f.get(null))
                .allocateInstance(CorrelationTopComponent.class);
        findAndAdd = CorrelationTopComponent.class.getDeclaredMethod("findAndAddAtomsWithinDistance",
                Atom.class, Structure.class, Set.class, double.class);
        findAndAdd.setAccessible(true);
    }

    /**
     * The rule itself, at every value the slider can take: a residue is kept exactly when one of its
     * atoms lies within the cutoff of a selected atom. Before the fix this held at 1 and 2 A only.
     */
    @Test
    public void atEverySliderValueTheKeptResiduesAreExactlyThoseWithinTheCutoff() throws Exception {
        List<Residue> line = new ArrayList<>();
        for (float d : DISTANCES) {
            line.add(newResidue("GLY", new Vector3f(d, 0f, 0f)));
        }
        Residue selected = line.get(0);

        StringBuilder wrong = new StringBuilder();
        for (int cutoff = SLIDER_MIN; cutoff <= SLIDER_MAX; cutoff++) {
            Set<Float> expected = new TreeSet<>();
            for (float d : DISTANCES) {
                if (d <= cutoff) {
                    expected.add(d);
                }
            }
            Set<Float> kept = new TreeSet<>();
            for (Residue r : expand(selected, cutoff)) {
                kept.add(DISTANCES[line.indexOf(r)]);
            }
            if (!expected.equals(kept)) {
                wrong.append("\n  cutoff ").append(cutoff).append(" A: expected the residues at ")
                        .append(expected).append(" A, kept those at ").append(kept).append(" A");
            }
        }
        assertEquals("cutoffs at which the kept residues are not those within the cutoff", "", wrong.toString());
    }

    /**
     * What the hole looks like to the user: a glycine selected on its own and expanded by 10 A is
     * missing from its own expansion, and so is the neighbour packed against it. All their atoms
     * are closer than 7.2 A to every selected atom.
     */
    @Test
    public void aSmallSelectionExpandedByTenAngstromKeepsItselfAndItsClosestContact() throws Exception {
        Residue selected = newResidue("GLY",
                new Vector3f(0f, 0f, 0f), new Vector3f(1.46f, 0f, 0f),
                new Vector3f(2.0f, 1.4f, 0f), new Vector3f(1.3f, 2.4f, 0f));
        Residue contact = newResidue("ALA",
                new Vector3f(0f, 0f, 4f), new Vector3f(1.46f, 0f, 4f), new Vector3f(2.0f, 1.4f, 4f));
        Residue shell = newResidue("ALA", new Vector3f(0f, 0f, 9f));
        Residue beyond = newResidue("ALA", new Vector3f(0f, 0f, 14f));

        Set<Residue> kept = expand(selected, 10);

        assertTrue("the residue in the 7.2 to 10 A band is kept (it was before the fix too)",
                kept.contains(shell));
        assertFalse("a residue 14 A from the selection is not kept", kept.contains(beyond));
        assertTrue("the selected residue is missing from its own 10 A expansion", kept.contains(selected));
        assertTrue("a residue 4 A from the selection is missing from its 10 A expansion",
                kept.contains(contact));
    }

    /** The upper bound is the cutoff: the fix must not widen the selection. */
    @Test
    public void aResidueBeyondTheCutoffIsNeverKept() throws Exception {
        Residue selected = newResidue("GLY", new Vector3f(0f, 0f, 0f));
        Residue justOutside = newResidue("GLY", new Vector3f(5.01f, 0f, 0f));
        Residue farAway = newResidue("GLY", new Vector3f(30f, 0f, 0f));

        Set<Residue> kept = expand(selected, 5);

        assertFalse("5.01 A is outside a 5 A cutoff", kept.contains(justOutside));
        assertFalse("30 A is outside a 5 A cutoff", kept.contains(farAway));
    }

    /** Only the twenty standard amino acids are candidates; that part of the rule is unchanged. */
    @Test
    public void aNonStandardResidueInsideTheCutoffIsNotKept() throws Exception {
        Residue selected = newResidue("GLY", new Vector3f(0f, 0f, 0f));
        Residue heme = newResidue("HEM", new Vector3f(1.5f, 0f, 0f));

        assertFalse(expand(selected, 2).contains(heme));
    }

    /** The button's own loop: one call of the real method per atom of the selection. */
    private Set<Residue> expand(Residue selected, int cutoff) throws Exception {
        placeAtoms();
        Set<Residue> kept = new HashSet<>();
        for (Atom atom : selected.getAtoms()) {
            findAndAdd.invoke(window, atom, structure, kept, (double) cutoff);
        }
        return kept;
    }

    private Residue newResidue(String identifier, Vector3f... atomPositions) {
        Residue residue = new Residue();
        residue.setSequenceNumber(chain.getResidues().size() + 1);
        residue.setIdentifier(identifier);
        residue.setChain(chain);
        chain.addResidue(residue);
        structure.addResidue(residue);
        for (Vector3f position : atomPositions) {
            Atom atom = new Atom();
            atom.setName("C" + residue.getAtoms().size());
            atom.setElement((byte) 6);
            residue.addAtom(atom);      // assigns the internal id and registers the atom
            home.put(atom, position);
        }
        return residue;
    }

    /** One snapshot holding every atom's position, indexed by the generated atom id. */
    private void placeAtoms() {
        Vector3f[] frame = new Vector3f[home.size()];
        for (Map.Entry<Atom, Vector3f> e : home.entrySet()) {
            frame[e.getKey().getId()] = e.getValue();
        }
        FastAtomPositions positions = new FastAtomPositions();
        positions.addSnapshot(new ArrayList<>(Arrays.asList(frame)));
        structure.setAtomPositions(positions);
        structure.refreshAllAtoms();
    }
}
