package cz.caver.gui.visualization.structure;

import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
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

@ActionID(category = "View", id = "cz.caver.gui.visualization.StructureVDWViewAction")
@ActionRegistration(displayName = "Van der Waals Radii", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 70),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 70)
})
public final class StructureVDWViewAction extends BooleanStateAction implements StructureRenderingListener {

    private RenderManager rm;

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Structure Van der Waals Radii");
        setBooleanState(false);
        setEnabled(false);
        rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.addStructureRenderingListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            rm.activateStructureRenderingType(StructureRenderingType.STRUCTURE_VDW_AO,true);
            rm.activateStructureRenderingType(StructureRenderingType.STRUCTURE_VDW_PATCH,true);
        } else {
            rm.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_VDW_AO,true);
            rm.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_VDW_PATCH,true);
        }    
    }

    @Override
    public String getName() {
        return "Van der Waals Radii";
    }

    @Override
    protected String iconResource() {
        return "resources/structure_vdw.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_VDW_AO) {
            setBooleanState(true);
        }
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_VDW_AO) {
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
