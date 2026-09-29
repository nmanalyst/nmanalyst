package cz.caver.nma.gui;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.Color;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.DefaultListModel;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The top component's side of the one active-set rule (round BZ check 10, B3). NMATopComponent has three readers that
 * pick between the active single mode and the active combination: activeModeNumbers (slider, spinners, warning),
 * getTargetIndicesForTestListSel (the list after a list event) and updateStoredIndicesOnly (the memo of the list
 * selection). At da12c25ab all three tested the COMBINATION first, while updateTestListSel (next to them) and every
 * controller reader except refreshHeaderMarks tested the SINGLE MODE first. The rule is the single mode first.
 * <p>
 * The state with both maps set is not reachable through the setters; it is built through the map, so that the rule is
 * observable. The top component is allocated without its constructor (Unsafe) with just the two fields the readers use.
 */
public class ActiveSetRuleInTheTopComponentTest {

    private static NMAController controller;
    private static NMATopComponent topComponent;
    private static DefaultListModel<NMA> listModel;

    private Structure structure;
    private List<NMA> modes;

    @BeforeClass
    public static void install() throws Exception {
        MockServices.setServices(Configuration.class, LogController.class, StructureController.class,
                DynamicsController.class, TunnelController.class, WorkspaceControllerImpl.class);
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-tc-rule-test").toString());
        controller = new NMAController();

        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe) uf.get(null);
        topComponent = (NMATopComponent) unsafe.allocateInstance(NMATopComponent.class);
        set("nmaController", controller);
        listModel = new DefaultListModel<>();
        set("testListSelModel", listModel);
    }

    private static void set(String field, Object value) throws Exception {
        Field f = NMATopComponent.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(topComponent, value);
    }

    private static int nextStructureId = 9990;

    @Before
    public void freshStructure() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        NMAs nmas = new NMAs(1, new NMAResult(1, structure), null);
        modes = new ArrayList<>();
        listModel.clear();
        for (int i = 0; i < 40; i++) {
            NMA nma = new NMA(i, i, nmas);
            modes.add(nma);
            listModel.addElement(nma);
        }
        controller.setNmaListByStruct(structure, modes);
    }

    private NMA mode(int displayed) {
        return modes.get(displayed - 1);
    }

    private NMACombination combinationOf(int... displayed) {
        LinkedHashSet<NMA> members = new LinkedHashSet<>();
        for (int d : displayed) {
            members.add(mode(d));
        }
        return new NMACombination(controller.generateNMACombinationId(), structure, members, Color.CYAN);
    }

    private static Set<Integer> displayed(Set<Integer> zeroBased) {
        Set<Integer> s = new TreeSet<>();
        for (int n : zeroBased) {
            s.add(n + 1);
        }
        return s;
    }

    @SuppressWarnings("unchecked")
    private Set<Integer> activeModeNumbersOfTheTopComponent() throws Exception {
        Method m = NMATopComponent.class.getDeclaredMethod("activeModeNumbers", Structure.class);
        m.setAccessible(true);
        return displayed((Set<Integer>) m.invoke(topComponent, structure));
    }

    private Set<Integer> listIndicesOfTheTopComponent() {
        Set<Integer> zeroBasedIndices = topComponent.getTargetIndicesForTestListSel(
                controller.getActiveModeByStruct(structure), controller.getActiveCombinationByStruct(structure));
        Set<Integer> s = new TreeSet<>();
        for (int idx : zeroBasedIndices) {
            s.add(listModel.get(idx).getNumber() + 1);
        }
        return s;
    }

    private Set<Integer> byGetActiveModes() {
        Set<Integer> s = new TreeSet<>();
        for (NMA nma : controller.getActiveModes(structure)) {
            s.add(nma.getNumber() + 1);
        }
        return s;
    }

    private void bothInstalled() {
        controller.setActiveModeByStruct(structure, mode(11), false);
        controller.getActiveCombinationStructMap().put(structure, combinationOf(30, 31, 32));
    }

    /**
     * Single mode 11 and combination {30,31,32} both installed. Every reader must say the same thing: the rule of
     * record is mode first, the side of getActiveModes.
     */
    @Test
    public void activeModeNumbersOfTheTopComponentAgreesWithGetActiveModes() throws Exception {
        bothInstalled();
        Set<Integer> rule = byGetActiveModes();
        assertEquals("getActiveModes is the rule of record", new TreeSet<>(java.util.Arrays.asList(11)), rule);

        assertEquals("NMATopComponent.activeModeNumbers (slider, spinners, warning) disagrees with getActiveModes",
                rule, activeModeNumbersOfTheTopComponent());
    }

    @Test
    public void listIndicesOfTheTopComponentAgreeWithGetActiveModes() throws Exception {
        bothInstalled();

        assertEquals("NMATopComponent.getTargetIndicesForTestListSel (the list after a list event) disagrees with "
                + "getActiveModes", byGetActiveModes(), listIndicesOfTheTopComponent());
    }

    /** The memo of the list selection, written by updateStoredIndicesOnly, follows the same rule. */
    @Test
    public void storedListIndicesOfTheTopComponentAgreeWithGetActiveModes() throws Exception {
        NMAs nmas = modes.get(0).getNmas();
        NMAResult result = nmas.getNMAResult();
        result.setNMAs(nmas);
        nmas.getNMAList().addAll(modes);
        controller.storeLatestNMAResult(structure, result);
        bothInstalled();

        Method m = NMATopComponent.class.getDeclaredMethod("updateStoredIndicesOnly", Structure.class);
        m.setAccessible(true);
        m.invoke(topComponent, structure);

        List<NMA> listed = controller.getAllModesForAllAvailableModeList(structure);
        Set<Integer> stored = new TreeSet<>();
        for (int idx : controller.getTestListSelIndexSetByStruct(structure)) {
            stored.add(listed.get(idx).getNumber() + 1);
        }
        assertEquals("NMATopComponent.updateStoredIndicesOnly (the memo of the list selection) disagrees with "
                + "getActiveModes", byGetActiveModes(), stored);
    }
}
