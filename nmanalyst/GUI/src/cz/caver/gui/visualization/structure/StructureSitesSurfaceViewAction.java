package cz.caver.gui.visualization.structure;

import cz.caver.renderer.RenderManager;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.renderer.StructureRenderingListener;
import cz.caver.renderer.StructureRenderingType;
import java.awt.event.ActionEvent;
import javax.swing.Action;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

//@ActionID(category = "View", id = "cz.caver.gui.visualization.structure.StructureSitesSurfaceViewAction")
//@ActionRegistration(displayName = "Sites Surface", lazy = false)
//@ActionReferences({
    //@ActionReference(path = "Menu/Visualization", position = 130),
    //@ActionReference(path = "Toolbars/Structure Visualization", position = 130)
//})
public final class StructureSitesSurfaceViewAction extends BooleanStateAction implements StructureRenderingListener {

    private RenderManager rm;

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Structure Sites Surface");
        setBooleanState(false);
        setEnabled(false);
        rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.addStructureRenderingListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            rm.activateStructureRenderingType(StructureRenderingType.STRUCTURE_BINDING_SITE_SURFACE,true);
        } else {
            rm.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_BINDING_SITE_SURFACE,true);
        }
    }

    @Override
    public String getName() {
        return "Sites Surface";
    }

    @Override
    protected String iconResource() {
        return "resources/cavity_surface.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_BINDING_SITE_SURFACE) {
            setBooleanState(true);
        }
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_BINDING_SITE_SURFACE) {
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
