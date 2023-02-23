package cz.caver.nma.gui.fluctuation;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import cz.caver.nma.model.NMA;
import cz.caver.nma.renderer.NMAActiveChainListener;
import cz.caver.nma.renderer.NMAFluctuationListener;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.gui.AbstractVisPanel;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.BasicStroke;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.Plot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import org.jfree.util.ShapeUtilities;
import org.openide.util.Lookup;

/**
 * The visualization fluctuation per residue.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class FluctuationPanel extends AbstractVisPanel<DefaultDataset<DefaultDataItem_OLD>, NMAController> implements SelectionListener,
        SelectionActivityListener, SelectionChangeListener, NMAListener, NMACombinationListener, NMAFluctuationListener, IStructureActivityListener, StructureListener,
        NMAActiveChainListener {

    private static final Log log = new Log(Functions.class);

//==============================================================================
// Variables
//==============================================================================
    GlobalSelection globalSelection;
    SelectionController selectionController = SelectionController.getDefault();
    StructureController structureController;

    XYSeriesCollection mainCollection;
    XYSeriesCollection selectedCollection;

    // Collections by active structures
    //HashMap<Structure,XYSeriesCollection> mainCollectionByStruct = new HashMap<>();
    //HashMap<Structure, XYSeriesCollection> selectedCollectionByStruct;
    HashMap<Structure, ArrayList<Map.Entry<Long, XYSeries>>> seriesByStruct = new HashMap<>();

    SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Creates a new visualization of the fluctuation.
     */
    public FluctuationPanel() {
        super(NMADataType.FLUCTUATION, NMAController.class);
        initComponents();

        structureController = Lookup.getDefault().lookup(StructureController.class);

        initSelectedCollection();

        if (selectionController != null) {
            selectionController.addSelectionListener(this);
            selectionController.addSelectionActivityListener(this);
            selectionController.addSelectionChangeListener(this);
            structureController.addStructureActivityListener(this);
        }
    }

    private void initSelectedCollection() {
        /*if (selectedCollectionByStruct == null) {
            selectedCollectionByStruct = new HashMap<>();
            if (structureController != null && structureController.getStructures() != null) {
                for (Structure struct : structureController.getStructures()) {
                    selectedCollectionByStruct.put(struct, new XYSeriesCollection());
                }
            }
        }*/

        structureController.addStructureListener(this);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">                          
    private void initComponents() {

        setBackground(new java.awt.Color(102, 0, 255));
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.LINE_AXIS));
    }// </editor-fold>                        

    // Variables declaration - do not modify                     
    // End of variables declaration     
