package com.caversoft.structure.gui;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.gui.DefaultColoringPanel;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureModificationListener;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import java.util.List;
import org.openide.util.Lookup;
import cz.visitlab.structure.controller.IStructureActivityListener;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public final class StructureColoringPanel extends DefaultColoringPanel implements
        IStructureActivityListener, StructureModificationListener, WorkspaceStateListener {

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);

    public StructureColoringPanel(ColorController controller) {
        super("Structures", controller, 1, ColoringGlobalType.STRUCTURE);
        init();
    }

    private void init() {
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        wc.addWorkspaceStateListener(this);
    }
    
    @Override
    public String getColorableName() {
        // AJ: colorable selection is based primarily on combo box, not active structure
        Structure s = (Structure) colorablesModel.getSelectedItem();
        if (s != null) {
            return s.getName();
        }
        return null;
    }

    @Override
    protected void resetColoring() {
        for (ColorProfile colorProfile : colorController.getActiveColorProfiles()) {
            ((StructureColorProfile) colorProfile).resetCustomColoring();
        }
        super.resetColoring();
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        if (structureController.getActiveDataItemsCount() == 1) {
            colorablesModel.setSelectedItem(structureController.getFirstActiveDataItem());
        }
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        // nothing
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        refresh();
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        refresh();
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        colorablesModel.removeElement((Structure) colorable);
        super.colorableRemoved(colorable);
    }

    @Override
    public void colorableAdded(Colorable colorable) {
        colorablesModel.addElement((Structure) colorable);
        super.colorableAdded(colorable);
    }

    @Override
    protected void applyCurrentSettingsToAll(boolean activeOnly) {
        if (activeOnly) {
            for (Structure structure : structureController.getActiveDataItems()) {
                colorController.applyCurrentSettingsToColorable(structure);
            }
        } else {
            for (Structure structure : structureController.getStructures()) {
                colorController.applyCurrentSettingsToColorable(structure);
            }
        }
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
