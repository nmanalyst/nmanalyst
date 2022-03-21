package cz.caver.nma.gui;

import com.caversoft.structure.controller.StructureController;
import cz.caver.nma.NMAController;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.nma.renderer.NMARenderingType;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingEvent;
import cz.visitlab.renderer.events.IStructureRenderingListener;
import java.awt.event.ActionEvent;
import javax.swing.Action;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

@ActionID(category = "View", id = "cz.caver.nma.gui.StructureCorrelationSticksViewAction")
@ActionRegistration(displayName = "Correlation Sticks", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 80),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 80)
})
public final class StructureCorrelationSticksViewAction extends BooleanStateAction implements IStructureRenderingListener, NMACorrelationListener {

    private RenderManager rm;
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Correlation Sticks");
        setBooleanState(false);
        setEnabled(false);
        rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.registerListener(this);
        NMAController.getDefault().registerListener(this);

        init();
    }

    private void init() {
        nmaController.registerListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            rm.activateStructureRenderingType(NMARenderingType.NMA_CORRELATION, true);
            nmaController.setIsCorrelationStickGoodStructMap(nmaController.getSelectedStructure(), true);
            
        } else {
            rm.deactivateStructureRenderingType(NMARenderingType.NMA_CORRELATION, true);
            nmaController.setIsCorrelationStickGoodStructMap(nmaController.getSelectedStructure(), false);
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
        if (e.getRenderingType() == NMARenderingType.NMA_CORRELATION) {
            setBooleanState(true);
        }
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == NMARenderingType.NMA_CORRELATION) {
            setBooleanState(false);
        }
    }

    /*@Override
    public void structureRenderingTypesChanged() {
        setBooleanState(false);
    }*/
    private Boolean verifyEnabled() {
        if (!structureController.getActiveStructures().isEmpty() && nmaController.getSelectedStructure() != null) {
            return nmaController.getIsCorrelationStickGoodStructMap().get(nmaController.getSelectedStructure());
        } else {
            return false;
        }
    }

    @Override
    public void structureRenderingStarted() {
        if (verifyEnabled() != null) {
            setEnabled(verifyEnabled());
        }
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
    public void onCorrelationThresholdChanged() {

    }

    @Override
    public void onCorrelationsComputed() {
        if (verifyEnabled() != null) {
            setEnabled(verifyEnabled());
        }
    }

    @Override
    public void activeStructuresRemoved() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureLockStateChanged(StructureRenderingEvent event) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onCorrelationSticksChanged() {
    }
}
