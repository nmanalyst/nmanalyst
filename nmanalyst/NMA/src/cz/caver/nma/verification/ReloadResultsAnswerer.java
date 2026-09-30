package cz.caver.nma.verification;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import javax.swing.JDialog;
import javax.swing.JOptionPane;

/**
 * Answers the Tunnel panel's "Reload results?" question with No, the way its No button does: the button of a
 * JOptionPane sets the pane's value to the option it stands for ({@code JOptionPane.NO_OPTION} for a YES_NO
 * question), and the dialog closes on that change. The verification session never reuses earlier tunnel results.
 */
public final class ReloadResultsAnswerer {

    /** The title of the dialog TunnelTopComponent.compute() shows before a run that could reuse earlier results. */
    public static final String TITLE = "Reload results?";

    private ReloadResultsAnswerer() {
    }

    /**
     * If the window is the "Reload results?" dialog, answers it No and returns true. Call on the event thread.
     *
     * @param window any window
     * @return whether the window was that dialog and was answered
     */
    public static boolean answerNo(Window window) {
        if (!(window instanceof JDialog) || !TITLE.equals(((JDialog) window).getTitle())) {
            return false;
        }
        JOptionPane pane = findOptionPane(window);
        if (pane == null) {
            return false;
        }
        pane.setValue(JOptionPane.NO_OPTION);
        return true;
    }

    /**
     * Answers No every open "Reload results?" dialog. Call on the event thread.
     *
     * @return how many were answered
     */
    public static int answerOpenDialogs() {
        int answered = 0;
        for (Window window : Window.getWindows()) {
            if (window.isShowing() && answerNo(window)) {
                answered++;
            }
        }
        return answered;
    }

    static JOptionPane findOptionPane(Component component) {
        if (component instanceof JOptionPane) {
            return (JOptionPane) component;
        }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                JOptionPane found = findOptionPane(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