//==============================================================================
// Methods
//==============================================================================
    public void createSelection() {
        if (globalSelection == null) {
            Structure structure = NMAController.getDefault().getSelectedStructure();
            globalSelection = new GlobalSelection(selectionController.generateSelectionId(), "NMA Global Selection #" + selectionController.generateSelectionId());
            if (globalSelection != null) {
                StructureSelection selection = new StructureSelection(structure, globalSelection);
                globalSelection.addStructureSelection(structure, selection);
                selectionController.addSelection(globalSelection.getName(), globalSelection);
            }
        }
    }

    private StringBuilder getActiveModeStringBuider(Structure structure, StringBuilder sb) {
        TreeSet<NMA> activeModeSet = controller.getActiveModes(structure);
        if (!activeModeSet.isEmpty() && activeModeSet.size() > 5) {
            sb.append(activeModeSet.first().getNumber() + 1).append(" to ");
            sb.append(activeModeSet.last().getNumber() + 1);
        } else {
            for (NMA nma : controller.getActiveModes(structure)) {
                sb.append(nma.getNumber() + 1).append(", ");
            }
            sb.setLength(sb.length() - 2);
        }
        return sb;
    }

    public void recomputeDataset(Boolean isActiveModeChanged) {
        Structure structure = controller.getSelectedStructure();

        // Removes the old data.
        if (mainCollection.getSeriesCount() > 0) {
            mainCollection.removeAllSeries();
        }
        if (controller.isComparativeModeFlucts) {
            StringBuilder sb = new StringBuilder("Comparative:");

            for (Structure struct : structureController.getStructures()) {
                sb.append(" ").append(struct.getName());
                sb.append(" Mode(s): ");
                sb = getActiveModeStringBuider(struct, sb);
            }
            sb.trimToSize();
            // set the chart title
            if (getChart() != null) {
                getChart().setTitle(sb.toString());
            }
            // create the data for comparative mode
            for (Structure struct : structureController.getStructures()) {
                createData(struct, isActiveModeChanged);
            }

            // customize line thickness based on controller.isComparativeModeFlucts
            XYPlot plot = (XYPlot) getChart().getPlot();
            XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
            for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                renderer.setSeriesStroke(i, new BasicStroke(1.0f));
            }
            if (structure != null && seriesByStruct.get(structure) != null) {
                int structureIndex = structureController.getStructures().indexOf(structure);
                if (structureIndex >= 0) {
                    int chainCount = structure.getChainCount();
                    for (int i = 0; i < chainCount; i++) {
                        int seriesIndex = structureIndex + i;
                        renderer.setSeriesStroke(seriesIndex, new BasicStroke(2.0f));
                    }
                }
            }
            recomputeSelections();
        } else if (structure != null) {
            // Set chains and title strings
            StringBuilder sb = new StringBuilder(structure.getName());
            List<String> listChains = controller.getTempComputedForChainListByStruct(structure);
            if (listChains != null) {
                sb.append(" Chain(s): ");
                for (String chain : listChains) {
                    sb.append(chain).append(", ");
                }
                sb.setLength(sb.length() - 2);
                sb.append(" ");
            }
            sb.append(" Mode(s): ");

            sb = getActiveModeStringBuider(structure, sb);
            sb.trimToSize();
            // set the chart title
            if (getChart() != null) {
                getChart().setTitle(sb.toString());
            }

            createData(structure, isActiveModeChanged);

            XYPlot plot = (XYPlot) getChart().getPlot();
            XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
            for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                renderer.setSeriesStroke(i, new BasicStroke(1.0f));
            }

            recomputeSelections();
        }
    }

    private void createData(Structure structure, Boolean isActiveModeChange) {
        // Creates a new data.
        if (controller.getActiveChainListByStruct(structure) != null) {
            if (seriesByStruct.get(structure) == null) {
                computeSeriesData(structure);
            } else if (seriesByStruct.get(structure) != null) {
                //try {
                //
                //} catch (UnknownKeyException e) {
                //    log.error("Unknown XYSeries Key error");
                //}

                if (!isActiveModeChange) {
                    for (Map.Entry<Long, XYSeries> seriesMapEntry : seriesByStruct.get(structure)) {
                        if (seriesMapEntry != null) {
                            mainCollection.addSeries(seriesMapEntry.getValue());
                        } else {
                            // do nothing?
                        }
                    }
                } else {
                    computeSeriesData(structure);
                }
            }
        }
    }

    private void computeSeriesData(Structure structure) {
        int offset = 0;
        // Extract all Keys to access mainSeriesId
        // Get all keys from the map, sorted
        List<Long> sortedKeys = seriesByStruct.values().stream()
                .flatMap(List::stream)
                .map(Map.Entry::getKey)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
        // Store the last key in a variable
        Long lastKey = sortedKeys.isEmpty() ? -1L : sortedKeys.get(sortedKeys.size() - 1);

        XYSeries series = null;
        ArrayList<Map.Entry<Long, XYSeries>> seriesList = new ArrayList<>();
        for (Chain chain : controller.getActiveChainListByStruct(structure)) {
            if (chain == null) {
                continue;
            }
            series = new XYSeries(lastKey + 1);
            int lastSequenceNumber = 0;
            for (Residue residue : chain.getResidues()) {
                if (residue.isAminoAcid()
                        && !residue.isSolvent()
                        && residue.getStructure().equals(structure)) {
                    double value = controller.getFluctuationByStruct(structure, residue);
                    series.add(residue.getSequenceNumber() + offset, value);
                    lastSequenceNumber = residue.getSequenceNumber();
                }
            }
            // Increased per current structurec chain
            seriesList.add(new SimpleEntry(lastKey + 1, series));
            lastKey++;
            mainCollection.addSeries(series);
            offset = lastSequenceNumber;
        }
        seriesByStruct.put(structure, seriesList);
    }

    private void recomputeSelections() {
        Structure structure = controller.getSelectedStructure();

        if (selectedCollection.getSeriesCount() > 0) {
            selectedCollection.removeAllSeries();
        }

        XYPlot plot = (XYPlot) getChart().getPlot();
        XYLineAndShapeRenderer selectionRenderer = (XYLineAndShapeRenderer) plot.getRenderer(1);

        // Creates a new series for selections.
        int selectionSeriesID = 0;
        for (GlobalSelection selection : selectionController.getActiveSelections()) {
            Set<Chain> ResidueChainListSet = selection.getResidues().stream().map(r -> r.getChain()).collect(Collectors.toSet());
            boolean isAminoSolvent = selection.getResidues().stream().allMatch(i -> (i.isAminoAcid() && !i.isSolvent()));
            // boolean isFromStructure = 
            if (!controller.isComparativeModeFlucts) {
                if (!selection.getResidues().isEmpty()
                        && controller.getActiveChainListByStruct(structure) != null
                        && controller.getActiveChainListByStruct(structure).containsAll(ResidueChainListSet)
                        && isAminoSolvent) {
                    XYSeries series = new XYSeries(selectionSeriesID);
                    for (Residue residue : selection.getStructureSelections().get(structure).getResidues()) {
                        if (residue.getStructure() == structure) {
                            double fluctuation = controller.getFluctuationByStruct(structure, residue);
                            series.add(residue.getSequenceNumber(), fluctuation);
                        }
                    }

                    selectedCollection.addSeries(series);

                    ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME);
                    ColorProfile profile = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection);
                    Color color = uniform.getColor(selection.getId(), profile);
                    selectionRenderer.setSeriesPaint(selectionSeriesID, color.toColor());
                    selectionRenderer.setSeriesShape(selectionSeriesID, ShapeUtilities.createDiamond(3f));
                    selectionSeriesID++;
                }
            } else {
                for (Structure struct : structureController.getStructures()) {
                    if (!selection.getResidues().isEmpty()
                            && controller.getActiveChainListByStruct(struct) != null
                            && ResidueChainListSet.stream().anyMatch(controller.getActiveChainListByStruct(struct)::contains)
                            && isAminoSolvent) {
                        XYSeries series = new XYSeries(selectionSeriesID);
                        for (Residue residue : selection.getStructureSelections().get(struct).getResidues()) {
                            //if (residue.getStructure() == struct) {
                            double fluctuation = controller.getFluctuationByStruct(struct, residue);
                            series.add(residue.getSequenceNumber(), fluctuation);
                            //}
                        }

                        selectedCollection.addSeries(series);

                        ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME);
                        ColorProfile profile = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection);
                        Color color = uniform.getColor(selection.getId(), profile);
                        selectionRenderer.setSeriesPaint(selectionSeriesID, color.toColor());
                        selectionRenderer.setSeriesShape(selectionSeriesID, ShapeUtilities.createDiamond(3f));
                        selectionSeriesID++;
                    }
                }
            }
        }
    }

    private void recomputeSelectionsNew() {
        Structure structure = controller.getSelectedStructure();

        /*if (selectedCollectionByStruct != null
                && selectedCollectionByStruct.get(structure) != null
                && selectedCollectionByStruct.get(structure).getSeriesCount() > 0) {
            selectedCollectionByStruct.get(structure).removeAllSeries();
            //Re add empty series
            if (structureController != null && structureController.getStructures() != null) {
                for (Structure struct : structureController.getStructures()) {
                    selectedCollectionByStruct.put(struct, new XYSeriesCollection());
                }
            }
        }*/
        XYPlot plot = (XYPlot) getChart().getPlot();
        XYLineAndShapeRenderer selectionRenderer = (XYLineAndShapeRenderer) plot.getRenderer(1);

        // Creates a new series for selections.
        int selectionSeriesID = 0;
        for (GlobalSelection selection : selectionController.getActiveSelections()) {
            Set<Chain> ResidueChainListSet = selection.getResidues().stream().map(r -> r.getChain()).collect(Collectors.toSet());
            boolean isAminoSolvent = selection.getResidues().stream().allMatch(i -> (i.isAminoAcid() && !i.isSolvent()));
            // boolean isFromStructure = 
            if (!selection.getResidues().isEmpty()
                    && controller.getActiveChainListByStruct(structure) != null
                    && controller.getActiveChainListByStruct(structure).containsAll(ResidueChainListSet)
                    && isAminoSolvent) {
                XYSeries series = new XYSeries(selectionSeriesID);
                for (Residue residue : selection.getStructureSelections().get(structure).getResidues()) {
                    if (residue.getStructure() == structure) {
                        double fluctuation = controller.getFluctuationByStruct(structure, residue);
                        series.add(residue.getSequenceNumber(), fluctuation);
                    }
                }
                /*if (selectedCollectionByStruct != null
                        && selectedCollectionByStruct.get(structure) != null) {
                    selectedCollectionByStruct.get(structure).addSeries(series);
                }*/

                ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME);
                ColorProfile profile = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection);
                Color color = uniform.getColor(selection.getId(), profile);
                selectionRenderer.setSeriesPaint(selectionSeriesID, color.toColor());
                selectionRenderer.setSeriesShape(selectionSeriesID, ShapeUtilities.createDiamond(3f));
                selectionSeriesID++;
            }
        }
    }

