package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.visualization.IDataType;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.Color;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * A cached restore (NMAController.updateActiveModeReferencesForChain, a chain change that finds its result
 * in the cache) whose result keeps fewer than two modes of the active combination drops the combination.
 * The set is then empty, and it is announced with the activeNMACombinationsChanged(null) an emptied
 * combination fires elsewhere, as the dropped single mode is announced (EmptiedActiveSetBeltsTest), so the
 * list, the slider and the charts follow it. It used to be dropped in silence.
 * <p>
 * The controller has the shared stand-in render manager ({@link NoRenderManager}), so the announcement
 * runs to its end as in the application.
 */
public class CachedRestoreDroppedCombinationTest {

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
                Files.createTempDirectory("nma-restore-dropped-combination-test").toString());
        controller = new NMAController();
        NoRenderManager.installOn(controller);
    }

    private static int nextStructureId = 9600;

    private Structure structure;
    private List<NMA> modes;
    private final List<String> announcements = new ArrayList<>();
    private NMACombinationListener listener;

    @Before
    public void freshStructureAndListener() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        NMAs nmas = new NMAs(1, new NMAResult(1, structure), null);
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

    private void activate(Integer... displayed) {
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d : displayed) {
            members.add(modes.get(d - 1));
        }
        controller.setActiveCombinationByStruct(structure,
                new NMACombination(controller.generateNMACombinationId(), structure, members, Color.CYAN),
                false, false);
        announcements.clear();
    }

    /** A restored result with modes 1 to {@code count}, as a chain change that finds it in the cache installs it. */
    private NMAResult restoredResultWithModes(int count) throws Exception {
        NMAResult restored = new NMAResult(2, structure);
        NMAs restoredNmas = new NMAs(2, restored, null);
        restored.setNMAs(restoredNmas);
        restoredNmas.setComputedForChainList(new ArrayList<String>(Arrays.asList("A")));
        for (int i = 0; i < count; i++) {
            restoredNmas.getNMAList().add(new NMA(200 + i, i, restoredNmas));
        }
        return restored;
    }

    private Set<Integer> activeModes() {
        Set<Integer> active = new TreeSet<>();
        for (NMA nma : controller.getActiveModes(structure)) {
            active.add(nma.getNumber() + 1);
        }
        return active;
    }

    /** The restored result has modes 1 to 60; none of the combination 90 to 95 is in it. */
    @Test
    public void aRestoreThatKeepsNoModeOfTheCombinationAnnouncesTheEmptySet() throws Exception {
        activate(90, 91, 92, 93, 94, 95);

        controller.updateActiveModeReferencesForChain(structure, restoredResultWithModes(60));

        assertEquals(new TreeSet<Integer>(), activeModes());
        assertEquals("the emptied set is announced once", Arrays.asList("null"), announcements);
    }

    /** One mode of the combination {50, 90} survives in a result of 60 modes: too few for a combination. */
    @Test
    public void aRestoreThatKeepsOneModeOfTheCombinationAnnouncesTheEmptySet() throws Exception {
        activate(50, 90);

        controller.updateActiveModeReferencesForChain(structure, restoredResultWithModes(60));

        assertEquals(new TreeSet<Integer>(), activeModes());
        assertEquals("the emptied set is announced once", Arrays.asList("null"), announcements);
    }

    /** The announcement is for an emptied set only: a restore that keeps the combination announces nothing. */
    @Test
    public void aRestoreThatKeepsTheCombinationAnnouncesNothing() throws Exception {
        activate(11, 33, 36);

        controller.updateActiveModeReferencesForChain(structure, restoredResultWithModes(60));

        assertEquals(new TreeSet<>(Arrays.asList(11, 33, 36)), activeModes());
        assertTrue("nothing emptied, nothing announced: " + announcements, announcements.isEmpty());
    }
}
