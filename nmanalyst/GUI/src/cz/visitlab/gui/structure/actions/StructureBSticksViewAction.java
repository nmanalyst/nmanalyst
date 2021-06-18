package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link STRUCTURE_BSTICKS_AO} and {@link STRUCTURE_BSTICKS_PATCH} rendering types.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.visitlab.gui.structure.actions.StructureBSticksViewAction")
@ActionRegistration(displayName = "Balls & Sticks", lazy = false)
@ActionReferences(value = {
    @ActionReference(path = "Menu/Visualization", position = 60),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 60)})
public final class StructureBSticksViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureBSticksViewAction}.
     */
    public StructureBSticksViewAction() {
        super("Balls & Sticks", "Structure Balls & Sticks", "resources/structure_bsticks.png", StructureRenderingType.STRUCTURE_BSTICKS_AO, StructureRenderingType.STRUCTURE_BSTICKS_PATCH);
    }
}
