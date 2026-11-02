package cz.caver.nma.workspace;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.AbstractButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/**
 * Drives the modal dialogs of the workspace save and load from a test thread, as a user would: it waits for a dialog
 * to show, reads its texts, types into its first text field and presses its buttons. Every action on a component runs
 * on the event thread, posted with invokeLater, since a pressed button may open a further modal dialog.
 */
final class ModalDriver {

    /** How long a test waits for a dialog or a state before it fails. */
    static final long WAIT_MS = 120_000;

    private ModalDriver() {
    }

    /** The first showing dialog that satisfies the condition, waited for up to {@link #WAIT_MS}. */
    static Dialog waitForDialog(Predicate<Dialog> condition) throws InterruptedException {
        long end = System.currentTimeMillis() + WAIT_MS;
        while (System.currentTimeMillis() < end) {
            for (Window w : Window.getWindows()) {
                if (w instanceof Dialog && w.isShowing() && condition.test((Dialog) w)) {
                    return (Dialog) w;
                }
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no such dialog showed within " + WAIT_MS + " ms; showing: " + showingTitles());
    }

    static Dialog waitForTitle(String title) throws InterruptedException {
        return waitForDialog(d -> title.equals(d.getTitle()));
    }

    /** A showing dialog whose texts hold the fragment. */
    static Dialog waitForText(String fragment) throws InterruptedException {
        return waitForDialog(d -> String.join("\n", texts(d)).contains(fragment));
    }

    static List<String> showingTitles() {
        List<String> titles = new ArrayList<>();
        for (Window w : Window.getWindows()) {
            if (w instanceof Dialog && w.isShowing()) {
                titles.add(((Dialog) w).getTitle());
            }
        }
        return titles;
    }

    /** The texts of the labels and text components of a window, in component order. */
    static List<String> texts(Container root) {
        List<String> texts = new ArrayList<>();
        collect(root, texts);
        return texts;
    }

    private static void collect(Component c, List<String> texts) {
        if (c instanceof JLabel && ((JLabel) c).getText() != null) {
            texts.add(((JLabel) c).getText());
        } else if (c instanceof JTextComponent && ((JTextComponent) c).getText() != null) {
            texts.add(((JTextComponent) c).getText());
        }
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                collect(child, texts);
            }
        }
    }

    /** The showing, enabled button of the given text (a file chooser lists a hidden second Open button). */
    static AbstractButton button(Container root, String text) {
        List<AbstractButton> found = new ArrayList<>();
        find(root, AbstractButton.class, found);
        for (AbstractButton b : found) {
            if (text.equals(b.getText()) && b.isShowing() && b.isEnabled()) {
                return b;
            }
        }
        return null;
    }

    static <T> void find(Component c, Class<T> type, List<T> found) {
        if (type.isInstance(c)) {
            found.add(type.cast(c));
        }
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                find(child, type, found);
            }
        }
    }

    static void press(Container root, String text) {
        AbstractButton b = button(root, text);
        if (b == null) {
            throw new AssertionError("no showing, enabled button '" + text + "' in " + texts(root));
        }
        SwingUtilities.invokeLater(b::doClick);
    }

    /** Types the text into the first text field of the window. */
    static void type(Container root, String text) throws Exception {
        List<JTextComponent> fields = new ArrayList<>();
        find(root, JTextComponent.class, fields);
        if (fields.isEmpty()) {
            throw new AssertionError("no text field in " + texts(root));
        }
        SwingUtilities.invokeAndWait(() -> fields.get(0).setText(text));
    }

    /** The file chooser inside a chooser dialog. */
    static JFileChooser chooser(Container root) {
        List<JFileChooser> found = new ArrayList<>();
        find(root, JFileChooser.class, found);
        if (found.isEmpty()) {
            throw new AssertionError("no file chooser in " + texts(root));
        }
        return found.get(0);
    }

    /** Waits until the condition holds, up to {@link #WAIT_MS}. */
    static boolean waitUntil(java.util.function.BooleanSupplier condition) throws InterruptedException {
        long end = System.currentTimeMillis() + WAIT_MS;
        while (System.currentTimeMillis() < end) {
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.sleep(50);
        }
        return condition.getAsBoolean();
    }

    /** Closes every dialog still showing, so that one test's leftovers do not reach the next. */
    static void closeAll() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof Dialog && w.isShowing()) {
                    w.dispose();
                }
            }
        });
    }
}
