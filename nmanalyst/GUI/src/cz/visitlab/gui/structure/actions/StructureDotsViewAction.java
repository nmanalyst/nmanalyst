package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link STRUCTURE_DOTS} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.visitlab.gui.structure.actions.StructureDotsViewAction")
@ActionRegistration(displayName = "Dots", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 20),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 20)
})
public final class StructureDotsViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureDotsViewAction}.
     */
    public StructureDotsViewAction() {
        super("Dots", "Structure Dots", "resources/structure_dots.png", StructureRenderingType.STRUCTURE_DOTS);
    }
}
