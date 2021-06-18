package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;

/**
 * The view action for controlling the {@link STRUCTURE_BINDING_SITE_SURFACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "View", id = "cz.visitlab.gui.structure.actions.StructureSitesSurfaceViewAction")
//@ActionRegistration(displayName = "Sites Surface", lazy = false)
//@ActionReferences({
//@ActionReference(path = "Menu/Visualization", position = 130),
//@ActionReference(path = "Toolbars/Structure Visualization", position = 130)
//})
public final class StructureSitesSurfaceViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureSitesSurfaceViewAction}.
     */
    public StructureSitesSurfaceViewAction() {
        super("Sites Surface", "Structure Sites Surface", "resources/cavity_surface.png", StructureRenderingType.STRUCTURE_BINDING_SITE_SURFACE);
    }
}
