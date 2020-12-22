package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link STRUCTURE_SURFACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.caver.gui.visualization.StructureSurfaceViewAction")
@ActionRegistration(displayName = "Surface", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 90, separatorAfter = 100),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 90)
})
public final class StructureSurfaceViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureSurfaceViewAction}.
     */
    public StructureSurfaceViewAction() {
        super("Surface", "Structure Surface", "resources/structure_surface.png", StructureRenderingType.STRUCTURE_SURFACE);
    }
}
