package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import cz.visitlab.data.AbstractActivityController;
import cz.visitlab.gui.controls.ActivatableDataPanel;
import cz.visitlab.gui.controls.RowPressGesture;
import cz.visitlab.gui.molecule.structure.StructurePanel;
import cz.visitlab.gui.molecule.tunnel.TunnelPanel;
import cz.visitlab.gui.molecule.tunnel.TunnelResultPanel;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import org.junit.Before;
import org.junit.Test;
import org.openide.util.Utilities;

/**
 * Every list of rows reads a left-button press the same way: {@link RowPressGesture} decides whether the press keeps
 * the other active rows, for the rows of structures, of tunnel results and of tunnels alike. On macOS, where a press
 * with Control never arrives as a left-button press, Command and Option therefore add a row in each of those lists.
 *
 * <p>The row under test is a plain row of the lists' common base class, pressed through that class's own handler; the
 * rule it asks its list for is recorded. What the platform contributes is read as the application reads it, so the
 * test holds on either platform.</p>
 */
public class RowPressDefaultTest {

    /** A list's activity with nothing behind it. */
    private static final class Items extends AbstractActivityController<Structure> {

        @Override
        protected void onActiveDataItemAdded(Structure item) {
        }

        @Override
        protected void onActiveDataItemAdded(List<Structure> items) {
        }

        @Override
        protected void onActiveDataItemRemoved(Structure item) {
        }

        @Override
        protected void onActiveDataItemRemoved(List<Structure> items) {
        }
    }

    /** A row of the base class that writes down what a press asks of its list. */
    private static final class Row extends ActivatableDataPanel<Structure> {

        final List<String> asked = new ArrayList<>();

        Row(Structure item, Items items) {
            super(item, items, null, ROW_HEIGHT, true);
        }

        void press(int modifiers) {
            wrapperPanelMousePressedMy(new MouseEvent(this, MouseEvent.MOUSE_PRESSED, 0L, modifiers | InputEvent.BUTTON1_DOWN_MASK,
                    1, 1, 1, false, MouseEvent.BUTTON1));
        }

        @Override
        protected void activateImpl(ActivationRules rules) {
            asked.add(rules.name());
        }

        @Override
        protected void deactivateImpl(DeactivationRules rules) {
            asked.add(rules.name());
        }

        @Override
        protected void onPanelClosed() {
        }

        @Override
        protected String getTitle() {
            return "row";
        }

        @Override
        protected String getToolTip() {
            return "row";
        }
    }

    /** The height the lists give a row; any height will do for a row that is never shown. */
    private static final int ROW_HEIGHT = 20;

    private Items items;
    private Structure first;
    private Structure second;
    private Row row;

    @Before
    public void twoItemsTheFirstActive() {
        items = new Items();
        first = new Structure();
        first.setId(1);
        second = new Structure();
        second.setId(2);
        items.addActiveDataItem(first);
        row = new Row(second, items);
    }

    @Test
    public void aPressOnAnInactiveRowKeepsTheRestWhenTheGestureSaysSo() {
        for (int modifiers : new int[]{InputEvent.META_DOWN_MASK, InputEvent.ALT_DOWN_MASK, InputEvent.CTRL_DOWN_MASK, 0}) {
            row.asked.clear();
            row.press(modifiers);
            assertEquals("press with " + InputEvent.getModifiersExText(modifiers) + " on an inactive row",
                    keepsTheRest(modifiers) ? "ACTIVATE_THIS_AND_KEEP_REST" : "ACTIVATE_THIS_AND_DEACTIVATE_REST", row.asked.toString()
                            .replace("[", "").replace("]", ""));
        }
    }

    @Test
    public void aPressOnAnActiveRowOfTwoTakesItOutWhenTheGestureSaysSo() {
        items.addActiveDataItem(second);
        for (int modifiers : new int[]{InputEvent.META_DOWN_MASK, InputEvent.ALT_DOWN_MASK, InputEvent.CTRL_DOWN_MASK, 0}) {
            row.asked.clear();
            row.press(modifiers);
            assertEquals("press with " + InputEvent.getModifiersExText(modifiers) + " on an active row of two",
                    keepsTheRest(modifiers) ? "DEACTIVATE_THIS_AND_KEEP_REST" : "KEEP_THIS_DEACTIVATE_REST", row.asked.toString()
                            .replace("[", "").replace("]", ""));
        }
    }

    /** No list reads the press its own way: the rows of structures, tunnel results and tunnels take the common rule. */
    @Test
    public void theRowsOfEveryListTakeTheCommonRule() throws Exception {
        for (Class<?> list : new Class<?>[]{StructurePanel.class, TunnelResultPanel.class, TunnelPanel.class}) {
            Class<?> declaring = null;
            for (Class<?> c = list; c != null && declaring == null; c = c.getSuperclass()) {
                try {
                    c.getDeclaredMethod("keepsOtherItemsActive", MouseEvent.class);
                    declaring = c;
                } catch (NoSuchMethodException none) {
                    // looked for in the superclass
                }
            }
            assertSame("the class that decides for " + list.getSimpleName(), ActivatableDataPanel.class, declaring);
        }
    }

    /** What the application's rule says of these modifiers on this platform. */
    private static boolean keepsTheRest(int modifiers) {
        return RowPressGesture.keepsTheRest(modifiers | InputEvent.BUTTON1_DOWN_MASK, Utilities.isMac());
    }
}
