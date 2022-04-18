package cz.caver.nma.gui.correlation;

import com.caversoft.color.Color;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import cz.caver.visualization.shapes.selection.RectangularSelectionShape;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.Plot;
import org.jfree.ui.RectangleEdge;

public class CorrelationPanel extends MatrixPanel<CorrelationDataset, NMAController> implements SelectionListener,
        SelectionActivityListener, SelectionChangeListener, IStructureActivityListener {

    SelectionController selectionController = SelectionController.getDefault();
    StructureController structureController = StructureController.getDefault();
    NMAController nmaController = NMAController.getDefault();
    GlobalSelection globalSelection;
    private static final Log log = new Log(Functions.class);

    public CorrelationPanel() {
        super(NMADataType.CORRELATION, NMAController.class);

        if (selectionController != null) {
            selectionController.addSelectionListener(this);
            selectionController.addSelectionActivityListener(this);
            selectionController.addSelectionChangeListener(this);
        }
        if (structureController != null) {
            structureController.addStructureActivityListener(this);
        }
    }

    public void createSelection() {
        if (globalSelection == null) {
            Structure structure = nmaController.getSelectedStructure();
            globalSelection = new GlobalSelection(selectionController.generateSelectionId(), "Correlations#" + selectionController.generateSelectionId());
            StructureSelection selection = new StructureSelection(structure, globalSelection);
            globalSelection.addStructureSelection(structure, selection);
            selectionController.addSelection(globalSelection.getName(), globalSelection);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected PropertyFilterPanel generateFilterPanel() {
        Structure structrure = nmaController.getSelectedStructure();
        CorrelationDataset corrDataset = nmaController.getPrecomputedCorrelationDatasetByStruct(nmaController.getLatestActiveNMAResultByStruct(structrure).getNMAs(), structrure);
        if (corrDataset != null) {
            return new PropertyFilterPanel(corrDataset);
        }
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Plot generatePlot(CorrelationDataset dataset) {
        return new CorrelationPlot(dataset);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mousePressed(MouseEvent event) {
        if ((event.getModifiers() & this.selectionMask) == this.selectionMask) {
            setZoomFillPaint(new Color(0, 255, 0, 63).toColor());
            if (selectionController.getActiveSelectionCount() != 1 && globalSelection == null) {
                createSelection();
            } else if (globalSelection == null) {
                globalSelection = selectionController.getActiveSelections().get(0);
            }

        } else {
            setZoomFillPaint(new Color(0, 0, 255, 63).toColor());
        }

        super.mousePressed(event);
    }

    @Override
    public void mouseClicked(MouseEvent event) {
        repaint();
    }

    @Override
    public void mouseDragged(MouseEvent event) {
        super.mouseDragged(event);

        if (selectionStartPoint != null && selectionEndPoint != null) {
            CorrelationPlot plot = (CorrelationPlot) getChart().getPlot();
            NumberAxis axis = plot.getAxis();
            int sX = (int) Math.round(axis.java2DToValue(selectionStartPoint.getX(), plot.getDataArea(), RectangleEdge.TOP));
            int sY = (int) Math.round(axis.java2DToValue(selectionStartPoint.getY(), plot.getDataArea(), RectangleEdge.LEFT));
            int eX = (int) Math.round(axis.java2DToValue(selectionEndPoint.getX(), plot.getDataArea(), RectangleEdge.TOP));
            int eY = (int) Math.round(axis.java2DToValue(selectionEndPoint.getY(), plot.getDataArea(), RectangleEdge.LEFT));

            HashSet<Residue> residues = new HashSet<>();
            Structure structure = controller.getSelectedStructure();
            List<Chain> compForChainList = new ArrayList<>();
            for (String chainLetter : nmaController.getTempComputedForChainList()) {
                compForChainList.add(structure.getChain(chainLetter));
            }
            //int idefInt = (int) compForChainList.get(0).getResidues().stream().filter(r
            //        -> r.isAminoAcid() && !r.isSolvent()).count();

            for (int i = Math.min(sX, eX); i < Math.max(sX, eX); i++) {
                //Residue r = structure.findResidueUniqueChain(String.valueOf(i));

                // TODO find holes in the strucure sequence!?
                // all residue
                Residue r = resolveResidue(compForChainList, i);
                if (r != null) {
                    residues.add(r);
                }
            }
            for (int i = Math.min(sY, eY); i < Math.max(sY, eY); i++) {
                Residue r = resolveResidue(compForChainList, i);
                if (r != null) {
                    residues.add(r);
                }
            }

            if (selectionController.getSelection(globalSelection.getName()) == null) {
                selectionController.addSelection(globalSelection.getName(), globalSelection);
            }
            globalSelection.clear();
            globalSelection.select(residues);
            selectionController.fireSelectionChanged(globalSelection);
            if (residues.isEmpty()) {
                selectionController.removeSelection(globalSelection);
            }
        }
    }

    private Residue resolveResidue(List<Chain> compForChainList, int i) {
        Map<String, List<Integer>> sequenceChainMap = new HashMap<>();
        String chIndex = null;
        Residue r = null;
        // find chain identifier from i value
        for (Chain ch : compForChainList) {
            List<Residue> resList = ch.getResidues().stream().filter(res -> res.isAminoAcid() && !res.isSolvent()).collect(Collectors.toList());
            sequenceChainMap.put(ch.getIdentifier(), Arrays.asList(resList.get(0).getId() + 1, resList.get(resList.size() - 1).getId() + 1));
        }
        for (Map.Entry ent : sequenceChainMap.entrySet()) {
            List<Integer> listInt = (List<Integer>) ent.getValue();
            if ((listInt.get(0) <= i) && (i <= listInt.get(1))) {
                chIndex = (String) ent.getKey();
            }
        }
        final AtomicInteger atomici = new AtomicInteger(i);
        boolean chainType = compForChainList.stream().allMatch(c -> {
            List<Residue> resList = c.getResidues().stream().filter(res -> res.isAminoAcid() && !res.isSolvent()).collect(Collectors.toList());
            if ((resList.get(0).getId() <= atomici.get()) && (atomici.get() <= resList.get(resList.size() - 1).getId())) {
                return true;
            } else {
                return false;
            }
        });
        if (chIndex != null && chainType) {
            try {
                r = nmaController.getSelectedStructure().findResidue(chIndex + ":" + String.valueOf(i));
            } catch (java.lang.NumberFormatException e) {
                log.error("Finding unique Residue from Correlation chart failed", e);
                return null;
            }
        } else if (chIndex != null) {
            try {
                r = controller.getSelectedStructure().findResidueUniqueChain(String.valueOf(i));
            } catch (java.lang.NumberFormatException e) {
                log.error("Finding unique Residue from Correlation chart failed", e);
                return null;
            }
        } else {
            Set<Residue> resis = null;
            try {
                resis = nmaController.getSelectedStructure().findResidues(String.valueOf(i));
            } catch (java.lang.NumberFormatException e) {
                log.error("Finding unique Residue from Correlation chart failed", e);
                return null;
            }
            if (resis.size() >= 1) {
                Optional<Residue> rOpt = resis.stream().filter(res -> res.getChain().getIdentifier().equals(compForChainList.get(0).getIdentifier())).findFirst();
                if (rOpt.isPresent()) {
                    r = rOpt.get();
                }
            }
        }
        return r;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseReleased(MouseEvent event) {
        super.mouseReleased(event);
        globalSelection = null;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Returns the line if the selection started in tunnel profile area
     * rectangle otherwise.
     */
    @Override
    public AbstractSelectionShape generateSelectionShape(Point2D selectionStartPoint, Point2D selectionEndPoint) {
        return new RectangularSelectionShape(selectionStartPoint, selectionEndPoint);
    }

//==============================================================================
// SelectionListener
//==============================================================================
    @Override
    public void selectionAdded(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }
//==============================================================================
// SelectionActivityListener
//==============================================================================

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        this.fireChartChangeEvent();
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        this.fireChartChangeEvent();
    }

//==============================================================================
// SelectionChangeListener
//==============================================================================
    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionNameChanged(GlobalSelection selection) {
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        Structure structure = nmaController.getSelectedStructure();
        if (structure != null && nmaController.getLatestActiveNMAResultByStruct(structure) != null) {
            CorrelationDataset dataset = nmaController.getPrecomputedCorrelationDatasetByStruct(nmaController.getLatestActiveNMAResultByStruct(structure).getNMAs(), structure);

            if (dataset != null) {
                nmaController.setDataset(NMADataType.CORRELATION, dataset);
            }
        }
        this.fireChartChangeEvent();
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        if (structureController.getActiveStructureCount() == 0) {
            nmaController.setDataset(NMADataType.CORRELATION, null);
        }
    }

    public CorrelationPlot getPlotFromPanel() {
        return (CorrelationPlot) getChart().getPlot();
    }
}
