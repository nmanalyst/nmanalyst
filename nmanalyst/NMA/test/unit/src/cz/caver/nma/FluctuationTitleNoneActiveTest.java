package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.FluctuationMath;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The Fluctuation Chart title when nothing is active. The curve then falls back to every computed mode
 * (NMAController.determineModesToUse), and the title used to name no mode at all ("Mode(s): "). It now names the modes
 * the curve uses, by the title rule of 16415518a (FluctuationMath.modeRangeLabel), followed by
 * "(all modes, none active)"; with an active set it is unchanged. The title reads the curve's modes from
 * NMAController.getFluctuationCurveModes, which asks determineModesToUse, the method the curve itself asks.
 */
public class FluctuationTitleNoneActiveTest {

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
                Files.createTempDirectory("nma-fluctuation-title-test").toString());
        controller = new NMAController();
    }

    private static int nextStructureId = 9650;

    private Structure structure;
    private List<NMA> modes;

    /** Modes 1 to 106; the fluctuations are computed for modes 7 to 106 (the six trivial modes have none). */
    @Before
    public void structureWithComputedFluctuations() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        NMAs nmas = new NMAs(1, new NMAResult(1, structure), null);
        modes = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        controller.setNmaListByStruct(structure, modes);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());
        Map<NMA, Map<Residue, Double>> raw = controller.getFluctMapRawByMode(structure);
        for (int i = 6; i < MODE_COUNT; i++) {
            raw.put(modes.get(i), new HashMap<Residue, Double>());
        }
    }

    private static List<Integer> displayed(Integer... numbers) {
        return Arrays.asList(numbers);
    }

    private static List<Integer> range(int first, int last) {
        List<Integer> numbers = new ArrayList<>();
        for (int d = first; d <= last; d++) {
            numbers.add(d);
        }
        return numbers;
    }

    private Set<Integer> curveModes() {
        Set<Integer> numbers = new TreeSet<>();
        for (NMA nma : controller.getFluctuationCurveModes(structure)) {
            numbers.add(nma.getNumber() + 1);
        }
        return numbers;
    }

    @Test
    public void withNothingActiveTheTitleNamesTheModesTheCurveUses() {
        assertEquals("7 to 106 (all modes, none active)",
                FluctuationMath.fluctuationTitleModes(Collections.<Integer>emptyList(), range(7, 106)));
        assertEquals("7, 8, 9 (all modes, none active)",
                FluctuationMath.fluctuationTitleModes(Collections.<Integer>emptyList(), displayed(9, 7, 8)));
    }

    @Test
    public void withAnActiveSetTheTitleIsUnchanged() {
        assertEquals(FluctuationMath.modeRangeLabel(displayed(11, 33, 36)),
                FluctuationMath.fluctuationTitleModes(displayed(11, 33, 36), range(7, 106)));
        assertEquals("33 to 106", FluctuationMath.fluctuationTitleModes(range(33, 106), range(7, 106)));
    }

    @Test
    public void withNothingComputedTheTitleNamesNoMode() {
        assertEquals("", FluctuationMath.fluctuationTitleModes(Collections.<Integer>emptyList(),
                Collections.<Integer>emptyList()));
    }

    /** One source: with nothing active the accessor the title reads gives every computed mode, as the curve takes. */
    @Test
    public void withNothingActiveTheCurveModesAreEveryComputedMode() {
        assertEquals(new TreeSet<>(range(7, 106)), curveModes());
    }

    @Test
    public void withASingleActiveModeTheCurveModesAreThatMode() {
        try {
            controller.setActiveModeByStruct(structure, modes.get(10), false);
        } catch (NullPointerException e) {
            // The render manager the announcement ends in is absent without the platform.
            if (!e.getStackTrace()[0].getMethodName().startsWith("changed")) {
                throw e;
            }
        }

        assertEquals(new TreeSet<>(displayed(11)), curveModes());
    }
}
