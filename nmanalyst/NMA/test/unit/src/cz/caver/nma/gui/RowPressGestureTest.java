package cz.caver.nma.gui;

import cz.visitlab.gui.controls.RowPressGesture;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import javax.swing.JLabel;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Which press on a structure's row adds it to the active structures. On Windows and Linux the Control key, as before.
 * On macOS a press with Control is the system's secondary click and never arrives as a left-button press, so the
 * Command key and the Option key do it there. The platform is an argument, so both are tested on either.
 */
public class RowPressGestureTest {

    private static final boolean MAC = true;
    private static final boolean NOT_MAC = false;
    private static final int LEFT = InputEvent.BUTTON1_DOWN_MASK;

    @Test
    public void onMacCommandAddsTheRow() {
        assertTrue(RowPressGesture.keepsTheRest(LEFT | InputEvent.META_DOWN_MASK, MAC));
    }

    @Test
    public void onMacOptionAddsTheRow() {
        assertTrue(RowPressGesture.keepsTheRest(LEFT | InputEvent.ALT_DOWN_MASK, MAC));
    }

    @Test
    public void onMacAPlainPressAndAShiftPressDoNot() {
        assertFalse(RowPressGesture.keepsTheRest(LEFT, MAC));
        assertFalse(RowPressGesture.keepsTheRest(LEFT | InputEvent.SHIFT_DOWN_MASK, MAC));
    }

    @Test
    public void onWindowsAndLinuxControlAddsTheRowAsBefore() {
        assertTrue(RowPressGesture.keepsTheRest(LEFT | InputEvent.CTRL_DOWN_MASK, NOT_MAC));
    }

    @Test
    public void onWindowsAndLinuxTheMetaKeyAndAltDoNot() {
        assertFalse(RowPressGesture.keepsTheRest(LEFT | InputEvent.META_DOWN_MASK, NOT_MAC));
        assertFalse(RowPressGesture.keepsTheRest(LEFT | InputEvent.ALT_DOWN_MASK, NOT_MAC));
        assertFalse(RowPressGesture.keepsTheRest(LEFT, NOT_MAC));
        assertFalse(RowPressGesture.keepsTheRest(LEFT | InputEvent.SHIFT_DOWN_MASK, NOT_MAC));
    }

    @Test
    public void controlStillCountsOnMacShouldSuchAPressEverArrive() {
        assertTrue(RowPressGesture.keepsTheRest(LEFT | InputEvent.CTRL_DOWN_MASK, MAC));
    }

    @Test
    public void aRightButtonPressIsNotCommandAndAMiddleButtonPressIsNotOption() {
        // the older masks share their bits with the buttons: this is why the extended modifiers are read
        JLabel row = new JLabel();
        MouseEvent right = new MouseEvent(row, MouseEvent.MOUSE_PRESSED, 0L, InputEvent.BUTTON3_DOWN_MASK, 1, 1, 1, false,
                MouseEvent.BUTTON3);
        MouseEvent middle = new MouseEvent(row, MouseEvent.MOUSE_PRESSED, 0L, InputEvent.BUTTON2_DOWN_MASK, 1, 1, 1, false,
                MouseEvent.BUTTON2);
        assertTrue("the fixture is vacuous: a right-button press no longer reads as Meta", right.isMetaDown());
        assertTrue("the fixture is vacuous: a middle-button press no longer reads as Alt", middle.isAltDown());
        assertFalse(RowPressGesture.keepsTheRest(right.getModifiersEx(), MAC));
        assertFalse(RowPressGesture.keepsTheRest(middle.getModifiersEx(), MAC));
    }
}
