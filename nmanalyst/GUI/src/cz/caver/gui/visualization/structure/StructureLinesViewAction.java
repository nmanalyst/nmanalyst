package cz.caver.gui.visualization.structure;

import cz.caver.renderer.RenderManager;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.renderer.StructureRenderingListener;
import cz.caver.renderer.StructureRenderingType;
import java.awt.event.ActionEvent;
import javax.swing.Action;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

@ActionID(category = "View", id = "cz.caver.gui.visualization.StructureLinesViewAction")
@ActionRegistration(displayName = "Wireframe", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 30),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 30)
})
public final class StructureLinesViewAction extends BooleanStateAction implements StructureRenderingListener {

    private RenderManager rm;

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Structure Wireframe");
        setBooleanState(false);
        setEnabled(false);
        rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.addStructureRenderingListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            rm.activateStructureRenderingType(StructureRenderingType.STRUCTURE_LINES,true);
            rm.activateStructureRenderingType(StructureRenderingType.STRUCTURE_POINTS_NOBONDS,true);
        } else {
            rm.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_LINES,true);
            rm.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_POINTS_NOBONDS,true);
        }
    }

    @Override
    public String getName() {
        return "Wireframe";
    }

    @Override
    protected String iconResource() {
        return "resources/structure_lines.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_LINES) {
            setBooleanState(true);
        }
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_LINES) {
            setBooleanState(false);
        }
    }

    @Override
    public void structureRenderingTypesChanged() {
        setBooleanState(false);
    }

    @Override
    public void structureRenderingStarted() {
        setEnabled(true);
    }

    @Override
    public void structureRenderingFinished() {
        setEnabled(false);
    }

    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
        // no reaction
    }

    @Override
    public void structureStateChanged(StructureRenderingEvent e) {
        // no reaction
    }
}
