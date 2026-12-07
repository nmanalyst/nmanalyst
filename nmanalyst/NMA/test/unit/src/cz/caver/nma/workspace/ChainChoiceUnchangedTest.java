package cz.caver.nma.workspace;

import com.caversoft.loader.LoaderController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

/**
 * The chain choice on 1T3R (chains A and B): which chains the modes are computed for, which modes are kept for each
 * chain set and made active again, what a change of the chain boxes alone leaves, and what a saved workspace brings
 * back. Compute Modes makes the NMA window's calls (NMATopComponent's ComputationOrchestrator for one structure: the
 * cache check, the cached restore, the chain-switch clearing, the computation and its chain record), its fluctuation
 * half left out. Real structure, real computation, real save and load.
 */
public class ChainChoiceUnchangedTest {

    private static NMAController nma;
    private static List<Object> members;
    private static Thread closer;
    private static final List<String> DIALOGS = new CopyOnWriteArrayList<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.installColouring(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
        members = TestWorkspace.registerAsTheApplicationDoes(RoundTrip.workspace, LoaderController.class,
                NMAController.class, TunnelController.class);
        // a load's questions answered as a user would ("NMA Computation": Yes), every other dialog closed and named
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof java.awt.Dialog && w.isShowing()) {
                            String title = ((java.awt.Dialog) w).getTitle();
                            DIALOGS.add(title);
                            if ("NMA Computation".equals(title)) {
                                SwingUtilities.invokeAndWait(() -> ModalDriver.press((java.awt.Dialog) w, "Yes"));
                            } else {
                                SwingUtilities.invokeAndWait(w::dispose);
                            }
                        }
                    }
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                } catch (Exception again) {
                    // look again
                }
            }
        }, "chain-choice-dialog-closer");
        closer.setDaemon(true);
        closer.start();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (closer != null) {
            closer.interrupt();
        }
        nma.setDataset(NMADataType.NMA, null);
        NetworkFixture.uninstall();
    }

    @After
    public void closeWhatTheCaseMade() throws Exception {
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        nma.setDataset(NMADataType.NMA, null);
        DIALOGS.clear();
    }

    // ---------------------------------------------------------------- the cases

    /** Chains [A] chosen, Compute Modes: the modes are for chain A, on chain A's atoms, and kept under [A]. */
    @Test
    public void oneChainChosenComputesModesForIt() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "chainsA", "A");
        assertTrue("Compute Modes computed", computeModes(s));
        NMAResult r = NetworkFixture.latest().get(s);
        assertNotNull("no modes after Compute Modes", r);
        print("1", s, r);
        assertEquals("the modes' chains", "A", label(r.getNMAs().getComputedForChainList()));
        assertEquals("the modes' atoms' chains", "A", label(atomChains(r)));
        assertEquals("one C-alpha of chain A per mode row", caCount(s, "A"), r.getNMAs().getNMAList().get(0).getModeAtomMap().size());
        assertEquals("the computed-for chains", "A", label(nma.getTempComputedForChainListByStruct(s)));
        assertSame("the modes kept under [A]", r, nma.getCachedNMAResult(s, Arrays.asList("A")));
        assertEquals("no dialog", 0, DIALOGS.size());
    }

    /** Then [A, B] chosen, Compute Modes: modes for A and B, and those for [A] still kept, the same object. */
    @Test
    public void bothChainsChosenKeepTheOneChainModes() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "chainsAB", "A");
        assertTrue(computeModes(s));
        NMAResult a = NetworkFixture.latest().get(s);
        boxes(s, 0, 1);
        assertTrue("Compute Modes computed again", computeModes(s));
        NMAResult ab = NetworkFixture.latest().get(s);
        print("2", s, ab);
        assertTrue("new modes", ab != null && ab != a);
        assertEquals("the modes' chains", "A+B", label(ab.getNMAs().getComputedForChainList()));
        assertEquals("the modes' atoms' chains", "A+B", label(atomChains(ab)));
        assertEquals("one C-alpha of each chain per mode row", caCount(s, "A") + caCount(s, "B"),
                ab.getNMAs().getNMAList().get(0).getModeAtomMap().size());
        assertEquals("the computed-for chains", "A+B", label(nma.getTempComputedForChainListByStruct(s)));
        assertSame("the modes kept under [A, B]", ab, nma.getCachedNMAResult(s, Arrays.asList("A", "B")));
        assertTrue("the [A] modes still kept", nma.hasValidNormalModes(s, Arrays.asList("A")));
        assertSame("the [A] modes kept are the first computation's", a, nma.getCachedNMAResult(s, Arrays.asList("A")));
        assertEquals("the kept [A] modes still on chain A", "A", label(a.getNMAs().getComputedForChainList()));
        assertEquals("no dialog", 0, DIALOGS.size());
    }

    /** Then [A] chosen again, Compute Modes: the kept [A] modes made the latest, with no new computation. */
    @Test
    public void theFirstChainChosenAgainTakesItsKeptModes() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "chainsAgain", "A");
        assertTrue(computeModes(s));
        NMAResult a = NetworkFixture.latest().get(s);
        boxes(s, 0, 1);
        assertTrue(computeModes(s));
        NMAResult ab = NetworkFixture.latest().get(s);
        // a modes computation writes this line once, when it has its chains (NMAController's computation, before its result)
        String computedLine = "Computed initial chain list for structure " + s.getName();
        int computations = lines(computedLine);
        assertEquals("two computations so far", 2, computations);
        boxes(s, 0);
        assertFalse("Compute Modes took the kept modes, no computation", computeModes(s));
        NMAResult now = NetworkFixture.latest().get(s);
        print("3", s, now);
        assertSame("the latest modes are the kept [A] modes", a, now);
        assertEquals("no new computation ran", computations, lines(computedLine));
        assertEquals("their chains", "A", label(now.getNMAs().getComputedForChainList()));
        assertSame("the [A, B] modes still kept", ab, nma.getCachedNMAResult(s, Arrays.asList("A", "B")));
        assertEquals("no dialog", 0, DIALOGS.size());
    }

    /**
     * Modes for [A, B] with their correlations; the chain boxes changed to [A] with no Compute Modes: the modes, the
     * computed-for chains (which the charts and their keys take) and the sticks' correlations stay on A and B. The
     * SNMV chart under a box change is ChartStopTest.h2SnmvChainsChanged's (shown, recorded with its own chains).
     */
    @Test
    public void chainBoxesAloneMoveNothing() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "chainsBoxes", "A", "B");
        assertTrue(computeModes(s));
        NMAResult ab = NetworkFixture.latest().get(s);
        List<String> chains = nma.getTempComputedForChainListByStruct(s);
        CorrelationDataset correlations = NetworkFixture.correlations(ab, chains);
        nma.processComputationResult(correlations, s, chains);
        CorrelationDataset sticks = nma.getPrecomputedCorrelationDatasetByStruct(ab.getNMAs(), s, chains);
        assertNotNull("the sticks' correlations", sticks);

        boxes(s, 0);
        ChartStopTest.waitForCharts();
        print("4", s, NetworkFixture.latest().get(s));
        assertEquals("the boxes now", "A", label(NetworkFixture.chosenChains(s)));
        assertSame("the latest modes unchanged", ab, NetworkFixture.latest().get(s));
        assertEquals("the computed-for chains", "A+B", label(nma.getTempComputedForChainListByStruct(s)));
        assertSame("the sticks read the same correlations", sticks,
                nma.getPrecomputedCorrelationDatasetByStruct(NetworkFixture.latest().get(s).getNMAs(), s, nma.getTempComputedForChainListByStruct(s)));
        assertTrue("the structure still has correlations", nma.hasCorrelations(s));
        assertEquals("no dialog", 0, DIALOGS.size());
    }

    /**
     * Modes for [A] then [A, B] computed, the workspace saved and reopened: the chain choice, the latest modes and the
     * kept modes of each chain set, as the reopen gives them.
     */
    @Test
    public void aReopenedWorkspaceBringsTheChainChoiceBack() throws Exception {
        String name = "chainsReopen";
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        assertTrue(computeModes(s));
        NMAResult a = NetworkFixture.latest().get(s);
        boxes(s, 0, 1);
        assertTrue(computeModes(s));
        NMAResult ab = NetworkFixture.latest().get(s);
        String abValues = eigenvalues(ab);
        String aValues = eigenvalues(a);
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(s));
        File cws = new File(RoundTrip.folder("chainchoice"), "chainchoice.cws");
        boolean saved = withMembers(() -> RoundTrip.workspace.save(cws, true, true));
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        RoundTrip.clearSession();
        int nmaLoaded = lines("(NMA load part) completed successfully");
        boolean loaded = withMembers(() -> {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        });
        long end = System.currentTimeMillis() + 240_000;
        while (System.currentTimeMillis() < end && lines("(NMA load part) completed successfully") < nmaLoaded + 1) {
            Thread.sleep(50);
        }
        ChartStopTest.waitForCharts();
        SwingUtilities.invokeAndWait(() -> {
        });
        Structure r = RoundTrip.structure(name);
        assertTrue("saved " + saved + ", loaded " + loaded + ", structure back " + (r != null), saved && loaded && r != null);
        NMAResult back = NetworkFixture.latest().get(r);
        print("5", r, back);
        NMAResult backA = nma.getCachedNMAResult(r, Arrays.asList("A"));
        NMAResult backAB = nma.getCachedNMAResult(r, Arrays.asList("A", "B"));
        System.out.println("CHAIN|5|kept after the reopen: [A] " + (backA != null) + ", [A, B] " + (backAB != null)
                + "; dialogs " + DIALOGS.size());
        // the chain boxes are the NMA window's list (NMATopComponent fills them when it shows the structure): the load
        // gives the controller none; what comes back is the chains the latest modes were computed for
        assertEquals("the controller's chain boxes after the load", "", label(NetworkFixture.chosenChains(r)));
        assertNotNull("the latest modes back", back);
        assertEquals("the latest modes' chains back", "A+B", label(back.getNMAs().getComputedForChainList()));
        assertEquals("the latest modes' values back", abValues, eigenvalues(back));
        assertEquals("the computed-for chains back", "A+B", label(nma.getTempComputedForChainListByStruct(r)));
        assertEquals("the window state's computed-for chains back", "A+B",
                nma.getGuiStateByStruct(r) == null ? "none" : label(nma.getGuiStateByStruct(r).getComputedForChains()));
        // the save writes one modes file per structure, the latest modes': the [A] modes do not come back
        assertTrue("the [A] modes not back", backA == null && !"A".equals(label(back.getNMAs().getComputedForChainList())));
        assertFalse("the [A] modes' values nowhere", aValues.equals(eigenvalues(back)));
        assertEquals("no dialog", 0, DIALOGS.size());
    }

    // ---------------------------------------------------------------- Compute Modes as the NMA window does it

    /**
     * Compute Modes for one structure, the window's calls in its order (NMATopComponent.ComputationOrchestrator:
     * processStructureWithLock; handleCachedStructure and restoreCachedNMAResult; handleMemoizationForStructure and
     * prepareStructureForComputation's chain step; startNMAComputation, and the completion's setChainInfo), on the
     * screen's thread as the window runs them. Returns whether a computation ran (false: the kept modes were taken).
     * Callable from another class of the fixture (ChartStopTest): it reads the fixture's controller.
     */
    static boolean computeModes(Structure s) throws Exception {
        NMAController nma = NetworkFixture.nma;
        AtomicBoolean computes = new AtomicBoolean();
        CompletableFuture<NMAResult> published = new CompletableFuture<>();
        Object[] promise = new Object[1];
        SwingUtilities.invokeAndWait(() -> {
            List<String> current = nma.getActiveChainCompSelectionByStruct(s);
            if (nma.hasValidNormalModes(s, current)) {
                nma.setIsFromCache(s, true);
                NMAResult cached = nma.getCachedNMAResult(s, current);
                if (!nma.isMemoizationValidForNMAResult(s, cached)) {
                    nma.clearMemoizationForStructure(s);
                }
                nma.updateState(cached);
                nma.storeLatestNMAResult(s, cached);
                nma.updateActiveModeReferencesForChain(s, cached);
                nma.setIsFromCache(s, false);
                return;
            }
            computes.set(true);
            List<String> previous = nma.getTempComputedForChainListByStruct(s);
            if (previous != null && !previous.equals(current)) {
                nma.clearMemoizationForStructure(s);
            }
            if (!(previous == null && current == null) && (previous == null || current == null
                    || previous.size() != current.size() || !new HashSet<>(previous).equals(new HashSet<>(current)))) {
                nma.clearChainInfrastructureForStructure(s);
                nma.clearFilterStateForStructure(s);
            }
            promise[0] = nma.computeNormalModesAsync(s, result -> {
                // the completion handler's setChainInfo: the boxes at the end name the result's chains
                List<String> computed = nma.getActiveChainCompSelectionByStruct(s);
                if (result.getNMAs() != null) {
                    result.getNMAs().setComputedForChainList(new ArrayList<>(computed));
                }
                published.complete(result);
            });
        });
        if (computes.get()) {
            assertNotNull("the computation did not start", promise[0]);
            ((java.util.concurrent.Future<?>) promise[0]).get(300, TimeUnit.SECONDS);
            published.get(300, TimeUnit.SECONDS);
            SwingUtilities.invokeAndWait(() -> {
            });
        }
        return computes.get();
    }

    /** The chain boxes as the NMA window sets them: the given indices of the structure's chain list ticked. */
    static void boxes(Structure s, Integer... ticked) throws Exception {
        Set<Integer> indices = new HashSet<>(Arrays.asList(ticked));
        SwingUtilities.invokeAndWait(() -> NetworkFixture.nma.setActiveSelectedChainCompSelListIndicesByStruct(s, indices, true));
    }

    // ---------------------------------------------------------------- what the cases read

    /** Chain names sorted, joined by "+" (at most four). */
    static String label(Collection<String> chains) {
        if (chains == null) {
            return "none";
        }
        return new TreeSet<>(chains).stream().limit(4).collect(Collectors.joining("+"));
    }

    static Set<String> atomChains(NMAResult r) {
        Set<String> out = new TreeSet<>();
        for (Atom atom : r.getNMAs().getNMAList().get(0).getModeAtomMap().keySet()) {
            out.add(atom.getResidue().getChain().getIdentifier());
        }
        return out;
    }

    static int caCount(Structure s, String chain) {
        int n = 0;
        for (Chain c : s.getChains()) {
            if (chain.equals(c.getIdentifier())) {
                for (Residue r : c.getResidues()) {
                    n += NetworkFixture.isPolymerResidueWithCa(r) ? 1 : 0;
                }
            }
        }
        return n;
    }

    /** The first 12 eigenvalues' bits, joined: equal values, equal text. */
    static String eigenvalues(NMAResult r) {
        List<String> bits = new ArrayList<>();
        List<Double> values = r.getNMAs().getEigenvalues();
        for (int i = 0; values != null && i < values.size() && i < 12; i++) {
            bits.add(Long.toHexString(Double.doubleToLongBits(values.get(i))));
        }
        return r.getNMAs().getNMAList().size() + ":" + String.join(",", bits);
    }

    static void print(String which, Structure s, NMAResult r) {
        System.out.println("CHAIN|" + which + "|" + s.getName() + "|boxes " + label(NetworkFixture.chosenChains(s))
                + "|latest " + (r == null ? "none" : label(r.getNMAs().getComputedForChainList()) + " (" + r.getNMAs().getNMAList().size() + " modes)")
                + "|computed-for " + label(nma.getTempComputedForChainListByStruct(s))
                + "|kept [A] " + nma.hasValidNormalModes(s, Arrays.asList("A")) + ", [A, B] " + nma.hasValidNormalModes(s, Arrays.asList("A", "B"))
                + "|dialogs " + DIALOGS.size());
    }

    // ---------------------------------------------------------------- the save and the load, as the application registers them

    @SuppressWarnings("unchecked")
    static boolean withMembers(java.util.concurrent.Callable<Boolean> step) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
        TunnelController tunnels = Lookup.getDefault().lookup(TunnelController.class);
        ((List<Object>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelEventListeners")).removeIf(l -> l != nma);
        TestWorkspace.registerMembers(RoundTrip.workspace, members);
        RoundTrip.structures.addStructureListener(nma);
        cz.caver.controller.selection.SelectionController selection
                = Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class);
        RoundTrip.structures.addStructureListener(selection);
        try {
            return step.call();
        } finally {
            RoundTrip.structures.removeStructureListener(selection);
            RoundTrip.structures.removeStructureListener(nma);
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(RoundTrip.loader);
            RoundTrip.workspace.addWorkspaceDataListener(RoundTrip.loader);
        }
    }

    static int lines(String fragment) {
        int n = 0;
        for (String line : new ArrayList<>(RoundTrip.log.lines)) {
            n += line.contains(fragment) ? 1 : 0;
        }
        return n;
    }
}