//==============================================================================
// AbstractVisPanel
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    protected Plot generatePlot(DefaultDataset<DefaultDataItem_OLD> dataset) {
        NumberAxis xAxis = new NumberAxis("Residue ID");
        NumberAxis yAxis = new NumberAxis("Fluctuation");
        Structure structure = controller.getSelectedStructure();

        mainCollection = new XYSeriesCollection();
        selectedCollection = new XYSeriesCollection();
        /*selectedCollectionByStruct = new HashMap<>();
        if (structureController != null && structureController.getStructures() != null) {
            for (Structure struct : structureController.getStructures()) {
                selectedCollectionByStruct.put(struct, new XYSeriesCollection());
            }
        }*/

        // Main renderer for the fluctuation line.
        XYLineAndShapeRenderer mainRenderer = new XYLineAndShapeRenderer(true, false);
        XYPlot plot = new XYPlot(mainCollection, xAxis, yAxis, mainRenderer);
        mainRenderer.setSeriesPaint(0, Color.black);

        plot.setOrientation(PlotOrientation.VERTICAL);
        plot.setBackgroundPaint(Color.white);
        plot.setDomainGridlinePaint(Color.gray);
        plot.setRangeGridlinePaint(Color.gray);

        plot.setDomainPannable(false);
        plot.setRangePannable(false);

        // Selection renderer.
        XYLineAndShapeRenderer selectionRenderer = new XYLineAndShapeRenderer(false, true);
        plot.setRenderer(1, selectionRenderer);

        plot.setDataset(1, selectedCollection);
        /*if (selectedCollectionByStruct != null && selectedCollectionByStruct.get(structure) != null) {
            plot.setDataset(1, selectedCollectionByStruct.get(structure));
        }*/

        return plot;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected JFreeChart generateChart(final DefaultDataset<DefaultDataItem_OLD> dataset) {
        JFreeChart chart = new JFreeChart(null, JFreeChart.DEFAULT_TITLE_FONT, generatePlot(dataset), false);
        chart.setBackgroundPaint(Color.white);
        return chart;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseReleased(MouseEvent event) {
        if ((event.getModifiers() & this.selectionMask) == this.selectionMask) {
            setMouseZoomable(false);
        }

        super.mouseReleased(event);

        if ((event.getModifiers() & this.selectionMask) == this.selectionMask) {
            setMouseZoomable(true);
        }
        globalSelection = null;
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

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseMoved(MouseEvent e) {
        super.mouseMoved(e);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseClicked(MouseEvent event) {
        super.mouseClicked(event);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseDragged(MouseEvent event) {
        super.mouseDragged(event);

        if (this.selectionStartPoint != null && this.selectionEndPoint != null) {

            int minX = (int) Math.min(selectionStartPoint.getX(), selectionEndPoint.getX());
            int minY = (int) Math.min(selectionStartPoint.getY(), selectionEndPoint.getY());
            int maxX = (int) Math.max(selectionStartPoint.getX(), selectionEndPoint.getX());
            int maxY = (int) Math.max(selectionStartPoint.getY(), selectionEndPoint.getY());

            this.zoomRectangle = new Rectangle(minX, minY, maxX - minX, maxY - minY);

            Point2D start = getPointInXYPlot((int) selectionStartPoint.getX(), (int) selectionStartPoint.getY());
            Point2D end = getPointInXYPlot((int) selectionEndPoint.getX(), (int) selectionEndPoint.getY());

            Structure structure = controller.getSelectedStructure();

            double minFluct = Math.min(start.getY(), end.getY());
            double maxFluct = Math.max(start.getY(), end.getY());
            int minRes = (int) Math.min(start.getX(), end.getX());
            int maxRes = (int) Math.max(start.getX(), end.getX());

            Set<Residue> residues = new HashSet<>();

            if (!controller.isComparativeModeFlucts) {
                List<Chain> testChainList = new ArrayList<>(structure.getChains(new HashSet(controller.getTempComputedForChainListByStruct(structure))));
                for (int sequence = (int) Math.min(start.getX(), end.getX()); sequence < Math.max(start.getX(), end.getX()); sequence++) {
                    Residue residue = null;
                    if (testChainList.get(0).equals(structure.getChains().get(0))) {
                        try {
                            String resString = String.valueOf(sequence);
                            if (!resString.equals("")) {
                                residue = structure.findResidue(resString);
                            }
                        } catch (IllegalArgumentException e) {
                            // do nothing 
                        }
                    } else {
                        residue = CorrelationPlot.resolveUniqueResidue(testChainList, sequence);
                    }
                    if (residue != null) {
                        double fluctuation = controller.getFluctuationByStruct(structure, residue);
                        if (fluctuation > minFluct && fluctuation < maxFluct) {
                            residues.add(residue);
                        }
                    }
                }
            } else {
                for (Structure struct : structureController.getStructures()) {
                    List<Chain> testChainList = new ArrayList<>(struct.getChains(new HashSet(controller.getTempComputedForChainListByStruct(struct))));
                    List<Residue> resList = new ArrayList<>();
                    for (Chain ch : testChainList) {
                        resList.addAll(ch.getResidues().stream().filter(res -> res.isAminoAcid() && !res.isSolvent()).collect(Collectors.toList()));
                    }
                    for (int sequence = (int) Math.min(start.getX(), end.getX()); sequence < Math.max(start.getX(), end.getX()); sequence++) {
                        Residue residue = null;
                        if (testChainList.get(0).equals(struct.getChains().get(0))) {
                            try {
                                String resString = String.valueOf(sequence);
                                if (!resString.equals("")) {
                                    residue = struct.findResidue(resString);
                                }
                            } catch (IllegalArgumentException e) {
                                // do nothing 
                            }
                        } else if (!resList.isEmpty()
                                && resList.get(0).getSequenceNumber() <= sequence
                                && sequence <= resList.get(resList.size() - 1).getSequenceNumber()) {
                            residue = CorrelationPlot.resolveUniqueResidue(testChainList, sequence);
                        }
                        if (residue != null) {
                            double fluctuation = controller.getFluctuationByStruct(struct, residue);
                            if (fluctuation > minFluct && fluctuation < maxFluct) {
                                residues.add(residue);
                            }
                        }
                    }
                }
            }

            if (selectionController.getSelection(globalSelection.getName()) == null) {
                selectionController.addSelection(globalSelection.getName(), globalSelection);
            }
            globalSelection.clear();
            globalSelection.select(residues);
            selectionController.fireSelectionChanged(globalSelection);
            globalSelection.setName(String.format("Mod: XXX, Fluct: %.2f - %.2f, Res: %d - %d", minFluct, maxFluct, minRes, maxRes));
            if (residues.isEmpty()) {
                selectionController.removeSelection(globalSelection);
            }
            recomputeSelections();
        }
    }

//==============================================================================
// SelectionListener
//==============================================================================
    @Override
    public void selectionAdded(GlobalSelection selection) {
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
    }

//==============================================================================
// SelectionActivityListener
//==============================================================================
    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        recomputeSelections();
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        recomputeSelections();
    }

//==============================================================================
// NMAListener
//==============================================================================
    @Override
    public void nmaResultAdded(NMAEvent e) {
        recomputeDataset(true);
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        recomputeDataset(true);
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        // do nothing
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        recomputeDataset(true);
    }

    @Override
    public void activeNMASetsChanged() {
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
        // do nothing
    }

//==============================================================================
// NMACombinationListener
//==============================================================================
    @Override
    public void activeNMACombinationsChanged(NMACombinationEvent e) {
        recomputeDataset(true);
    }

    @Override
    public void activeNMACombinationSetsChanged() {
        // do nothing
    }

//==============================================================================
// SelectionChangeListener
//==============================================================================
    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        recomputeSelections();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        recomputeSelections();
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        recomputeSelections();
    }

    @Override
    public void selectionNameChanged(GlobalSelection selection) {
    }

//==============================================================================
// NMAFluctuationListener
//==============================================================================
    @Override
    public void onFluctuationsComputed() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Structure struct = NMAController.getDefault().getSelectedStructure();
                if (seriesByStruct.get(struct) != null) {
                    seriesByStruct.remove(struct);
                }
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                XYPlot plot = (XYPlot) getChart().getPlot();
                XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
                for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                    renderer.setSeriesStroke(i, new BasicStroke(1.0f));
                }
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                XYPlot plot = (XYPlot) getChart().getPlot();
                XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
                for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                    renderer.setSeriesStroke(i, new BasicStroke(1.0f));
                }
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void onNMAActiveChainChanged() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void onComparativeModeActivated() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void structureAdded(StructureEvent e) {
        /*if (selectedCollectionByStruct == null ) {
            selectedCollectionByStruct = new HashMap<>();
            if (structureController != null && structureController.getStructures() != null) {
                for (Structure struct : structureController.getStructures()) {
                    selectedCollectionByStruct.put(struct, new XYSeriesCollection());
                }
            }
        } else if(selectedCollectionByStruct.isEmpty()){
            if (structureController != null && structureController.getStructures() != null) {
                for (Structure struct : structureController.getStructures()) {
                    selectedCollectionByStruct.put(struct, new XYSeriesCollection());
                }
            }
        }*/
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                if (controller.getSelectedStructure() == null) {
                    XYPlot plot = (XYPlot) getChart().getPlot();
                    XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
                    for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                        renderer.setSeriesStroke(i, new BasicStroke(1.0f));
                    }
                }
            }
        });
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // do nothing
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // do nothing
    }

}
