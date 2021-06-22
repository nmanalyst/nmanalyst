package cz.visitlab.gui.structure.actions;

import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.molecule.structure.AbstractStructureViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link STRUCTURE_ATRACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.visitlab.gui.structure.actions.StructureATraceViewAction")
@ActionRegistration(displayName = "Alpha Trace", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 40),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 40)
})
public final class StructureATraceViewAction extends AbstractStructureViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureATraceViewAction}.
     */
    public StructureATraceViewAction() {
        super("Alpha Trace", "Structure Alpha Trace", "resources/structure_atrace.png", StructureRenderingType.STRUCTURE_ATRACE);
    }
}
