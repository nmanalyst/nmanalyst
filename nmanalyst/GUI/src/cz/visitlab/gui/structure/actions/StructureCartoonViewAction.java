package cz.visitlab.gui.structure.actions;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link STRUCTURE_CARTOON} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.visitlab.gui.structure.actions.StructureCartoonViewAction")
@ActionRegistration(displayName = "Cartoon", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 80),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 80)
})
public final class StructureCartoonViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureCartoonViewAction}.
     */
    public StructureCartoonViewAction() {
        super("Cartoon", "Structure Cartoon", "resources/structure_ss.png", StructureRenderingType.STRUCTURE_CARTOON);
    }

//==============================================================================
// AbstractStructureViewAction
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    protected boolean verifyEnabled() {
        StructureController structureController = StructureController.getDefault();
        if (!structureController.getActiveDataItems().isEmpty()) {
            for (Structure structure : structureController.getActiveDataItems()) {
                if (structure.isSecondaryStructureFailed()) {
                    return false;
                }
            }
            return true;
        } else {
            return false;
        }
    }
}
