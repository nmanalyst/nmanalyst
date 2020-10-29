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

@ActionID(category = "View", id = "cz.caver.gui.visualization.StructureBSticksViewAction")
@ActionRegistration(displayName = "Balls & Sticks", lazy = false)
@ActionReferences(value = {
    @ActionReference(path = "Menu/Visualization", position = 60),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 60)})
public final class StructureBSticksViewAction extends BooleanStateAction implements StructureRenderingListener {

    private RenderManager rm;

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Structure Balls & Sticks");
        setBooleanState(false);
        setEnabled(false);
        rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.addStructureRenderingListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            rm.activateStructureRenderingType(StructureRenderingType.STRUCTURE_BSTICKS_AO,true);
            rm.activateStructureRenderingType(StructureRenderingType.STRUCTURE_BSTICKS_PATCH,true);
        } else {
            rm.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_BSTICKS_AO,true);
            rm.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_BSTICKS_PATCH,true);
        }
    }

    @Override
    public String getName() {
        return "Balls & Sticks";
    }

    @Override
    protected String iconResource() {
        return "resources/structure_bsticks.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_BSTICKS_AO) {
            setBooleanState(true);
        }
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_BSTICKS_AO) {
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
