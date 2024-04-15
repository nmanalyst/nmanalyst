package cz.caver.nma.model;

import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 *
 * @author pierreb
 */
public class NMACombination extends DefaultDataItem_OLD implements Iterable<NMACombination>, Comparable<NMACombination> {

    private LinkedHashSet<NMA> nmaSet = new LinkedHashSet<>();
    private List<Float> phases = new ArrayList<>();
    private Color color;
    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    private final TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    private final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private static int idCounter = 0;
    private int internalId;
    private static List<NMACombination> selectedObj = new ArrayList<>();

    public NMACombination(LinkedHashSet<NMA> nmalist, Color color) {
        this.nmaSet = nmalist;
        this.color = color;
        this.internalId = ++idCounter;
    }

    public void addToNmaSet(NMA nmaToAdd){
        nmaSet.add(nmaToAdd);
    }
    
    public LinkedHashSet<NMA> getNmaSet() {
        return nmaSet;
    }

    public void setNmaSet(LinkedHashSet<NMA> nmalist) {
        this.nmaSet = nmalist;
    }

    public int getActiveModeCombinationCount() {
        return nmaSet.size();
    }

    public boolean isActive(NMA mt) {
        return nmaSet.contains(mt);
    }

    public List<Float> getPhases() {
        return phases;
    }

    public void setPhases(List<Float> phases) {
        this.phases = phases;
    }

    public Color getColor() {
        return color;
    }

    public void setColor(Color color) {
        this.color = color;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof NMACombination)) {
            return false;
        }

        NMACombination other = (NMACombination) obj;

        return !(internalId != other.internalId);
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 79 * hash + internalId;
        return hash;
    }

    /**
     * Returns an public ID.
     */
    public int getInternalId() {
        return internalId;
    }

    @Override
    public Iterator<NMACombination> iterator() {
        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public int compareTo(NMACombination o) {
        int result = Integer.compare(internalId, o.internalId);

        return result;
    }

    @Override
    protected void onSelectionChanged() {
        super.onSelectionChanged();
        NMACombination currentNamComb = this;
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                System.out.println((isSelected() ? "selected: " : "deselected: ") + this.toString());
                NMADataset nmaDataset = nmaController.getDataset(NMADataType.COMBINE);
                if (nmaDataset != null) {
                    if (isSelected()) {
                        for (NMACombination nmc : selectedObj) {
                            nmc.setSelected(false, true);
                        }
                        selectedObj.clear();
                        selectedObj.add(currentNamComb);
                        for (NMADataItem d : nmaDataset.getDataItems()) {
                            if (d.getModeCombination() == currentNamComb) {
                                d.setSelected(true, true);
                            } else {
                                d.setSelected(false, true);
                            }
                        }
                        nmaController.setActiveCombinationByStruct(nmaController.getSelectedStructure(), currentNamComb);
                        // stops the animation playback if played?
                        if (structureController.getFirstActiveDataItem().isDynamic()) {
                            DynamicsController.getDefault().stop();
                        }
                        try {
                            nmaController.computeCombineTrajFromChart()
                                    .whenComplete((r, t) -> {
                                        // either fnished or failed, re-enable all GUI components
//                                WindowManager.getDefault().invokeWhenUIReady(() -> nmaController.setActiveChart((GenericProperty) ((NMATopComponent) WindowManager.getDefault()
//                                        .findTopComponent(NMATopComponent.UNIQUE_NAME)).chartComboBoxModel.getSelectedItem()));
                                        WindowManager.getDefault().invokeWhenUIReady(() -> ((NMATopComponent) WindowManager.getDefault()
                                                .findTopComponent(NMATopComponent.UNIQUE_NAME)).setGUIEnabled(true, false, false));
                                    });
                        } catch (Exception ex) {
                            Exceptions.printStackTrace(ex);
                        }
//                int trajectoryMidSnapshotId = nmaController.getCurrentInitialSnapshotId();
//                nmaController.setTrajectoryMidSnapshotId(trajectoryMidSnapshotId);
//                tunnelController.getParams().setEndFrame(structureController.getFirstActiveStructure().getSnapshotCount());
//                structureController.updateStructure(structureController.getFirstActiveStructure());
//                if (nmaController.getActiveTunnel() != null) {
//                    nmaController.recenterTunnelTrajectory(nmaController.getActiveModeTrajectory());
//                }
//                if (nmaController.getDataset(NMADataType.COMBINE) != null) {
//                    nmaController.getDataset(NMADataType.COMBINE).repaintJFreeChart();
//                }
                        // re-enable structure removing
                        StructureTopComponent stc = (StructureTopComponent) WindowManager.getDefault()
                                .findTopComponent(StructureTopComponent.UNIQUE_ID);
                        if (stc != null) {
                            stc.getStructurePanel(structureController.getFirstActiveDataItem()).setCloseEnabled(true);
                        }
                        nmaDataset.fireDatasetItemsSelectionModifiedEvent(nmaDataset.getDataItems());
                    } else {
                        for (NMADataItem d : nmaDataset.getDataItems()) {
                            if (d.getModeCombination() == currentNamComb) {
                                d.setSelected(false, true);
                            }
                        }
                        nmaDataset.fireDatasetItemsSelectionModifiedEvent(nmaDataset.getDataItems());
                        nmaController.setActiveCombinationByStruct(nmaController.getSelectedStructure(), null);
                    }
                }
            }
        });
    }

}
