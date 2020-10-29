package cz.caver.controller.selection;

import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.gui.dialog.Dialogs;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionCoulombicColoringStrategy;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.OnShowing;

/**
 * Displays warning about coulombic coloring of selections.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = SelectionCoulombicColoringWarningManager.class)
public class SelectionCoulombicColoringWarningManager implements ColorListener {

    /**
     * Warning message.
     */
    private static final String WARNING = "Only charges of selected atoms are considered"
            + " when coloring selection surfaces by electrostatic potential.";
    /**
     * Color controller.
     */
    private SelectionColorController colorController
            = Lookup.getDefault().lookup(SelectionColorController.class);
    /**
     * Whether the warning was already displayed.
     */
    private boolean warned = false;

    public SelectionCoulombicColoringWarningManager() {
        colorController.addColorListener(this);
    }

    @Override
    public void colorableAdded(Colorable colorable) {
        // nothing
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        // nothing
    }

    @Override
    public void activeColorableChanged(Colorable colorable) {
        // nothing
    }

    @Override
    public void coloringChanged(ColoringGlobalType type) {
        if (warned) {
            // warn only once
            return;
        }

        if (type == ColoringGlobalType.SELECTION) {
            GlobalSelection gs = (GlobalSelection) colorController.getActiveColorable();

            if (gs == null) {
                return;
            }
            boolean colored = colorController.getColorProfiles(gs).stream()
                    .filter(cp -> cp.getColoringStrategy() instanceof SelectionCoulombicColoringStrategy)
                    .count() > 0;

            if (colored) {
                // warn
                Dialogs.showWarningDialog(WARNING, "Electrostatic Potential Coloring");
                warned = true;
            }
        }
    }

    @Override
    public void coloringGroupRegistered() {
        // nothing
    }

    @OnShowing
    public static class Registration implements Runnable {

        @Override
        public void run() {
            Lookup.getDefault().lookup(SelectionCoulombicColoringWarningManager.class);
        }

    }

}
