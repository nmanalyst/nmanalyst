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
 * Menu entry for {@link SignScanVerificationBatch}. Batch tool only.
 *
 * <p><b>ONE CHOOSER AND NOTHING ELSE.</b> The sibling
 * {@link SignScanBatchAction} asks for a folder and then a target, because a
 * single sweep has a target to choose. This one has three fixed targets by
 * definition — they ARE the verification — so there is nothing to ask. Every
 * value that could be typed here is a value that could be typed wrongly, and a
 * mistyped target would produce three directories that look correct and do not
 * satisfy the identity the comparison depends on.</p>
 *
 * <p>Sits directly below the phase scan batch entry, at position 910 in the same
 * group behind the same separator, because it is the same tool run three ways.
 * The menu is wired by annotation for the reason given in
 * {@link SignScanBatchAction}: the layer file carries local-only edits.</p>
 *
 * <p>Preconditions are checked BEFORE the chooser opens. Refusing after someone
 * has picked a folder wastes the one interaction this action is trying to
 * reduce to.</p>
 *
 * @author pierreb
 */
@ActionID(category = "NMA", id = "cz.caver.nma.batch.SignScanVerificationAction")
@ActionRegistration(displayName = "#CTL_SignScanVerificationAction", lazy = true)
@ActionReference(path = "Menu/NMA", position = 910)
public final class SignScanVerificationAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        // 1. Preconditions first, so the refusal names the one thing to fix
        //    rather than appearing after a folder has been chosen.
        String missing = SignScanVerificationBatch.preflight();
        if (missing != null) {
            JOptionPane.showMessageDialog(
                    WindowManager.getDefault().getMainWindow(),
                    "The verification triple cannot start.\n\n" + missing
                    + "\n\nNothing was created and nothing was written.",
                    "Phase scan verification: not started",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        // 2. The single chooser. It picks the PARENT; the three run directories
        //    are created inside it by name, so they cannot be mismatched to
        //    their targets.
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Verification triple: choose an EMPTY parent folder"
                + " (three run folders are created inside it)");
        File defaultRoot = new File(System.getProperty("user.home"), "nmanalyst");
        if (defaultRoot.isDirectory()) {
            chooser.setCurrentDirectory(defaultRoot);
        }
        int answer = chooser.showSaveDialog(WindowManager.getDefault().getMainWindow());
        if (answer != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File parent = chooser.getSelectedFile();

        // 3. Refuse rather than overwrite. A half-overwritten run would have the
        //    right folder names and file counts and the wrong coordinates.
        String refusal = SignScanVerificationBatch.describeDirectoryRefusal(parent);
        if (refusal != null) {
            JOptionPane.showMessageDialog(
                    WindowManager.getDefault().getMainWindow(),
                    refusal + "\n\nNothing was created and nothing was written.",
                    "Phase scan verification: not started",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        SignScanVerificationBatch.submit(parent);

        JOptionPane.showMessageDialog(
                WindowManager.getDefault().getMainWindow(),
                "Started. Three sweeps are running in sequence:\n"
                + "  " + String.join("\n  ", SignScanVerificationBatch.runDirectoryNames())
                + "\n\nWatch the Application Log for WP6VERIFY_RUN_BEGIN and"
                + " WP6VERIFY_RUN_END.\nWP6VERIFY_END is written when all three"
                + " are done, together with\nwp6_manifest.json in the folder you"
                + " chose.",
                "Phase scan verification: running",
                JOptionPane.INFORMATION_MESSAGE);
    }
}
