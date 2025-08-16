package cz.caver.controller.selection;

import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.gui.PartialChargeColoringWarningManager;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionPartialChargeColoringStrategy;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.OnShowing;

/**
 * Displays warnings about partial charge coloring of atoms when hydrogens are
 * not present in the colored selection.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = SelectionPartialChargeColoringWarningManager.class)
public class SelectionPartialChargeColoringWarningManager implements ColorListener, SelectionChangeListener {

    /**
     * Color controller.
     */
    private SelectionColorController colorController
            = Lookup.getDefault().lookup(SelectionColorController.class);
    /**
     * Structure warning manager (delegate).
     */
    private PartialChargeColoringWarningManager structureWarningManager
            = Lookup.getDefault().lookup(PartialChargeColoringWarningManager.class);

    public SelectionPartialChargeColoringWarningManager() {
        colorController.addColorListener(this);

        SelectionController sc = Lookup.getDefault().lookup(SelectionController.class);
        sc.addSelectionChangeListener(this);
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
        if (type == ColoringGlobalType.SELECTION) {
            GlobalSelection gs = (GlobalSelection) colorController.getActiveColorable();

            if (gs == null) {
                return;
            }

            if (coloredByPartialCharge(gs)) {
                structureWarningManager.warnIfHydrogensMissing(getStructures(gs));
            }
        }
    }

    @Override
    public void coloringGroupRegistered() {
        // nothing
    }

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        // TODO
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        // nothing
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        if (coloredByPartialCharge(selection)) {
            structureWarningManager.warnIfHydrogensMissing(getStructures(selection));
        }
    }

    @Override
    public void selectionNameChanged(GlobalSelection selection) {
        // nothing
    }

    private Set<Structure> getStructures(GlobalSelection gs) {
        return gs.getStructureSelections().values().stream()
                .filter(ss -> !ss.isEmpty())
                .map(ss -> ss.getStructure())
                .collect(Collectors.toSet());
    }

    private boolean coloredByPartialCharge(GlobalSelection selection) {
        if (colorController.getColorProfiles(selection) == null) {
            return false;
        }

        return colorController.getColorProfiles(selection).stream()
                .filter(cp -> cp.getColoringStrategy() instanceof SelectionPartialChargeColoringStrategy)
                .count() > 0;
    }

    @OnShowing
    public static class Registration implements Runnable {

        @Override
        public void run() {
            Lookup.getDefault().lookup(SelectionPartialChargeColoringWarningManager.class);
        }

    }

}
