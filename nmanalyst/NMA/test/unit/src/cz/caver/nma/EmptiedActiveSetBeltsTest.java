package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.visualization.IDataType;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.tascalate.concurrent.Promise;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The belts that go with "the last active mode cannot be removed" (round BZ check 10 part B2, belts 1a, 1b, 1c).
 * The user can no longer empty the active set from the list or a header, but other paths still empty it, and each
 * must end in a state the rest of the application is told about, without throwing.
 * <ul>
 * <li>1a: userClearedSelection on a structure whose GUI state is gone (removed meanwhile) threw a
 * NullPointerException; it now leaves the GUI state absent.</li>
 * <li>1b: a cached restore (updateActiveModeReferencesForChain) whose result lacks the active single mode emptied the
 * set and announced nothing, so the Fluctuation Chart, the SNMV and CNMV buttons and the vector field kept the removed
 * mode's state; it now fires the activeNMACombinationsChanged(null) an emptied combination fires.</li>
 * <li>1c: waitForActiveChanged(structure, null, null), which NMATopComponent calls after a slider or spinner range that
 * held no mode, threw IllegalArgumentException; it now returns a completed promise.</li>
 * </ul>
 */
public class EmptiedActiveSetBeltsTest {

    private static final int MODE_COUNT = 106;

    private static NMAController controller;

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-emptied-set-belts-test").toString());
        controller = new NMAController();
    }

    private static int nextStructureId = 9750;

    private Structure structure;
    private NMAResult result;
    private List<NMA> modes;
    private final List<String> announcements = new ArrayList<>();
    private NMACombinationListener listener;

    @Before
    public void freshStructureAndListener() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, null);
        modes = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        controller.setNmaListByStruct(structure, modes);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());

        announcements.clear();
        listener = new NMACombinationListener() {
            @Override
            public void activeNMACombinationsChanged(NMACombinationEvent e) {
                if (e.getStructure() != null && e.getStructure().equals(structure)) {
                    announcements.add(e.getNMACombination() == null ? "null"
                            : "combination of " + e.getNMACombination().getNmaSet().size());
                }
            }

            @Override
            public void activeNMACombinationSetsChanged() {
            }

            @Override
            public IDataType getDataType() {
                return null;
            }

            @Override
            public void onDatasetReplaced(IDataType visType,
                    cz.caver.visualization.dataset.IDataset<? extends cz.caver.visualization.dataitem.interfaces.IDataItem_OLD> dataset) {
            }
        };
        controller.registerListener(listener);
    }

    @After
    public void removeListener() {
        controller.removeListener(listener);
    }

    private NMA mode(int displayed) {
        return modes.get(displayed - 1);
    }

    private Set<Integer> activeModes() {
        Set<Integer> active = new TreeSet<>();
        for (NMA nma : controller.getActiveModes(structure)) {
            active.add(nma.getNumber() + 1);
        }
        return active;
    }

    /**
     * The render manager does not exist without the platform: an event fired at the end of an entry point can
     * throw a NullPointerException from a method named fire* or changed*, after every state write.
     */
    private static void quietly(Runnable action) {
        try {
            action.run();
        } catch (NullPointerException e) {
            StackTraceElement[] trace = e.getStackTrace();
            boolean fromEventFiring = trace.length > 0
                    && (trace[0].getMethodName().startsWith("changed") || trace[0].getMethodName().startsWith("fire"));
            if (!fromEventFiring) {
                throw e;
            }
        }
    }

    private void emptyTheList() {
        quietly(() -> controller.userClearedSelection(structure, new ArrayList<NMA>()));
    }

    /** A restored result with the given number of modes, as a chain change that finds it in the cache installs it. */
    private NMAResult restoredResultWithModes(int count) throws Exception {
        NMAResult restored = new NMAResult(2, structure);
        NMAs restoredNmas = new NMAs(2, restored, null);
        restored.setNMAs(restoredNmas);
        restoredNmas.setComputedForChainList(new ArrayList<String>(java.util.Arrays.asList("A")));
        for (int i = 0; i < count; i++) {
            restoredNmas.getNMAList().add(new NMA(200 + i, i, restoredNmas));
        }
        return restored;
    }

    /** Belt 1a. */
    @Test
    public void aStructureWithoutGuiStateCanStillBeEmptied() {
        controller.getGuiSateMapByStruct().remove(structure);

        emptyTheList();

        assertEquals(new TreeSet<Integer>(), activeModes());
        assertTrue("no GUI state must not appear out of nowhere",
                controller.getGuiStateByStruct(structure) == null);
    }

    /** Belt 1b: the restored result has modes 1 to 60, the active single mode is 90. */
    @Test
    public void aCachedRestoreThatDropsTheActiveSingleModeAnnouncesTheEmptySet() throws Exception {
        quietly(() -> controller.setActiveModeByStruct(structure, mode(90), false));
        announcements.clear();
        final NMAResult restored = restoredResultWithModes(60);

        quietly(() -> controller.updateActiveModeReferencesForChain(structure, restored));

        assertEquals(new TreeSet<Integer>(), activeModes());
        assertEquals("the emptied set is announced as an emptied combination is", 1, announcements.size());
        assertEquals("null", announcements.get(0));
    }

    /** Belt 1b fires only when the set empties: a restore that holds the active single mode announces nothing. */
    @Test
    public void aCachedRestoreThatKeepsTheActiveSingleModeAnnouncesNothing() throws Exception {
        quietly(() -> controller.setActiveModeByStruct(structure, mode(8), false));
        announcements.clear();
        final NMAResult restored = restoredResultWithModes(60);

        quietly(() -> controller.updateActiveModeReferencesForChain(structure, restored));

        assertEquals(new TreeSet<>(java.util.Arrays.asList(8)), activeModes());
        assertTrue("nothing emptied, nothing announced: " + announcements, announcements.isEmpty());
    }

    /** Belt 1c. */
    @Test
    public void aRangeThatHeldNoModeHasNothingToWaitFor() throws Exception {
        // NMATopComponent.handleSliderInteractionSubMethod ends with waitForActiveChanged(structure, finalComb,
        // finalNma) and, when the new mode list was empty, both are null.
        Promise<Void> waiting = controller.waitForActiveChanged(structure, null, null);

        assertNotNull(waiting);
        assertTrue("nothing to wait for: the promise is complete at once", waiting.isDone());
        assertFalse(waiting.toCompletableFuture().isCompletedExceptionally());
    }
}
