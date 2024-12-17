package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import cz.caver.nma.NMAController;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingEvent;
import cz.visitlab.renderer.events.IStructureRenderingListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.event.ActionEvent;
import java.util.HashSet;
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

    private HashSet<Structure> getSelectedStructuresFromFirst() {
        if (structureController != null) {
            if (structureController.getActiveStructureCount() == 0) {
                return null;
            }
            return structureController.getActiveStructures();
        } else {
            return Lookup.getDefault().lookup(StructureController.class
            ).getActiveDataItems();
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return;
        }

        // Determine if any of the selected structures have correlation sticks active
        boolean anyActive = selectedStructures.stream()
                .anyMatch(structure -> nmaController.getCorrelationStickBooleanStructMap()
                .getOrDefault(structure, false));

        // New state is the opposite of anyActive
        boolean newState = !anyActive;

        for (Structure structure : selectedStructures) {
            if (nmaController.getCorrMapByStruct(structure) != null) {
                nmaController.setCorrelationStickStateForStructure(structure, newState);
            }
        }

        // Update the button's state
        setBooleanState(newState);

        RenderingRefresher.requestRefresh();
    }

    @Override
    public String getName() {
        return "Correlation Sticks";
    }

    @Override
    protected String iconResource() {
        return "resources/corr_sticks_2.png";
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

    private Boolean verifyEnabled() {
        if (structureController.getActiveStructureCount() >= 1) {

            HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
            if (selectedStructures == null || selectedStructures.isEmpty()) {
                return false;
            }

            boolean anyEnable = selectedStructures.stream()
                    .anyMatch(structure -> nmaController.getIsCorrelationStickEnabledStructMap()
                    .getOrDefault(structure, false));

            return anyEnable;
        } else {
            return false;
        }
    }

    private void updateCorrelationStrategyButtonState() {
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            setBooleanState(false);
            return;
        }

        boolean allActive = selectedStructures.stream()
                .allMatch(structure -> nmaController.getCorrelationStickBooleanStructMap()
                .getOrDefault(structure, false));

        setBooleanState(allActive);

        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureRenderingStarted() {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
        });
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
            updateCorrelationStrategyButtonState();
        });
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
            updateCorrelationStrategyButtonState();
        });
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
            updateCorrelationStrategyButtonState();
        });
    }
}
