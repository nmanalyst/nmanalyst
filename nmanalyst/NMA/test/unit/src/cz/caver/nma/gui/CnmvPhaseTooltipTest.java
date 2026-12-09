package cz.caver.nma.gui;

import java.util.ResourceBundle;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The NMA window's CNMV column tooltip says what Compute Trajectories takes without a selected column: the
 * combination's own signs (requestInputs takes the combination's phases), all positive only for a new combination.
 */
public class CnmvPhaseTooltipTest {

    private static final String KEY = "NMATopComponent.cnmvPhaseReadoutLabel.toolTipText";

    @Test
    public void theTooltipNamesTheCombinationsOwnSigns() {
        String tooltip = ResourceBundle.getBundle("cz.caver.nma.gui.Bundle").getString(KEY);
        assertFalse("the tooltip still says Compute Trajectories otherwise takes the usual all-positive combination",
                tooltip.contains("the usual all-positive combination"));
        assertTrue("the tooltip names the combination's own signs, all positive for a new combination",
                tooltip.contains("the combination's own signs (all positive for a new combination)"));
    }

    /** The tooltip's last line: deselecting the column returns to the combination's own signs, not to all-positive. */
    @Test
    public void theLastLineReturnsToTheCombinationsOwnSigns() {
        String tooltip = ResourceBundle.getBundle("cz.caver.nma.gui.Bundle").getString(KEY);
        assertFalse("the last line still says deselecting returns to all-positive",
                tooltip.contains("return to all-positive"));
        assertTrue("the last line says deselecting returns to the combination's own signs",
                tooltip.contains("Deselect the column in the Combined chart to return to the combination's own signs."));
    }
}
