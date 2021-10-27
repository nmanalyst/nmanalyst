package cz.caver.controller.selection.color;

import com.caversoft.color.ColorController;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.gui.DefaultColoringPanel;
import com.caversoft.structure.StructureElement;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import java.util.Collection;
import org.openide.util.Lookup;

/**
 * Selection coloring panel.
 * 
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SelectionColoringPanel extends DefaultColoringPanel implements
        SelectionActivityListener, SelectionChangeListener, WorkspaceStateListener {

    private SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);

    public SelectionColoringPanel(ColorController controller) {
        super("Selections", controller, 2, ColoringGlobalType.SELECTION);
        init();
    }

    private void init() {
        selectionController.addSelectionActivityListener(this);
        selectionController.addSelectionChangeListener(this);
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        wc.addWorkspaceStateListener(this);
    }

    @Override
    protected String getColorableName() {
        if (selectionController.getActiveSelectionCount() == 1) {
            return selectionController.getFirstActiveSelection().getName();
        }
        return null;
    }

    @Override
    protected void applyCurrentSettingsToAll(boolean activeOnly) {
        if (activeOnly) {
            for (GlobalSelection selection : selectionController.getActiveSelections()) {
                colorController.applyCurrentSettingsToColorable(selection);
            }
        } else {
            for (GlobalSelection selection : selectionController.getSelections()) {
                colorController.applyCurrentSettingsToColorable(selection);
            }
        }
    }
    
    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        // TODO listen to SelectionColorController instead of SelectionController
        if (selectionController.getActiveSelectionCount() == 1) {
            colorablesModel.setSelectedItem(selectionController.getFirstActiveSelection());
        }
//        for (GlobalSelection selection : selections) {
//            activateColorable(selection);
//        }
//
//        // set coresponding coloring settings in color panel if and only if one selection is selected
//        if (selectionController.getActiveSelections().size() == 1) {
//            GlobalSelection selection = selections.iterator().next();
//            // load GUI from first active profile
//            loadGUIFromProfile(colorController.getActiveColorProfiles().get(selection).get(0));
//            // restore rendering strategy or set to all
//            if (colorController.getActiveRenderingStrategies().containsKey(selection) && colorController.getActiveRenderingStrategies().get(selection).size() == 1) {
//                setRenderingStrategyComboBox(colorController.getActiveRenderingStrategies().get(selection).iterator().next());
//            } else {
//                setRenderingStrategyComboBox(ColorController.ALL_COLORING_GROUP_NAME);
//            }
//        }
        // nothing
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
//        for (GlobalSelection selection : selections) {
//            deactivateColorable(selection);
//        }
        // nothing
    }

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        refresh();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        refresh();
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        refresh();
    }
    
     @Override
    public void selectionNameChanged(GlobalSelection selection) {
        // nothing
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        colorablesModel.removeElement(colorable);
        super.colorableRemoved(colorable);
    }

    @Override
    public void colorableAdded(Colorable colorable) {
        colorablesModel.addElement((GlobalSelection) colorable);
        super.colorableAdded(colorable);
    }

    @Override
    public void onWorkspaceLoadFinished() {
        if (colorController.hasActiveColorProfiles()) {
            loadGUIFromProfile(colorController.getActiveColorProfiles().iterator().next());
            colorController.fireColoringChanged();
        }
    }

    @Override
    public void onWorkspaceSaveStarted() {
        // no reaction
    }

    @Override
    public void onWorkspaceSaveFinished() {
        // no reaction
    }

    @Override
    public void onWorkspaceLoadStarted() {
        // no reaction
    }
    
}
