package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link STRUCTURE_STICKS_AO} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.caver.gui.visualization.StructureSticksViewAction")
@ActionRegistration(displayName = "Sticks", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 50),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 50)
})
public final class StructureSticksViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureSticksViewAction}.
     */
    public StructureSticksViewAction() {
        super("Sticks", "Structure Sticks", "resources/structure_sticks.png", StructureRenderingType.STRUCTURE_STICKS_AO);
    }

}
