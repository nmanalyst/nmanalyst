package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;

/**
 * The view action for controlling the {@link STRUCTURE_BINDING_SITE_VOLUME} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "View", id = "cz.visitlab.gui.structure.actions.StructureSitesVolumeViewAction")
//@ActionRegistration(displayName = "Sites Volume", lazy = false)
//@ActionReferences({
//@ActionReference(path = "Menu/Visualization", position = 120),
//@ActionReference(path = "Toolbars/Structure Visualization", position = 120)
//})
public final class StructureSitesVolumeViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureSitesVolumeViewAction}.
     */
    public StructureSitesVolumeViewAction() {
        super("Sites Volume", "Structure Sites Volume", "resources/structure.png", StructureRenderingType.STRUCTURE_BINDING_SITE_VOLUME);
    }
}
