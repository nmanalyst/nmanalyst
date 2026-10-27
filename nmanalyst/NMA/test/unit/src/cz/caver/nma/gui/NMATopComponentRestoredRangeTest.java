package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The NMA window built by a workspace load after the restore's events (the load's last step builds it, for its second
 * pass, after the restored combination's event went by) shows the restored set's span: the second pass ends with the
 * window's own range. It writes nothing back: the controller's range and the active set stay what the load restored.
 * A window built before the restore, which the combination's event reached, ends the same way.
 * <p>
 * The REAL NMATopComponent is driven, see {@link NMATopComponentSliderMaximumFixture}; the second pass is the
 * controller's own (NMAController.showRestoredSelectionInWindow), with the list selection the first pass stores.
 */
public class NMATopComponentRestoredRangeTest {

    private NMATopComponentSliderMaximumFixture fixture;

    @BeforeClass
    public static void installControllersAndQuietTheEventThread() throws Exception {
        NMATopComponentSliderMaximumFixture.install();
    }

    @AfterClass
    public static void restoreTheEventThread() {
        NMATopComponentSliderMaximumFixture.uninstall();
    }

    /** The window as the load's last step builds it: the form default range 7 to 33 under the maximum 106. */
    @Before
    public void aWindowWithItsList() throws Exception {
        fixture = new NMATopComponentSliderMaximumFixture();
        fixture.set("testListSel", new JList<>(new DefaultListModel<NMA>()));
        fixture.storeResult();
    }

    @After
    public void leaveTheSharedControllersAsTheyWere() {
        fixture.dispose();
    }

    @Test
    public void aWindowBuiltAfterTheRestoreShowsTheRestoredRange() throws Exception {
        restored(range(7, 106));

        secondPass();

        assertEquals("slider and spinners; " + fixture.widgets(), "7-106 / 7-106", rangeShown());
        assertEquals(fixture.widgets(), "memo [7, 106], controller slider range [7, 106]",
                fixture.memoAndControllerRange());
        assertEquals("active set", "7-106", fixture.activeModes());
        assertEquals("list selection", 100, fixture.topComponent.getTestListSel().getSelectedIndices().length);
    }

    @Test
    public void aWindowBuiltAfterTheRestoreShowsASpanAboveTheFormDefault() throws Exception {
        restored(11, 33, 61, 63, 69, 130);

        secondPass();

        assertEquals("slider and spinners; " + fixture.widgets(), "11-130 / 11-130", rangeShown());
        assertEquals("right label; " + fixture.widgets(), "1221", fixture.maxLabel.getText());
        assertEquals("slider maximum; " + fixture.widgets(), 1221, fixture.slider.getMaximum());
        assertEquals(fixture.widgets(), "memo [11, 130], controller slider range [11, 130]",
                fixture.memoAndControllerRange());
        assertEquals("active set", "11,33,61,63,69,130", fixture.activeModes());
        assertTrue("the discontinuous set's warning is hidden", !"hidden".equals(fixture.warning()));
    }

    /** A window the restore's event reached (built before it) ends as one built after it. */
    @Test
    public void aWindowBuiltBeforeTheRestoreEndsTheSame() throws Exception {
        for (int[] set : new int[][]{range(7, 106), {11, 33, 61, 63, 69, 130}}) {
            fixture.dispose();
            fixture = new NMATopComponentSliderMaximumFixture();
            fixture.set("testListSel", new JList<>(new DefaultListModel<NMA>()));
            fixture.storeResult();
            restored(set);
            fixture.syncSliderFromActiveSelection();    // the restored combination's event
            String afterTheEvent = rangeShown() + "; " + fixture.memoAndControllerRange();

            secondPass();

            assertEquals(afterTheEvent, rangeShown() + "; " + fixture.memoAndControllerRange());
            int[] span = {set[0], set[set.length - 1]};
            assertEquals(span[0] + "-" + span[1] + " / " + span[0] + "-" + span[1], rangeShown());
        }
    }

    /**
     * The second pass writes nothing back: the controller's range stays what it held (here set apart from the
     * restored span, so that a write would show), and so does the active set.
     */
    @Test
    public void theWindowsRangeWritesNothingBack() throws Exception {
        restored(11, 33, 61, 63, 69, 130);
        NMATopComponentSliderMaximumFixture.controller.setModeRangeSliderValue(fixture.structure, 8, 50);

        secondPass();

        assertEquals("slider and spinners; " + fixture.widgets(), "11-130 / 11-130", rangeShown());
        Map.Entry<Integer, Integer> range = NMATopComponentSliderMaximumFixture.controller
                .getModeRangeSliderValue(fixture.structure);
        assertEquals("controller slider range", "[8, 50]", "[" + range.getKey() + ", " + range.getValue() + "]");
        assertEquals("active set", "11,33,61,63,69,130", fixture.activeModes());
    }

    /**
     * What the load leaves before the second pass: the restored set active (no event reached the window), the
     * controller's range at its span (processAfterLoad), the list's selection stored by the first pass, and the
     * structure's normal modes loaded.
     */
    private void restored(int... displayed) throws Exception {
        NMAController controller = NMATopComponentSliderMaximumFixture.controller;
        fixture.setActive(displayed);
        controller.setModeRangeSliderValue(fixture.structure, displayed[0], displayed[displayed.length - 1]);
        Set<Integer> indices = new TreeSet<>();
        for (int d : displayed) {
            indices.add(d - 1);
        }
        controller.setTestListSelIndexMapByStruct(fixture.structure, indices);
        loadingComplete().put(fixture.structure, new AtomicBoolean(true));
    }

    /** The load's second pass for the structure the window shows (package-private in the controller's package). */
    private void secondPass() throws Exception {
        Method pass = NMAController.class.getDeclaredMethod("showRestoredSelectionInWindow",
                NMATopComponent.class, Structure.class);
        pass.setAccessible(true);
        Exception[] failed = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                pass.invoke(NMATopComponentSliderMaximumFixture.controller, fixture.topComponent, fixture.structure);
            } catch (InvocationTargetException e) {
                failed[0] = e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
            } catch (IllegalAccessException e) {
                failed[0] = e;
            }
        });
        if (failed[0] != null) {
            throw failed[0];
        }
        NMATopComponentSliderMaximumFixture.flush();
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, AtomicBoolean> loadingComplete() throws Exception {
        Field f = NMAController.class.getDeclaredField("normalModeLoadingCompleteByStructure");
        f.setAccessible(true);
        return (Map<Object, AtomicBoolean>) f.get(NMATopComponentSliderMaximumFixture.controller);
    }

    private static int[] range(int lower, int upper) {
        int[] d = new int[upper - lower + 1];
        for (int i = 0; i < d.length; i++) {
            d[i] = lower + i;
        }
        return d;
    }

    private String rangeShown() {
        return fixture.slider.getLowerValue() + "-" + fixture.slider.getUpperValue() + " / "
                + fixture.lowerSpinner.getValue() + "-" + fixture.upperSpinner.getValue();
    }
}
