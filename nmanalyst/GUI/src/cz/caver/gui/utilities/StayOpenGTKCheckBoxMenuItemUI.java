package cz.caver.gui.utilities;

import javax.swing.JComponent;
import javax.swing.MenuSelectionManager;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.synth.SynthCheckBoxMenuItemUI;

/**
 * Ensures, that the popup menu stays opened after clicking on it.
 */
public class StayOpenGTKCheckBoxMenuItemUI extends SynthCheckBoxMenuItemUI {

    @Override
    protected void doClick(MenuSelectionManager msm) {
        menuItem.doClick(0);
    }

    public static ComponentUI createUI(JComponent c) {
        return new StayOpenGTKCheckBoxMenuItemUI();
    }
    
}
