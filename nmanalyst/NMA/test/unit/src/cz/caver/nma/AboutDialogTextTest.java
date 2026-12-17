package cz.caver.nma;

import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import org.junit.Test;
import org.openide.util.NbBundle;
import static org.junit.Assert.assertTrue;

/**
 * NMAnalyst's own About dialog (cz.caver.gui.utilities.AboutDialog) says what the repository's README says of where
 * NMAnalyst comes from: its jLabel2 text, as the dialog loads it from its bundle, is the README's three sentences, and
 * names neither a university, a cooperation nor the CAVER 3.02 algorithm. The dialog's class is looked up by name, not
 * initialised, so the test needs no window. Lines start with "ABOUTTEXT|".
 */
public class AboutDialogTextTest {

    private static final String README = "NMAnalyst is based on CAVER Analyst. NMAnalyst does not compute tunnels: that"
            + " code was removed for licensing reasons. Tunnels and tunnel trajectories are imported, for example from"
            + " CAVER 3.0 results.";

    @Test
    public void theAboutLabelSaysTheReadmeSentences() throws Exception {
        Class<?> dialog = Class.forName("cz.caver.gui.utilities.AboutDialog", false, getClass().getClassLoader());
        String text = NbBundle.getMessage(dialog, "AboutDialog.jLabel2.text");
        int width = new JLabel(text).getPreferredSize().width;
        System.out.println("ABOUTTEXT|" + text.length() + " characters; the label's preferred width " + width + " px");
        List<String> wrong = new ArrayList<>();
        for (String word : new String[]{"Masaryk", "cooperation", "CAVER 3.02"}) {
            if (text.contains(word)) {
                wrong.add("names " + word);
            }
        }
        if (!README.equals(text)) {
            wrong.add("is not the README's three sentences");
        }
        assertTrue("the About dialog's text: " + wrong, wrong.isEmpty());
    }
}
