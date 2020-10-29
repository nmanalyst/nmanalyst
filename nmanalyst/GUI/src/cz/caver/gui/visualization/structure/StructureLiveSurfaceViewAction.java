package cz.caver.gui.visualization.structure;

import cz.caver.renderer.RenderManager;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.renderer.StructureRenderingListener;
import cz.caver.renderer.StructureRenderingType;
import java.awt.event.ActionEvent;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.BooleanStateAction;

//@ActionID(category = "Development", id = "cz.caver.gui.visualization.structure.StructureLiveSurfaceViewAction")
//@ActionRegistration(displayName = "#CTL_StructureLiveSurfaceViewAction", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 95),
//    @ActionReference(path = "Toolbars/Structure Visualization", position = 190)
//})
//@Messages("CTL_StructureLiveSurfaceViewAction=Live Surface")
public final class StructureLiveSurfaceViewAction extends BooleanStateAction implements StructureRenderingListener {

    private RenderManager rm;

    @Override
    protected void initialize() {
        super.initialize();
        setBooleanState(false);
        setEnabled(false);
        rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.addStructureRenderingListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            rm.activateStructureRenderingType(StructureRenderingType.STRUCTURE_LIVE_SURFACE,true);
        } else {
            rm.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_LIVE_SURFACE,true);
        }
    }

    @Override
    public String getName() {
        return "Live Surface";
    }

    @Override
    protected String iconResource() {
        return "resources/empty.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_LIVE_SURFACE) {
            setBooleanState(true);
        }
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_LIVE_SURFACE) {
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