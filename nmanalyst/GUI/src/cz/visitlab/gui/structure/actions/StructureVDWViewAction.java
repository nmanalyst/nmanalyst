package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link STRUCTURE_ATRACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.caver.gui.visualization.StructureVDWViewAction")
@ActionRegistration(displayName = "Van der Waals Radii", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 70),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 70)
})
public final class StructureVDWViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureVDWViewAction}.
     */
    public StructureVDWViewAction() {
        super("Van der Waals Radii", "Structure Van der Waals Radii", "resources/structure_vdw.png", StructureRenderingType.STRUCTURE_VDW_AO, StructureRenderingType.STRUCTURE_VDW_PATCH);
    }
}
