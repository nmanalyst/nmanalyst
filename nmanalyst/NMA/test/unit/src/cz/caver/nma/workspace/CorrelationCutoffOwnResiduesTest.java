package cz.caver.nma.workspace;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationTopComponent;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import static org.junit.Assert.assertTrue;

/**
 * The correlation window's distance cut-off takes its reference atoms from the active selection's own atoms of the
 * active structure, and refuses, with a message, when the active selection holds none of them; so the residues it
 * selects are those near the active structure's own selected atoms, in that structure's own geometry. Two copies of
 * 1T3R's chain A, a and b: the same chain, residue numbers, per-structure ids and coordinates, each with its own matrix.
 * The cut-off is pressed as its button does (the window's own handler, on the event thread). Lines start with
 * "OWNCUTOFF|".
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class CorrelationCutoffOwnResiduesTest {

    private static final List<String> CHAINS = Collections.singletonList("A");
    private static final List<Structure> OPENED = new ArrayList<>();
    private static final List<GlobalSelection> MADE = new ArrayList<>();
    private static final String NONE_OF_A = "The active selection holds no residue of %s. Select residues of %s to use the distance cut-off.";
    /** The cut-off's distance in the tests, in A (the slider runs from 1 to 10). */
    private static final int CUTOFF = 5;
    private static Structure a, b;
    private static CorrelationTopComponent window;
    private static int cutoffBefore;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        RoundTrip.clearSession();
        a = open("owncutoff_a");
        b = open("owncutoff_b");
        for (Structure s : new Structure[]{a, b}) {
            CorrelationDataset ds = NetworkFixture.correlations(NetworkFixture.latest().get(s), CHAINS);
            SwingUtilities.invokeAndWait(() -> nma().processComputationResult(ds, s, CHAINS));
        }
        // the selection controller and the renderer know both structures, as in the application
        SelectionController sc = SelectionController.getDefault();
        for (Structure s : OPENED) {
            if (sc.getStructureSelections(s) == null) {
                sc.structureAdded(new com.caversoft.structure.controller.StructureEvent(CorrelationCutoffOwnResiduesTest.class, s));
            }
            renderables().putIfAbsent(s, new cz.caver.renderer.renderable.RenderableStructure(s));
        }
        AtomicReference<CorrelationTopComponent> w = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> w.set(new CorrelationTopComponent()));
        window = w.get();
        cutoffBefore = nma().getCorrelationFilterDistanceSelectionSlider();
        nma().setCorrelationFilterDistanceSelectionSlider(CUTOFF);
        only(a);
        assertTrue("a's and b's correlations are cached", own(a) != null && own(b) != null && own(a) != own(b));
    }

    @AfterClass
    @SuppressWarnings("unchecked")
    public static void uninstall() throws Exception {
        try {
            nma().setCorrelationFilterDistanceSelectionSlider(cutoffBefore);
            SelectionController sc = SelectionController.getDefault();
            SwingUtilities.invokeAndWait(() -> {
                for (GlobalSelection g : MADE) {
                    sc.removeSelection(g);
                }
                RoundTrip.structures.clearActiveStructures();
            });
            drain();
            if (window != null) {
                com.caversoft.structure.controller.StructureController st = org.openide.util.Lookup.getDefault()
                        .lookup(com.caversoft.structure.controller.StructureController.class);
                SwingUtilities.invokeAndWait(() -> {
                    st.removeStructureListener(window);
                    st.removeStructureActivityListener(window);
                    nma().removeListener(window);
                    sc.removeSelectionListener(window);
                    sc.removeSelectionActivityListener(window);
                });
                Field ml = com.caversoft.structure.controller.StructureController.class.getDeclaredField("structureModificationListeners");
                ml.setAccessible(true);
                ((List<Object>) ml.get(st)).remove(window);
            }
            for (Structure s : OPENED) {
                nma().getIsCorrelationMatrixFilteredMapByStruct().remove(s);
                try {
                    nma().getFilteredResiduesCorrMatrixByStructMap().remove(s);
                } catch (UnsupportedOperationException view) {
                    // an unmodifiable view: the flag above is enough
                }
                renderables().remove(s);
                if (RoundTrip.structures.getStructures().contains(s)) {
                    NetworkFixture.close(s);
                }
            }
            nma().setDataset(cz.caver.nma.NMADataType.CORRELATION, null);
            RoundTrip.clearSession();
        } finally {
            NetworkFixture.uninstall();
        }
    }

    // ------------------------------------------------------------------ helpers

    private static NMAController nma() {
        return NetworkFixture.nma;
    }

    private static Structure open(String name) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        NetworkFixture.modes(s);
        OPENED.add(s);
        return s;
    }

    @SuppressWarnings("unchecked")
    private static Map<Structure, cz.caver.renderer.renderable.RenderableStructure> renderables() throws Exception {
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        Field rf = cz.caver.renderer.RenderManager.class.getDeclaredField("renderableStructures");
        rf.setAccessible(true);
        return (Map<Structure, cz.caver.renderer.renderable.RenderableStructure>) rf.get(rm);
    }

    /** The structure's own matrix: its cache's entry for its latest modes and its chains. */
    private static CorrelationDataset own(Structure s) throws Exception {
        NMAResult r = NetworkFixture.latest().get(s);
        return r == null ? null : nma().getPrecomputedCorrelationDatasetByStruct(r.getNMAs(), s, CHAINS);
    }

    private static long hidden(Structure s) throws Exception {
        return own(s).getDataItems().stream().filter(i -> !i.isVisible()).count();
    }

    private static boolean filtered(Structure s) {
        return Boolean.TRUE.equals(nma().getIsCorrelationMatrixFilteredMapByStruct().get(s));
    }

    /** The event queue run until what the steps posted has run. */
    private static void drain() throws Exception {
        for (int i = 0; i < 6; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    /** The structure made the only active one, on the event thread, as the structure list does. */
    private static void only(Structure s) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.addActiveStructure(s);
        });
        drain();
    }

    private static Chain chainA(Structure s) {
        for (Chain ch : s.getChains()) {
            if (ch.getIdentifier().equals("A")) {
                return ch;
            }
        }
        throw new IllegalStateException("no chain A in " + s.getName());
    }

    /** Amino-acid residues from..to-1 of the structure's chain A. */
    private static List<Residue> residues(Structure s, int from, int to) {
        return new ArrayList<>(chainA(s).getAminoAcidResidues().subList(from, to));
    }

    /** Three runs of the structure's residues (10..15, 40..43, 80..83). */
    private static List<Residue> scattered(Structure s) {
        List<Residue> list = residues(s, 10, 16);
        list.addAll(residues(s, 40, 44));
        list.addAll(residues(s, 80, 84));
        return list;
    }

    /** One selection holding these residues (of any structures), made the only active one. */
    @SafeVarargs
    private static GlobalSelection selectOnly(String name, List<Residue>... parts) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection g = new GlobalSelection(sc.generateSelectionId(), "owncutoff " + name);
        for (List<Residue> part : parts) {
            for (Residue r : part) {
                g.select(r);
            }
        }
        MADE.add(g);
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection x : new ArrayList<>(sc.getActiveSelections())) {
                sc.deactivateSelection(x);
            }
            sc.addSelection(g.getName(), g, true);
        });
        drain();
        return g;
    }

    /** Every selection the controller holds, by identity. */
    private static Set<GlobalSelection> allSelections() {
        Set<GlobalSelection> set = Collections.newSetFromMap(new IdentityHashMap<>());
        set.addAll(SelectionController.getDefault().getSelections());
        return set;
    }

    /** The cut-off pressed as its button does: the window's own handler on the event thread, and everything it posted run. */
    private static List<GlobalSelection> press() throws Exception {
        Set<GlobalSelection> before = allSelections();
        Method m = CorrelationTopComponent.class.getDeclaredMethod("distanceCutoffJButtonActionPerformed", java.awt.event.ActionEvent.class);
        m.setAccessible(true);
        AtomicReference<Throwable> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                m.invoke(window, (Object) null);
            } catch (Throwable t) {
                failed.set(t);
            }
        });
        if (failed.get() != null) {
            throw new AssertionError("the cut-off's handler threw: " + failed.get(), failed.get());
        }
        drain();
        List<GlobalSelection> made = new ArrayList<>();
        for (GlobalSelection g : SelectionController.getDefault().getSelections()) {
            if (!before.contains(g)) {
                made.add(g);
            }
        }
        MADE.addAll(made);
        return made;
    }

    /**
     * The residues of s that the cut-off rule keeps around these reference residues: a standard amino acid of s with an
     * atom within the cut-off of an atom of the references (the rule of CorrelationTopComponent.findAndAddAtomsWithinDistance,
     * each reference atom at its own position, s's atoms at s's current positions).
     */
    private static Set<Residue> within(Structure s, Collection<Residue> references) {
        Set<Residue> kept = new HashSet<>();
        List<Vector3f> positions = s.getCurrentAtomPositions();
        for (Residue r : references) {
            for (Atom x : r.getAllAtoms()) {
                Vector3f p = x.getPosition();
                for (Atom y : s.getAllAtoms()) {
                    if (!y.getResidue().isBase20AminoAcid()) {
                        continue;
                    }
                    if (Math.abs(VecmathUtils.distance(p, positions.get(y.getId()))) <= CUTOFF) {
                        kept.add(y.getResidue());
                    }
                }
            }
        }
        return kept;
    }

    /** The residues of s that the cut-off rule keeps around these reference atoms (the rule of {@link #within}). */
    private static Set<Residue> near(Structure s, Collection<Atom> references) {
        Set<Residue> kept = new HashSet<>();
        List<Vector3f> positions = s.getCurrentAtomPositions();
        for (Atom x : references) {
            Vector3f p = x.getPosition();
            for (Atom y : s.getAllAtoms()) {
                if (!y.getResidue().isBase20AminoAcid()) {
                    continue;
                }
                if (Math.abs(VecmathUtils.distance(p, positions.get(y.getId()))) <= CUTOFF) {
                    kept.add(y.getResidue());
                }
            }
        }
        return kept;
    }

    /** The atom named CA of each residue: one atom of each, the others left out. */
    private static List<Atom> alphaCarbons(List<Residue> residues) {
        List<Atom> list = new ArrayList<>();
        for (Residue r : residues) {
            for (Atom x : r.getAtoms()) {
                if (x.getName().trim().equals("CA")) {
                    list.add(x);
                }
            }
        }
        return list;
    }

    /** Every atom of these residues, alternate locations included, as a selected residue's atoms are taken. */
    private static Set<Atom> atomsOf(Collection<Residue> residues) {
        Set<Atom> set = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Residue r : residues) {
            set.addAll(r.getAllAtoms());
        }
        return set;
    }

    /** One selection holding these residues and these atoms (of any structures), made the only active one. */
    private static GlobalSelection selectOnlyWithAtoms(String name, List<Residue> residues, List<Atom> atoms) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection g = new GlobalSelection(sc.generateSelectionId(), "owncutoff " + name);
        for (Residue r : residues) {
            g.select(r);
        }
        for (Atom x : atoms) {
            g.select(x);
        }
        MADE.add(g);
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection x : new ArrayList<>(sc.getActiveSelections())) {
                sc.deactivateSelection(x);
            }
            sc.addSelection(g.getName(), g, true);
        });
        drain();
        return g;
    }

    /** The feedback lines given so far with this text (the NMA window's label, or the log without it). */
    private static int feedback(String text) {
        String all = RoundTrip.linesWith("Filter feedback: " + text);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    private static String names(Collection<Residue> set) {
        if (set == null || set.isEmpty()) {
            return "[]";
        }
        List<Residue> list = new ArrayList<>(set);
        list.sort((x, y) -> Integer.compare(x.getSequenceNumber(), y.getSequenceNumber()));
        Residue first = list.get(0), last = list.get(list.size() - 1);
        return list.size() + " (" + first.getStructure().getName() + ":" + first.getSequenceNumber() + " .. "
                + last.getStructure().getName() + ":" + last.getSequenceNumber() + ")";
    }

    /** What the press left: the one active selection, made by the press, named for s, holding exactly s's expected residues. */
    private static void expectSelection(String step, List<GlobalSelection> made, Set<Residue> expected, List<String> wrong) {
        List<GlobalSelection> active = SelectionController.getDefault().getActiveSelections();
        GlobalSelection g = active.size() == 1 ? active.get(0) : null;
        Map<Structure, Set<Residue>> byStructure = g == null ? Collections.emptyMap() : g.getResiduesStructureAwareByStructure();
        Set<Residue> got = byStructure.get(a);
        System.out.println("OWNCUTOFF|" + step + ": made " + made.size() + ", active " + active.size()
                + (g == null ? "" : " (" + g.getName() + ")") + ", structures " + byStructure.keySet().size()
                + ", a's residues " + names(got) + ", expected " + names(expected)
                + ", b's residues " + names(byStructure.get(b)) + "; hidden a " + hiddenOrMinus(a) + ", b " + hiddenOrMinus(b));
        if (made.size() != 1 || g == null || !made.contains(g)) {
            wrong.add(step + ": the press did not leave one active selection of its own (made " + made.size() + ", active " + active.size() + ")");
            return;
        }
        if (!("Residues of " + a.getName()).equals(g.getName())) {
            wrong.add(step + ": the new selection is named " + g.getName());
        }
        if (byStructure.containsKey(b) && !byStructure.get(b).isEmpty()) {
            wrong.add(step + ": the new selection holds " + names(byStructure.get(b)) + " of b");
        }
        if (got == null || !new HashSet<>(got).equals(expected)) {
            Set<Residue> extra = new HashSet<>(got == null ? Collections.emptySet() : got);
            extra.removeAll(expected);
            Set<Residue> missing = new HashSet<>(expected);
            if (got != null) {
                missing.removeAll(got);
            }
            wrong.add(step + ": a's residues " + names(got) + ", not the " + names(expected)
                    + " near a's own selected residues (extra " + names(extra) + ", missing " + names(missing) + ")");
        }
    }

    private static String hiddenOrMinus(Structure s) {
        try {
            return String.valueOf(hidden(s));
        } catch (Exception e) {
            return "-";
        }
    }

    // ------------------------------------------------------------------ tests

    /**
     * D1: a active, the only active selection holding b's residues only, the cut-off pressed: refused, with the message;
     * nothing hidden, nothing published: the same selection still the only active one, no selection made.
     */
    @Test
    public void d1_otherStructuresResiduesOnly() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        String message = String.format(NONE_OF_A, a.getName(), a.getName());
        int before = feedback(message);
        GlobalSelection theirs = selectOnly("d1 b only", residues(b, 10, 16));
        List<GlobalSelection> made = press();
        int given = feedback(message) - before;
        List<GlobalSelection> active = SelectionController.getDefault().getActiveSelections();
        System.out.println("OWNCUTOFF|d1 b's residues only: made " + made.size() + ", active " + active.size()
                + (active.size() == 1 ? " (" + active.get(0).getName() + ")" : "") + ", hidden a " + hidden(a) + ", b " + hidden(b)
                + ", a filtered " + filtered(a) + ", the refusal's message " + given);
        if (!made.isEmpty()) {
            wrong.add("the press made " + made.size() + " selection(s): " + made.get(0).getName());
        }
        if (active.size() != 1 || active.get(0) != theirs) {
            wrong.add("the active selection changed: " + active.size() + " active");
        }
        if (hidden(a) != 0 || hidden(b) != 0 || filtered(a)) {
            wrong.add("items hidden: a " + hidden(a) + ", b " + hidden(b) + ", a filtered " + filtered(a));
        }
        if (given != 1) {
            wrong.add("the refusal's message given " + given + " times: " + message);
        }
        assertTrue("another structure's residues never drive a's cut-off: " + wrong, wrong.isEmpty());
    }

    /**
     * D2: the only active selection holding a's residues in three runs and some of b's (b's at positions a does not
     * select): only a's residues and a's atoms are the references; the new selection holds a's residues near them, in
     * a's own geometry, and none of b's.
     */
    @Test
    public void d2_mixedSelectionUsesOnlyAsOwn() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        List<Residue> mine = scattered(a);
        List<Residue> theirs = residues(b, 13, 25);
        theirs.addAll(residues(b, 42, 50));
        selectOnly("d2 mixed", mine, theirs);
        Set<Residue> expected = within(a, mine);
        Set<Residue> withTheirs = within(a, theirs);
        withTheirs.removeAll(expected);
        System.out.println("OWNCUTOFF|d2 a's residues near b's selected positions but not near a's own: " + names(withTheirs));
        List<GlobalSelection> made = press();
        expectSelection("d2 mixed", made, expected, wrong);
        assertTrue("the fixture: b's references would add residues a's own do not (" + names(withTheirs) + ")", !withTheirs.isEmpty());
        assertTrue("a mixed selection's cut-off uses a's own residues only: " + wrong, wrong.isEmpty());
    }

    /** D3: a's own selection in three runs: the same residues as before the change (a's residues near a's selected ones). */
    @Test
    public void d3_ownSelection() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        List<Residue> mine = scattered(a);
        selectOnly("d3 own", mine);
        Set<Residue> expected = within(a, mine);
        List<GlobalSelection> made = press();
        expectSelection("d3 own", made, expected, wrong);
        assertTrue("a's own selection's cut-off: " + wrong, wrong.isEmpty());
    }

    /**
     * D5a: a's selection holding six whole residues of a and only the CA atom of four other residues of a (as the
     * Structures window's Select > Backbone, Donors or Acceptors leave residues partly selected): the references are
     * exactly those atoms, the whole residues' atoms and the four CA atoms, not every atom of the four residues, and the
     * residues kept equal those the selection's own atoms (GlobalSelection.getAtoms(), the references taken before the
     * change for a selection of one structure) give.
     */
    @Test
    public void d5a_partlySelectedResiduesGiveTheirOwnAtoms() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        List<Residue> whole = residues(a, 10, 16);
        List<Residue> partly = residues(a, 60, 64);
        List<Atom> cas = alphaCarbons(partly);
        GlobalSelection g = selectOnlyWithAtoms("d5a part", whole, cas);
        Set<Atom> references = atomsOf(whole);
        references.addAll(cas);
        Set<Residue> expected = near(a, references);
        Set<Residue> before = near(a, new ArrayList<>(g.getAtoms()));
        Set<Residue> wholeOnly = within(a, whole);
        List<Residue> widened = new ArrayList<>(whole);
        widened.addAll(partly);
        Set<Residue> asWholeResidues = within(a, widened);
        boolean partial = true;
        for (Residue r : partly) {
            partial &= g.isPartiallySelected(r) && !g.isSelected(r);
        }
        Set<Residue> listed = g.getResiduesStructureAwareByStructure().get(a);
        System.out.println("OWNCUTOFF|d5a " + cas.size() + " CA atoms of 4 residues, the residues partly selected " + partial
                + ", a's residues listed by the selection " + names(listed) + "; kept by the atoms " + names(expected)
                + ", by getAtoms() " + names(before) + ", by the whole residues alone " + names(wholeOnly)
                + ", by the four residues taken whole " + names(asWholeResidues));
        assertTrue("the fixture: four CA atoms, their residues partly selected and not listed as residues",
                cas.size() == 4 && partial && listed != null && listed.size() == whole.size());
        assertTrue("the fixture: the references taken before the change give the same residues", before.equals(expected));
        assertTrue("the fixture: the CA atoms add residues (" + names(wholeOnly) + " against " + names(expected) + ")", !wholeOnly.equals(expected));
        assertTrue("the fixture: the four residues taken whole would add more (" + names(asWholeResidues) + ")", !asWholeResidues.equals(expected));
        List<GlobalSelection> made = press();
        expectSelection("d5a part", made, expected, wrong);
        assertTrue("a partly selected residue's references are its selected atoms: " + wrong, wrong.isEmpty());
    }

    /**
     * D5b: the same selection with the CA atoms of four of b's residues added, at positions a does not select: the
     * references are a's own atoms of the selection only, so the residues kept are those of D5a, and none of b's.
     */
    @Test
    public void d5b_otherStructuresAtomsLeftOut() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        List<Residue> whole = residues(a, 10, 16);
        List<Atom> cas = alphaCarbons(residues(a, 60, 64));
        List<Atom> theirs = alphaCarbons(residues(b, 90, 94));
        List<Atom> atoms = new ArrayList<>(cas);
        atoms.addAll(theirs);
        selectOnlyWithAtoms("d5b part", whole, atoms);
        Set<Atom> references = atomsOf(whole);
        references.addAll(cas);
        Set<Residue> expected = near(a, references);
        Set<Residue> withTheirs = near(a, theirs);
        withTheirs.removeAll(expected);
        System.out.println("OWNCUTOFF|d5b " + theirs.size() + " CA atoms of b added; a's residues near them only " + names(withTheirs)
                + "; expected " + names(expected));
        assertTrue("the fixture: b's atoms would add residues (" + names(withTheirs) + ")", theirs.size() == 4 && !withTheirs.isEmpty());
        List<GlobalSelection> made = press();
        expectSelection("d5b part", made, expected, wrong);
        assertTrue("another structure's atoms never are a's references: " + wrong, wrong.isEmpty());
    }

    /**
     * D6a: a active, the only active selection holding a's backbone atoms only, of residues not every atom of which is a
     * backbone atom (no glycine: in a structure without hydrogens a glycine's atoms are all backbone atoms, and its
     * residue counts as whole), selected as Select > Backbone selects them (Structure.getBackboneAtoms(), one call of
     * GlobalSelection.select): not refused; the residues kept are those within the distance of those atoms; the label
     * hidden.
     */
    @Test
    public void d6a_backboneAtomsOnly() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        String message = String.format(NONE_OF_A, a.getName(), a.getName());
        int before = feedback(message);
        List<Residue> stretch = residues(a, 53, 67);
        stretch.removeIf(r -> backbone(a, Collections.singletonList(r)).size() == r.getAtoms().size());
        List<Atom> atoms = backbone(a, stretch);
        GlobalSelection g = selectOnlyAtoms("d6a backbone", atoms);
        Set<Residue> listed = g.getResiduesStructureAwareByStructure().get(a);
        boolean partial = true;
        for (Residue r : stretch) {
            partial &= g.isPartiallySelected(r) && !g.isSelected(r);
        }
        Set<Residue> expected = near(a, atoms);
        System.out.println("OWNCUTOFF|d6a " + atoms.size() + " backbone atoms of " + stretch.size() + " residues of a, partly selected "
                + partial + ", whole residues listed " + names(listed) + "; expected " + names(expected));
        assertTrue("the fixture: backbone atoms only, every residue partly selected, none listed whole",
                !atoms.isEmpty() && partial && (listed == null || listed.isEmpty()));
        List<GlobalSelection> made = press();
        int given = feedback(message) - before;
        expectSelection("d6a backbone", made, expected, wrong);
        if (given != 0) {
            wrong.add("refused: the message given " + given + " times");
        }
        JLabel label = label();
        if (label == null || label.isVisible()) {
            wrong.add("the refusal label " + (label == null ? "missing" : "shown after a cut-off that succeeded"));
        }
        assertTrue("a selection of a's atoms only is a's cut-off's references: " + wrong, wrong.isEmpty());
    }

    /**
     * D6b: a active, the only active selection holding b's backbone atoms only: refused with the same text as today;
     * nothing made, the same selection still the only active one, nothing hidden, the window's refusal label shown with
     * the text.
     */
    @Test
    public void d6b_otherStructuresAtomsOnly() throws Exception {
        List<String> wrong = new ArrayList<>();
        only(a);
        String message = String.format(NONE_OF_A, a.getName(), a.getName());
        int before = feedback(message);
        SwingUtilities.invokeAndWait(() -> window.hideRefusal());
        List<Residue> stretch = residues(b, 53, 67);
        stretch.removeIf(r -> backbone(b, Collections.singletonList(r)).size() == r.getAtoms().size());
        GlobalSelection theirs = selectOnlyAtoms("d6b b's backbone", backbone(b, stretch));
        List<GlobalSelection> made = press();
        int given = feedback(message) - before;
        List<GlobalSelection> active = SelectionController.getDefault().getActiveSelections();
        JLabel label = label();
        String text = label == null ? "" : label.getText();
        System.out.println("OWNCUTOFF|d6b b's atoms only: made " + made.size() + ", active " + active.size() + ", hidden a " + hidden(a)
                + ", b " + hidden(b) + ", the refusal's message " + given + ", the label shown " + (label != null && label.isVisible()));
        if (!made.isEmpty()) {
            wrong.add("the press made " + made.size() + " selection(s): " + made.get(0).getName());
        }
        if (active.size() != 1 || active.get(0) != theirs) {
            wrong.add("the active selection changed: " + active.size() + " active");
        }
        if (hidden(a) != 0 || hidden(b) != 0 || filtered(a)) {
            wrong.add("items hidden: a " + hidden(a) + ", b " + hidden(b) + ", a filtered " + filtered(a));
        }
        if (given != 1) {
            wrong.add("the refusal's message given " + given + " times: " + message);
        }
        if (label == null || !label.isVisible() || !text.contains("holds no residue of " + a.getName() + ". Select residues of "
                + a.getName() + " to use the distance cut-off.")) {
            wrong.add("the refusal label " + (label == null ? "missing" : "shown " + label.isVisible() + ", text " + text));
        }
        assertTrue("another structure's atoms only: refused with today's text: " + wrong, wrong.isEmpty());
    }

    /** The structure's backbone atoms (as Select > Backbone takes them, Structure.getBackboneAtoms()) of these residues. */
    private static List<Atom> backbone(Structure s, List<Residue> residues) {
        Set<Residue> wanted = Collections.newSetFromMap(new IdentityHashMap<>());
        wanted.addAll(residues);
        List<Atom> list = new ArrayList<>();
        for (Atom x : s.getBackboneAtoms()) {
            if (wanted.contains(x.getResidue())) {
                list.add(x);
            }
        }
        return list;
    }

    /** One selection holding these atoms, selected in one call as Select > Backbone does, made the only active one. */
    private static GlobalSelection selectOnlyAtoms(String name, List<Atom> atoms) throws Exception {
        SelectionController sc = SelectionController.getDefault();
        GlobalSelection g = new GlobalSelection(sc.generateSelectionId(), "owncutoff " + name);
        g.select(atoms);
        MADE.add(g);
        SwingUtilities.invokeAndWait(() -> {
            for (GlobalSelection x : new ArrayList<>(sc.getActiveSelections())) {
                sc.deactivateSelection(x);
            }
            sc.addSelection(g.getName(), g, true);
        });
        drain();
        return g;
    }

    /** The Correlation window's refusal label, found by its name. */
    private static JLabel label() throws Exception {
        AtomicReference<JLabel> found = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> found.set(find(window)));
        return found.get();
    }

    private static JLabel find(java.awt.Container c) {
        for (java.awt.Component child : c.getComponents()) {
            if (child instanceof JLabel && "refusalLabel".equals(child.getName())) {
                return (JLabel) child;
            }
            if (child instanceof java.awt.Container) {
                JLabel inner = find((java.awt.Container) child);
                if (inner != null) {
                    return inner;
                }
            }
        }
        return null;
    }

    /** The class's structures are distinct copies at the same coordinates: b's residues at a's positions. */
    @Test
    public void d0_fixture() throws Exception {
        List<Residue> ra = residues(a, 10, 16), rb = residues(b, 10, 16);
        boolean sameIds = true, distinct = true, samePlace = true;
        for (int i = 0; i < ra.size(); i++) {
            sameIds &= ra.get(i).getId() == rb.get(i).getId();
            distinct &= !ra.get(i).equals(rb.get(i));
            Atom xa = ra.get(i).getAllAtoms().iterator().next();
            Atom xb = null;
            for (Atom y : rb.get(i).getAllAtoms()) {
                if (y.getName().equals(xa.getName())) {
                    xb = y;
                }
            }
            samePlace &= xb != null && VecmathUtils.distance(xa.getPosition(), xb.getPosition()) < 1e-3;
        }
        System.out.println("OWNCUTOFF|d0 a's and b's residues 10..15: the same ids " + sameIds + ", distinct objects " + distinct
                + ", the same coordinates " + samePlace + "; the cut-off " + nma().getCorrelationFilterDistanceSelectionSlider() + " A");
        assertTrue("a and b are copies with the same residue ids, distinct residues, at the same coordinates", sameIds && distinct && samePlace);
    }
}
