package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;

/**
 * The view action for controlling the {@link STRUCTURE_LIVE_SURFACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "Development", id = "cz.visitlab.gui.structure.actions.StructureLiveSurfaceViewAction")
//@ActionRegistration(displayName = "Live Surface", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 95),
//    @ActionReference(path = "Toolbars/Structure Visualization", position = 190)
//})
public final class StructureLiveSurfaceViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureLiveSurfaceViewAction}.
     */
    public StructureLiveSurfaceViewAction() {
        super("Live Surface", "Live Surface", "resources/empty.png", StructureRenderingType.STRUCTURE_LIVE_SURFACE);
    }
}
