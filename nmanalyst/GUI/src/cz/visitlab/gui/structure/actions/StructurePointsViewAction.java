package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link STRUCTURE_POINTS} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.visitlab.gui.structure.actions.StructurePointsViewAction")
@ActionRegistration(displayName = "Points", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 10),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 10)
})
public final class StructurePointsViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructurePointsViewAction}.
     */
    public StructurePointsViewAction() {
        super("Points", "Structure Points", "resources/structure_points.png", StructureRenderingType.STRUCTURE_POINTS);
    }

}
