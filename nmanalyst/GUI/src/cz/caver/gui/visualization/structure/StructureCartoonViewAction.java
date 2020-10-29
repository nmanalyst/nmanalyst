package cz.caver.gui.visualization.structure;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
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

@ActionID(category = "View", id = "cz.caver.gui.visualization.StructureCartoonViewAction")
@ActionRegistration(displayName = "Cartoon", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 80),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 80)
})
public final class StructureCartoonViewAction extends BooleanStateAction implements StructureRenderingListener {

    private RenderManager rm;
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Structure Cartoon");
        setBooleanState(false);
        setEnabled(false);
        rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.addStructureRenderingListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            rm.activateStructureRenderingType(StructureRenderingType.STRUCTURE_CARTOON,true);
        } else {
            rm.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_CARTOON,true);
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public String getName() {
        return "Cartoon";
    }

    @Override
    protected String iconResource() {
        return "resources/structure_ss.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_CARTOON) {
            setBooleanState(true);
        }
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == StructureRenderingType.STRUCTURE_CARTOON) {
            setBooleanState(false);
        }
    }

    @Override
    public void structureRenderingTypesChanged() {
        setBooleanState(false);
    }

    private boolean verifyEnabled() {
        if (!structureController.getActiveStructures().isEmpty()) {
            for (Structure structure : structureController.getActiveStructures()) {
                if (structure.isSecondaryStructureFailed()) {
                    return false;
                }
            }
            return true;
        } else {
            return false;
        }
    }

    @Override
    public void structureRenderingStarted() {
        setEnabled(verifyEnabled());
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
