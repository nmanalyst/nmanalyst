package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import cz.caver.nma.NMAController;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.nma.renderer.NMARenderingType;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingEvent;
import cz.visitlab.renderer.events.IStructureRenderingListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.event.ActionEvent;
import java.util.List;
import javax.swing.Action;
import javax.swing.SwingUtilities;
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
public final class StructureCorrelationSticksViewAction extends BooleanStateAction implements IStructureRenderingListener, NMACorrelationListener, IStructureActivityListener {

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
        structureController.addStructureActivityListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        Structure selectedStructure = nmaController.getSelectedStructure();
        Boolean currentState = nmaController.getCorrelationStickBooleanStructMap().getOrDefault(selectedStructure, false);

        if (!currentState) {
            nmaController.activateCorrelationStrategy(rm)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        //WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                    });
        } else {
            rm.deactivateStructureRenderingType(NMARenderingType.NMA_CORRELATION);
        }

        nmaController.setCorrelationStickBooleanStructMap(selectedStructure, !currentState);
        setBooleanState(!currentState);

        RenderingRefresher.requestRefresh();
    }

    @Override
    public String getName() {
        return "Correlation Sticks";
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

    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {

    }

    /*@Override
    public void structureRenderingTypesChanged() {
        setBooleanState(false);
    }*/
    private Boolean verifyEnabled() {
        if (structureController.getActiveStructureCount() >= 1 && nmaController.getSelectedStructure() != null) {
            return nmaController.getIsCorrelationStickEnabledStructMap().get(nmaController.getSelectedStructure());
        } else {
            return false;
        }
    }

    private void updateButtonState() {
        Structure selectedStructure = nmaController.getSelectedStructure();
        Boolean currentState = nmaController.getCorrelationStickBooleanStructMap().getOrDefault(selectedStructure, false);
        setBooleanState(currentState);
    }

    /*private void toggleBooleanStateAndRendering(List<Structure> structures) {
    if (verifyEnabled() != null && verifyEnabled() && structures.size() == 1) {
    Boolean currentState = nmaController.getCorrelationStickBooleanStructMap().get(structures.get(0));
    setBooleanState(currentState);
    if (currentState) {
    rm.activateStructureRenderingType(NMARenderingType.NMA_CORRELATION, true);
    } else {
    rm.deactivateStructureRenderingType(NMARenderingType.NMA_CORRELATION, true);
    }
    }
    }*/
    @Override
    public void structureRenderingStarted() {
        setEnabled(false);
    }

    @Override
    public void structureRenderingFinished() {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
        });
    }

    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
        // no reaction
    }

    @Override
    public void onCorrelationThresholdChanged() {

    }

    @Override
    public void onCorrelationsComputed(Structure structure) {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
        });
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
    public void onCorrelationSticksChanged(Structure structure) {
        SwingUtilities.invokeLater(() -> {
            updateButtonState();
        });
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        if (structures.size() == 1) {
            nmaController.getCorrelationStickBooleanStructMap().putIfAbsent(structures.get(0), false);
        }
        SwingUtilities.invokeLater(() -> {
            verifyEnabled();
            updateButtonState();
        });
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        SwingUtilities.invokeLater(() -> {
            verifyEnabled();
            updateButtonState();
        });
    }
}
