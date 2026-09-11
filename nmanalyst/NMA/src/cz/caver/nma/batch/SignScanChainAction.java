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
 * Menu entry for {@link SignScanChainBatch}: the C4 iterated-path probe. One folder
 * chooser, nothing else typed. Same discipline as the other three batch actions —
 * preconditions before the chooser, refuse rather than overwrite.
 *
 * <p>Sits at position 930, below the ladder (920), the verification triple (910) and
 * the single phase scan (900), in the same group behind the same separator.</p>
 *
 * @author pierreb
 */
@ActionID(category = "NMA", id = "cz.caver.nma.batch.SignScanChainAction")
@ActionRegistration(displayName = "#CTL_SignScanChainAction", lazy = true)
@ActionReference(path = "Menu/NMA", position = 930)
public final class SignScanChainAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        String missing = SignScanChainBatch.preflight();
        if (missing != null) {
            JOptionPane.showMessageDialog(
                    WindowManager.getDefault().getMainWindow(),
                    "The iterated-path probe cannot start.\n\n" + missing
                    + "\n\nNothing was created and nothing was written.",
                    "C4 chain probe: not started",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("C4 chain probe: choose an EMPTY parent folder"
                + " (five chain folders are created inside it)");
        File defaultRoot = new File(System.getProperty("user.home"), "nmanalyst");
        if (defaultRoot.isDirectory()) {
            chooser.setCurrentDirectory(defaultRoot);
        }
        if (chooser.showSaveDialog(WindowManager.getDefault().getMainWindow())
                != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File parent = chooser.getSelectedFile();

        String refusal = SignScanChainBatch.describeDirectoryRefusal(parent);
        if (refusal != null) {
            JOptionPane.showMessageDialog(
                    WindowManager.getDefault().getMainWindow(),
                    refusal + "\n\nNothing was created and nothing was written.",
                    "C4 chain probe: not started",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        SignScanChainBatch.submit(parent);

        JOptionPane.showMessageDialog(
                WindowManager.getDefault().getMainWindow(),
                "Started. Five chains run in sequence, the null control FIRST:\n"
                + "  " + String.join("\n  ", SignScanChainBatch.chainNames())
                + "\n\nWatch the Application Log for WP_C4CHAIN_RUN_BEGIN/END.\n"
                + "If the null control does not reproduce the known one-step frame,\n"
                + "the sequence halts and the rest are not run.\n"
                + "wp_c4chain_manifest.json is written in the folder you chose.\n\n"
                + "Do NOT load, select, or close structures while it runs.",
                "C4 chain probe: running",
                JOptionPane.INFORMATION_MESSAGE);
    }
}
