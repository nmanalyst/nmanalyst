package cz.caver.nma.gui.fluctuation;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentMap;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * (card R242) The fluctuation window's and panel's maps of apply 228's inventory, and the two maps of the panel's
 * residue axis: each is a synchronized map, never a plain one, once the window and its panel are built, and after
 * each of the axis's two places that make its maps again (its configuration for no structure and for one). The
 * controller's maps are SharedMapsSynchronizedTest's. The window is the fixture's, disposed at the end.
 */
public class FluctuationMapsSynchronizedTest {

    static final String[] WINDOW = {"initialLowerSliderValueMapByStruct", "initialUpperSliderValueMapByStruct",
        "maxModeValueByStruct", "persistentChainSelectionByStruct"};
    static final String[] PANEL = {"seriesByStruct", "currentSeriesCacheKeyByStruct", "comparativeHasBeenChangedByStruct",
        "alignmentToggleHasBeenChangedByStruct", "chainFluctuationsHasBeenChangedByStruct",
        "alignedResdiuesByAlignmentIndex", "seriesKeyToChain"};
    static final String[] AXIS = {"chainOffsets", "chainEnds"};

    @BeforeClass
    public static void installControllersAndQuietTheEventThread() throws Exception {
        FluctuationTopComponentFixture.install();
    }

    @AfterClass
    public static void restoreTheEventThread() {
        FluctuationTopComponentFixture.uninstall();
    }

    static boolean shared(Object map) {
        return map instanceof ConcurrentMap
                || map != null && map.getClass().getName().startsWith("java.util.Collections$Synchronized");
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    static List<String> plain(Class<?> type, Object owner, String... names) throws Exception {
        List<String> found = new ArrayList<>();
        for (String name : names) {
            Field f = field(type, name);
            Object map = f.get(Modifier.isStatic(f.getModifiers()) ? null : owner);
            if (!shared(map)) {
                found.add(type.getSimpleName() + "." + name + ": " + (map == null ? "null" : map.getClass().getName()));
            }
        }
        return found;
    }

    private static void configure(Object axis, Structure structure) throws Exception {
        Method m = axis.getClass().getDeclaredMethod("updateChainConfiguration", Structure.class);
        m.setAccessible(true);
        Exception[] thrown = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                m.invoke(axis, structure);
            } catch (Exception ex) {
                thrown[0] = ex;
            }
        });
        if (thrown[0] != null) {
            throw thrown[0];
        }
    }

    /**
     * Takes the fixture's structure out of the shared controller's maps (its modes, NMA result, GUI state, active
     * combination and the rest), by the controller's own two removal steps; the fixture's dispose takes it only out of
     * the structure controller's lists.
     */
    private static void forget(Structure s) throws Exception {
        NMAController c = FluctuationTopComponentFixture.controller;
        c.removeFromModeDataMapsByStruct(s);
        Method m = NMAController.class.getDeclaredMethod("removeFromStructureDataMapsByStruct", Structure.class);
        m.setAccessible(true);
        m.invoke(c, s);
    }

    @Test
    public void theWindowThePanelAndItsAxisHoldNoPlainMap() throws Exception {
        FluctuationTopComponentFixture fixture = new FluctuationTopComponentFixture();
        try {
            FluctuationPanel panel = fixture.component.getFluctuationPanel();
            List<String> found = new ArrayList<>(plain(FluctuationTopComponent.class, fixture.component, WINDOW));
            found.addAll(plain(FluctuationPanel.class, panel, PANEL));
            Object axis = field(FluctuationPanel.class, "chainAwareXAxis").get(panel);
            assertTrue("the panel has its residue axis", axis != null);
            found.addAll(plain(axis.getClass(), axis, AXIS));
            configure(axis, null);
            for (String s : plain(axis.getClass(), axis, AXIS)) {
                found.add("after the configuration for no structure: " + s);
            }
            configure(axis, fixture.structure);
            for (String s : plain(axis.getClass(), axis, AXIS)) {
                found.add("after the configuration for a structure: " + s);
            }
            assertEquals("the plain maps", new ArrayList<String>(), found);
        } finally {
            fixture.dispose();
            forget(fixture.structure);
        }
        // the class leaves nothing of the fixture's structure in the shared controller (review R2)
        NMAController c = FluctuationTopComponentFixture.controller;
        Structure s = fixture.structure;
        assertNull("its modes", NMAController.getNmaListByStruct(s));
        assertFalse("its NMA result", c.getLatestCompletedNMAResultByStructure(s).isPresent());
        assertFalse("its GUI state", c.getGuiSateMapByStruct().containsKey(s));
        assertNull("its active combination", c.getActiveCombinationByStruct(s));
    }
}
