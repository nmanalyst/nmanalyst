package cz.caver.nma.gui;

import java.awt.event.InputEvent;

/**
 * The platform-dependent chart selection gesture, in one place.
 *
 * <p>
 * The selection modifier is NOT Ctrl on macOS. {@code AbstractDataItemShape}
 * and {@code CanvasPanel} both set {@code selectionMask = ALT_MASK} there,
 * citing Apple's note that Ctrl cannot be used for mouse drags (Ctrl+click is
 * turned into a popup trigger by the OS, so it is not even a left click by the
 * time a listener sees it). Every message that tells the user which key to hold
 * must be derived from the SAME test, or it will be wrong on one platform.</p>
 *
 * <p>
 * This cost a full investigation: the CNMV column-header path selected through
 * a silent stream filter, so a Ctrl+click on macOS did nothing, logged nothing,
 * and said nothing, and the missing {@code [CONFORMER_PROVENANCE]} record that
 * resulted was read as a logging failure rather than a gesture that never
 * landed.</p>
 *
 * <p>
 * The os-name test is duplicated from {@code AbstractDataItemShape} rather than
 * shared, because that class lives in the visualization-api module and NMA must
 * not force a version bump there for a string. {@link #isMac(String)} is pure
 * and takes the os name so the mapping can be unit-tested on any host.</p>
 */
public final class SelectionGesture {

    private SelectionGesture() {
    }

    /**
     * Mirrors {@code AbstractDataItemShape}'s test exactly: lower-cased
     * {@code os.name} starting with {@code "mac os x"}. Kept as a parameterised
     * static so a test can assert both branches without the host deciding.
     *
     * @param osName the raw {@code os.name} value, may be {@code null}
     * @return {@code true} when the ALT-based mask applies
     */
    public static boolean isMac(String osName) {
        return osName != null && osName.toLowerCase().startsWith("mac os x");
    }

    /**
     * @return {@code true} when this host uses the ALT-based selection mask
     */
    public static boolean isMac() {
        return isMac(System.getProperty("os.name"));
    }

    /**
     * The selection mask actually in force on this host, matching the value
     * {@code AbstractDataItemShape} installs on every shape.
     *
     * @return {@link InputEvent#ALT_MASK} on macOS, {@link InputEvent#CTRL_MASK}
     * elsewhere
     */
    public static int selectionMask() {
        return isMac() ? InputEvent.ALT_MASK : InputEvent.CTRL_MASK;
    }

    /**
     * The key name to show the user, e.g. {@code "Option"} or {@code "Ctrl"}.
     *
     * @param osName the raw {@code os.name} value
     * @return the modifier name for that platform
     */
    public static String modifierName(String osName) {
        return isMac(osName) ? "Option" : "Ctrl";
    }

    /**
     * @return the modifier name for this host
     */
    public static String modifierName() {
        return modifierName(System.getProperty("os.name"));
    }

    /**
     * The full gesture as shown to the user, e.g. {@code "Option+click"}.
     *
     * @return the gesture description for this host
     */
    public static String gesture() {
        return modifierName() + "+click";
    }

    /**
     * Renders the modifier bits actually received, for a diagnostic log line.
     * A miss reported without this cannot distinguish "hit nothing" from "held
     * the wrong key", which is the whole difficulty this class exists for.
     *
     * @param modifiers the legacy {@code getModifiers()} bitmask
     * @return a readable list, or {@code "none"}
     */
    public static String describeModifiers(int modifiers) {
        StringBuilder sb = new StringBuilder();
        if ((modifiers & InputEvent.CTRL_MASK) != 0) {
            sb.append("Ctrl+");
        }
        if ((modifiers & InputEvent.ALT_MASK) != 0) {
            sb.append("Alt/Option+");
        }
        if ((modifiers & InputEvent.SHIFT_MASK) != 0) {
            sb.append("Shift+");
        }
        if ((modifiers & InputEvent.META_MASK) != 0) {
            sb.append("Meta/Cmd+");
        }
        if (sb.length() == 0) {
            return "none";
        }
        sb.setLength(sb.length() - 1);
        return sb.toString();
    }
}
