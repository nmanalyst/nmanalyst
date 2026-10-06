package cz.visitlab.gui.controls;

import java.awt.event.InputEvent;

/**
 * What the modifier keys of a left-button press on a row ask for.
 *
 * <p>A row of a list of data items is activated by a press. A plain press makes it the only active one. With the
 * "keep the rest" key held, the press adds the row to the active ones, or takes an active row out of them. On Windows
 * and Linux that key is Control. On macOS a press with Control is the system's secondary click and never arrives as a
 * left-button press (the platform hands it on as a right-button press, which opens the row's menu), so there the
 * Command key and the Option key do it.</p>
 *
 * <p>The keys are read from the extended modifiers ({@link InputEvent#getModifiersEx()}). The older masks share
 * their bits with the mouse buttons: with them a right-button press reads as Meta and a middle-button press as
 * Alt.</p>
 *
 * <p>Pure: the modifiers and the platform in, a boolean out, so that both platforms are tested on either.</p>
 *
 * @author pierreb
 */
public final class RowPressGesture {

    private RowPressGesture() {
    }

    /**
     * @param modifiersEx the extended modifiers of the press
     * @param mac         whether the platform is macOS
     * @return whether the press keeps the other active rows as they are: Control on every platform, and on macOS
     *         also Command or Option
     */
    public static boolean keepsTheRest(int modifiersEx, boolean mac) {
        if ((modifiersEx & InputEvent.CTRL_DOWN_MASK) != 0) {
            return true;
        }
        return mac && (modifiersEx & (InputEvent.META_DOWN_MASK | InputEvent.ALT_DOWN_MASK)) != 0;
    }
}
