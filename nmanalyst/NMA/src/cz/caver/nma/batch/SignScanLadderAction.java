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
 * Menu entry for {@link SignScanLadderBatch}. Batch tool only.
 *
 * <p>Same shape as {@link SignScanVerificationAction}: preconditions before the
 * chooser, one chooser and nothing else, refuse rather than overwrite. The four
 * targets are fixed for the same reason the triple's three are — they were chosen
 * to fill two specific gaps, so a typed value would be a value that could be typed
 * wrongly, and a ladder at the wrong targets would look identical on disk.</p>
 *
 * <p>Sits at position 920, below the verification triple at 910 and the single
 * phase scan at 900, in the same group behind the same separator.</p>
 *
 * @author pierreb
 */
@ActionID(category = "NMA", id = "cz.caver.nma.batch.SignScanLadderAction")
@ActionRegistration(displayName = "#CTL_SignScanLadderAction", lazy = true)
@ActionReference(path = "Menu/NMA", position = 920)
public final class SignScanLadderAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        String missing = SignScanLadderBatch.preflight();
        if (missing != null) {
            JOptionPane.showMessageDialog(
                    WindowManager.getDefault().getMainWindow(),
                    "The ladder cannot start.\n\n" + missing
                    + "\n\nNothing was created and nothing was written.",
                    "Phase scan ladder: not started",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Ladder: choose an EMPTY parent folder"
                + " (four run folders are created inside it)");
        File defaultRoot = new File(System.getProperty("user.home"), "nmanalyst");
        if (defaultRoot.isDirectory()) {
            chooser.setCurrentDirectory(defaultRoot);
        }
        int answer = chooser.showSaveDialog(WindowManager.getDefault().getMainWindow());
        if (answer != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File parent = chooser.getSelectedFile();

        String refusal = SignScanLadderBatch.describeDirectoryRefusal(parent);
        if (refusal != null) {
            JOptionPane.showMessageDialog(
                    WindowManager.getDefault().getMainWindow(),
                    refusal + "\n\nNothing was created and nothing was written.",
                    "Phase scan ladder: not started",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        SignScanLadderBatch.submit(parent);

        JOptionPane.showMessageDialog(
                WindowManager.getDefault().getMainWindow(),
                "Started. Four sweeps are running in sequence:\n"
                + "  " + String.join("\n  ", SignScanLadderBatch.runDirectoryNames())
                + "\n\nWatch the Application Log for WP7LADDER_RUN_BEGIN and"
                + " WP7LADDER_RUN_END.\nWP7LADDER_END is written when all four are"
                + " done, together with\nwp7_ladder_manifest.json in the folder you"
                + " chose.",
                "Phase scan ladder: running",
                JOptionPane.INFORMATION_MESSAGE);
    }
}
