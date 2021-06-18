package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link STRUCTURE_LINES} and {@link STRUCTURE_POINTS_NOBONDS} rendering types.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.visitlab.gui.structure.actions.StructureLinesViewAction")
@ActionRegistration(displayName = "Wireframe", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 30),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 30)
})
public final class StructureLinesViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureLinesViewAction}.
     */
    public StructureLinesViewAction() {
        super("Wireframe", "Structure Wireframe", "resources/structure_lines.png", StructureRenderingType.STRUCTURE_LINES, StructureRenderingType.STRUCTURE_POINTS_NOBONDS);
    }
}
