package cz.caver.nma.gui;

import java.awt.event.InputEvent;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Unit tests for {@link SelectionGesture}, the platform mapping behind every
 * message that tells the user which key selects in a chart.
 *
 * <p>
 * The mapping is parameterised on the os name rather than read from the host,
 * so both branches are asserted wherever these tests run. Getting this wrong is
 * not cosmetic: on macOS the mask is ALT, a Ctrl+click selects nothing, and the
 * CNMV column path reports neither the attempt nor the failure.</p>
 */
public class SelectionGestureTest {

    @Test
    public void macOsNamesAreDetected() {
        assertTrue(SelectionGesture.isMac("Mac OS X"));
        assertTrue(SelectionGesture.isMac("mac os x"));
        // The version is appended on some JDKs; startsWith must still match.
        assertTrue(SelectionGesture.isMac("Mac OS X 26.3.1"));
    }

    @Test
    public void nonMacOsNamesAreNotDetected() {
        assertFalse(SelectionGesture.isMac("Windows 10"));
        assertFalse(SelectionGesture.isMac("Linux"));
        assertFalse(SelectionGesture.isMac(null));
        // "Mac OS" without the X is pre-OSX and does not use the AWT mask
        // this class describes; startsWith("mac os x") must reject it.
        assertFalse(SelectionGesture.isMac("Mac OS"));
    }

    @Test
    public void modifierNameFollowsThePlatform() {
        assertEquals("Option", SelectionGesture.modifierName("Mac OS X"));
        assertEquals("Ctrl", SelectionGesture.modifierName("Windows 10"));
        assertEquals("Ctrl", SelectionGesture.modifierName("Linux"));
    }

    @Test
    public void selectionMaskMatchesTheNameShownToTheUser() {
        // The two must never disagree: the mask decides whether the click
        // selects, the name tells the user which key to hold.
        int expected = SelectionGesture.isMac()
                ? InputEvent.ALT_MASK : InputEvent.CTRL_MASK;
        assertEquals(expected, SelectionGesture.selectionMask());
        assertEquals(SelectionGesture.isMac() ? "Option" : "Ctrl",
                SelectionGesture.modifierName());
        assertEquals(SelectionGesture.modifierName() + "+click",
                SelectionGesture.gesture());
    }

    @Test
    public void describeModifiersReportsWhatWasActuallyHeld() {
        assertEquals("none", SelectionGesture.describeModifiers(0));
        assertEquals("Ctrl", SelectionGesture.describeModifiers(InputEvent.CTRL_MASK));
        assertEquals("Alt/Option", SelectionGesture.describeModifiers(InputEvent.ALT_MASK));
        assertEquals("Ctrl+Alt/Option",
                SelectionGesture.describeModifiers(InputEvent.CTRL_MASK | InputEvent.ALT_MASK));
        assertEquals("Ctrl+Shift",
                SelectionGesture.describeModifiers(InputEvent.CTRL_MASK | InputEvent.SHIFT_MASK));
    }
}
