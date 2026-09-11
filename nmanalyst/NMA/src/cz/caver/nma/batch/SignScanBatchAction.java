package cz.caver.nma.batch;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.windows.WindowManager;

/**
 * Menu entry for {@link SignScanBatch}. Batch tool only.
 *
 * <p>Deliberately its own action rather than a hook into an existing one: no
 * production path reaches the phase scan, and nothing about the shipped
 * behaviour changes because this class exists.</p>
 *
 * <p><b>WHY THE MENU IS WIRED HERE AND NOT IN THE LAYER.</b> The application's
 * top-level menus are declared in {@code GUI/src/cz/caver/gui/layer.xml}, which
 * carries local-only edits and must not be modified. That layer declares
 * {@code Menu/NMA} as an EMPTY folder at position 250; every item under it is
 * contributed by an {@code @ActionReference(path = "Menu/NMA", ...)} on the
 * class that owns it — the five NMA TopComponents all sit at position 5. This
 * action follows the same mechanism, at position 900 behind a separator, so it
 * lands after the window openers and reads as the tool it is. There is no Tools
 * menu in this application.</p>
 *
 * <p>The action picks the batch root on the EDT and then SUBMITS. It never runs
 * the sweep inline — the sweep blocks on an EDT-completed future, so running it
 * on the EDT would deadlock.</p>
 *
 * @author pierreb
 */
@ActionID(category = "NMA", id = "cz.caver.nma.batch.SignScanBatchAction")
@ActionRegistration(displayName = "#CTL_SignScanBatchAction", lazy = true)
@ActionReference(path = "Menu/NMA", position = 900, separatorBefore = 890)
public final class SignScanBatchAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Phase scan batch: choose the root folder for the 32 exports");
        File defaultRoot = new File(System.getProperty("user.home"), "nmanalyst");
        if (defaultRoot.isDirectory()) {
            chooser.setCurrentDirectory(defaultRoot);
        }
        int answer = chooser.showSaveDialog(WindowManager.getDefault().getMainWindow());
        if (answer != JFileChooser.APPROVE_OPTION) {
            return;
        }

        // One field, defaulted to empty, because empty IS the historical
        // behaviour: a fixed amplitude for every combination. Anything typed
        // here becomes the shared Calpha-RMSD target the per-combination
        // amplitude is derived from, which is what puts the 32 sweeps on one
        // ladder instead of 32.
        String typed = JOptionPane.showInputDialog(
                WindowManager.getDefault().getMainWindow(),
                "Target C-alpha displacement RMSD in Angstrom for the outermost frame.\n"
                + "Leave EMPTY to sweep every combination at the fixed amplitude,\n"
                + "which is exactly what this batch did before this field existed.",
                "Phase scan batch: sweep target",
                JOptionPane.QUESTION_MESSAGE);
        if (typed == null) {
            return;                      // Cancel means cancel the whole run
        }

        Double target = null;
        typed = typed.trim();
        if (!typed.isEmpty()) {
            try {
                target = Double.valueOf(typed);
            } catch (NumberFormatException ex) {
                target = null;
            }
            if (target == null || target <= 0d || target.isNaN() || target.isInfinite()) {
                // Refuse rather than silently reverting to the fixed amplitude:
                // a typo would otherwise produce a full 32-folder run that looks
                // like the requested one and is not.
                JOptionPane.showMessageDialog(
                        WindowManager.getDefault().getMainWindow(),
                        "'" + typed + "' is not a positive number of Angstrom.\n"
                        + "Nothing was run. Re-open the tool and either type a"
                        + " positive value or leave the field empty.",
                        "Phase scan batch: not started",
                        JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        SignScanBatch.submit(chooser.getSelectedFile(), target);
    }
}
