package cz.caver.nma.gui.correlation;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPlot;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Image;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.apache.commons.collections4.iterators.IteratorIterable;
import org.apache.commons.collections4.iterators.ReverseListIterator;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

public class CorrelationPlot extends MatrixPlot implements DatasetEventListener, NMAListener {

    SelectionController sc = SelectionController.getDefault();
    NMAController nmaController = NMAController.getDefault();
    SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
    private final NumberAxis axis = new NumberAxis();
    Rectangle2D dataArea;
    Rectangle2D dataAreaMatrix;
    public Map<Structure, Image> precomputedBuffersByStruct = new HashMap();
    public Map<Structure, Boolean> isBuffferComnputingByStruct = new HashMap();
    private static final Log log = new Log(Functions.class);

    // Various legend settings.
    public int LEGEND_HEIGHT = 200;
    public int LEGEND_WIDHT = 80;
    public int insets = 10;
    public int axis_offset = 30;

    int CHAIN_OFFSET = 2 * insets + axis_offset;
    int CHAIN_VERTICAL_OFFSET = (axis_offset / 2) + 2;

    public CorrelationPlot(CorrelationDataset dataset) {
        super(dataset);

        init();
    }

    private void init() {
        nmaController.registerListener(this);
    }

    @Override
    public void setDataset(IMatrixDataset dataset) {
        if (this.dataset != null) {
            this.dataset.removeListener(this);
        }
        if (dataset != null) {
            dataset.registerListener(this);
        }
        super.setDataset(dataset);
    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        precomputedBuffersByStruct.keySet().removeIf(k -> k.equals(e.getStructure()));
        isBuffferComnputingByStruct.keySet().removeIf(k -> k.equals(e.getStructure()));

        nmaController.setDataset(NMADataType.CORRELATION, null);
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
    }

    @Override
    public void activeNMASetsChanged() {
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
    }

    @Override
    public IDataType getDataType() {
        return NMADataType.CORRELATION;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
    }

    private class ResidueSequence {

        public int start;
        public int end;

        public ResidueSequence(int start, int end) {
            this.start = start;
            this.end = end;
        }

        @Override
        public int hashCode() {
            int hash = this.start * 31 + this.end * 17;
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            final ResidueSequence other = (ResidueSequence) obj;
            if (this.start != other.start) {
                return false;
            }
            if (this.end != other.end) {
                return false;
            }
            return true;
        }

    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {

        int size = 2048;
        Rectangle2D offscreenArea = new Rectangle2D.Float(0, 0, size, size);

        if ((!precomputedBuffersByStruct.containsKey(nmaController.getSelectedStructure())
                && (isBuffferComnputingByStruct.get(nmaController.getSelectedStructure()) == null || !isBuffferComnputingByStruct.get(nmaController.getSelectedStructure())))
                || nmaController.getIsCorrelationResetMapByStruct().get(nmaController.getSelectedStructure())) {

            // invokeLater put the runnable onto the main GUI thread, when the user is not interacting with the GUI
            // this.repaint for the CorrelationRepaint
            GraphicsConfiguration gc = g2d.getDeviceConfiguration();
            precomputedBuffersByStruct.put(nmaController.getSelectedStructure(), gc.createCompatibleImage(size, size, Transparency.TRANSLUCENT));

            Image buffer = precomputedBuffersByStruct.get(nmaController.getSelectedStructure());

            Graphics2D offscreen = (Graphics2D) buffer.getGraphics();

            // put dataset in rendering method
            // OR return them from rendering method, into the whenComplete         
            nmaController.renderCorrelationChart(dataset, buffer, offscreen, offscreenArea)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        // WindowManager.getDefault().invokeWhenUIReady(()
                        //        -> {
                        /*CorrelationTopComponent ctc = (CorrelationTopComponent) WindowManager.getDefault().findTopComponent("CorrelationTopComponent");
                        if (ctc != null) {
                            ctc.refreshCorrelationPanel();
                        }*/
                        isBuffferComnputingByStruct.put(nmaController.getSelectedStructure(), false);
                        nmaController.getDataset(NMADataType.CORRELATION).repaintJFreeChart();
                        // });
                    });

            isBuffferComnputingByStruct.put(nmaController.getSelectedStructure(), true);
            nmaController.getIsCorrelationResetMapByStruct().put(nmaController.getSelectedStructure(), false);
        }

        if (precomputedBuffersByStruct.containsKey(nmaController.getSelectedStructure())
                && (isBuffferComnputingByStruct.get(nmaController.getSelectedStructure()) == null || !isBuffferComnputingByStruct.get(nmaController.getSelectedStructure()))) {

            int LEGEND_TOP_PADDING = (int) (area.getHeight() - LEGEND_HEIGHT) / 2;

            // Renders the legend.
            Rectangle2D legend = new Rectangle2D.Double(area.getWidth() - LEGEND_WIDHT, LEGEND_TOP_PADDING, LEGEND_WIDHT, LEGEND_HEIGHT);
            dataset.getZProperty().drawLegend(g2d, RectangleEdge.LEFT, legend, dataset);

            // Updates the area excluding the legend.
            dataArea = new Rectangle2D.Double(area.getX() + insets + axis_offset, area.getY() + insets, area.getWidth() - LEGEND_WIDHT - 2 * insets - axis_offset, area.getHeight() - 2 * insets - axis_offset);

            // Renders the precomputed matrix.
            double scaleX = dataArea.getWidth() / size;
            double scaleY = dataArea.getHeight() / size;
            AffineTransform transform = AffineTransform.getTranslateInstance(dataArea.getX(), dataArea.getY());
            transform.scale(scaleX, scaleY);
            Structure structure = nmaController.getSelectedStructure();
            g2d.drawImage(precomputedBuffersByStruct.get(structure), transform, null);

            ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME);

            if (structure != null) {
                List<Residue> testResidueList = new ArrayList<>();
                for (String cLetter : nmaController.getTempComputedForChainListByStruct(structure)) {
                    testResidueList.addAll(structure.getChain(cLetter).getResidues().stream()
                            .filter(r -> r.isBase20AminoAcid() && !r.isSolvent()).collect(Collectors.toList()));
                }
                double spaceX = dataArea.getWidth() / testResidueList.size();
                double spaceY = dataArea.getHeight() / testResidueList.size();

                //double spaceX = dataArea.getWidth() / structure.getAminoAcidResidueCount();
                //double spaceY = dataArea.getHeight() / structure.getAminoAcidResidueCount();
                g2d.setStroke(new BasicStroke(2));

                for (GlobalSelection selection1 : sc.getActiveSelections()) {
                    if (selection1.isEmpty()) {
                        continue;
                    }
                    ColorProfile profile1 = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection1);
                    Color color1 = uniform.getColor(selection1.getId(), profile1);
                    for (GlobalSelection selection2 : sc.getActiveSelections()) {
                        // finds continuous intervals
                        if (selection2.isEmpty()) {
                            continue;
                        }
                        ColorProfile profile2 = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection2);
                        Color color2 = uniform.getColor(selection2.getId(), profile2);

                        Set<ResidueSequence> sequences1 = getSequences(selection1.getResidues());
                        Set<ResidueSequence> sequences2 = getSequences(selection2.getResidues());

                        // one selection with just one sequence
                        if (sc.getActiveSelectionCount() == 1 && sequences1.size() == 1) {
                            for (ResidueSequence sequence : sequences1) {
                                drawSelection(g2d, sequence, sequence, color1, color2, spaceX, spaceY);
                            }

                        } else if ((sc.getActiveSelectionCount() == 1 && sequences1.size() > 1) || (sequences1 != sequences2)) {
                            // one selection with multiple sequences OR multiple selections  
                            for (ResidueSequence sequence1 : sequences1) {
                                for (ResidueSequence sequence2 : sequences2) {
                                    if (!sequence1.equals(sequence2)) {
                                        drawSelection(g2d, sequence1, sequence2, color1, color2, spaceX, spaceY);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            //g2d.setPaint(Color.black);
            //g2d.draw(dataArea);
            // Renders the axes.
            if (!nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
                CorrelationDataset correlationDataset = (CorrelationDataset) dataset;
                // correct nb of residues per chains
                //List<Chain> listAllChains = structure.getChains().stream().filter(c -> nmaController.getActiveChainListByStruct(structure).contains(c)).collect(Collectors.toList());
                List<Chain> listAllChains = structure.getChains().stream().filter(c -> nmaController.getTempComputedForChainListByStruct(structure).contains(c.getIdentifier())).collect(Collectors.toList());
                List<Double> axisCoeffList = new ArrayList<>();
                List<Double> axisCoeffListVert = new ArrayList<>();
                axisCoeffList.add(dataArea.getX());
                axisCoeffListVert.add(dataArea.getY());
                for (int i = 1; i <= listAllChains.size(); i++) {
                    axisCoeffList.add(((i * dataArea.getWidth()) / listAllChains.size()));
                    axisCoeffListVert.add(((i * dataArea.getHeight()) / listAllChains.size()));
                }
                int chCpt = 0;
                int chCptVert = 0;

                for (Chain ch : listAllChains) {
                    List<Residue> listRes = ch.getResidues().stream().filter(r -> r.isBase20AminoAcid() && !r.isSolvent()).collect(Collectors.toList());
                    axis.setRange(listRes.get(0).getSequenceNumber() - 0.5, listRes.get(listRes.size() - 1).getSequenceNumber() + 0.5); // 0.5 to move the axis tick into the middle
                    axis.setLabel("Chain " + ch.getIdentifier());

                    //// correctly split the axis based on the range of residues per chain
                    Rectangle2D newRectangleChainHoriz;

                    if (chCpt == 0) {
                        g2d.translate(0, dataArea.getHeight() + 2 * insets);
                        newRectangleChainHoriz = new Rectangle2D.Double(axisCoeffList.get(chCpt), dataArea.getY(), (dataArea.getWidth() / listAllChains.size()), dataArea.getHeight());
                    } else {
                        newRectangleChainHoriz = new Rectangle2D.Double(axisCoeffList.get(chCpt) + CHAIN_OFFSET + 1, dataArea.getY(), (dataArea.getWidth() / listAllChains.size()), dataArea.getHeight());
                    }

                    axis.draw(g2d, 0, area, newRectangleChainHoriz, RectangleEdge.BOTTOM, null);

                    chCpt += 1;
                }

                Iterable<Chain> reverse = new IteratorIterable(new ReverseListIterator(listAllChains));
                for (Chain ch : reverse) {
                    List<Residue> listRes = ch.getResidues().stream().filter(r -> r.isAminoAcid() && !r.isSolvent()).collect(Collectors.toList());
                    axis.setRange(listRes.get(0).getSequenceNumber() - 0.5, listRes.get(listRes.size() - 1).getSequenceNumber() + 0.5); // 0.5 to move the axis tick into the middle
                    axis.setLabel("Chain " + ch.getIdentifier());

                    Rectangle2D newRectangleChainVert;

                    if (chCptVert == 0) {
                        g2d.translate(CHAIN_OFFSET - 1, -dataArea.getHeight() - CHAIN_VERTICAL_OFFSET);
                        newRectangleChainVert = new Rectangle2D.Double(dataArea.getX(), axisCoeffListVert.get(chCptVert), dataArea.getWidth(), (dataArea.getHeight() / listAllChains.size()));
                    } else {
                        newRectangleChainVert = new Rectangle2D.Double(dataArea.getX(), axisCoeffListVert.get(chCptVert) + CHAIN_VERTICAL_OFFSET, dataArea.getWidth(), (dataArea.getHeight() / listAllChains.size()));

                    }
                    axis.draw(g2d, 0, area, newRectangleChainVert, RectangleEdge.LEFT, null);

                    chCptVert += 1;
                }

                List<Residue> chainListResidues = listAllChains.stream()
                        .flatMap(c -> c.getResidues().stream().filter(r -> r.isAminoAcid() && !r.isSolvent()))
                        .collect(Collectors.toList());
                if (listAllChains.size() != 1 && !nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
                    //axis.setRange(1/*chainListResidues.get(0).getSequenceNumber()*/, chainListResidues.get(chainListResidues.size() - 1).resolveResidueSequenceChainNumber() - chainListResidues.get(0).getSequenceNumber() - 1);
                    axis.setRange(1, chainListResidues.size() + 1);
                } else {
                    //axis.setRange(1/*chainListResidues.get(0).getSequenceNumber()*/, chainListResidues.size() - chainListResidues.get(0).getSequenceNumber() - 1);
                    axis.setRange(1, chainListResidues.size() + 1 /* since the are includes both strat and end, we need to pretend there is an extra residue*/);
                }
            }
        }
    }

    private Set<ResidueSequence> getSequences(Set<Residue> residues) {
        List<Residue> orderedResidues = new ArrayList<>(residues);
        Collections.sort(orderedResidues, new Comparator<Residue>() {
            @Override
            public int compare(Residue o1, Residue o2) {
                // Change to int for the method
                return Integer.compare(resolveResidueSequence(o1), resolveResidueSequence(o2));
            }
        });

//        List<Residue> orderedFiltered = new ArrayList<>(residues).stream().filter(r -> r.getStructure().equals(nmaController.getSelectedStructure())).collect(Collectors.toList());
//        Collections.sort(orderedFiltered, new Comparator<Residue>() {
//            @Override
//            public int compare(Residue o1, Residue o2) {
//                // Change to int for the method
//                return Integer.compare((int) o1.resolveResidueSequenceChainNumber(), (int) o2.resolveResidueSequenceChainNumber());
//            }
//        });
//
        int i = 0;
        Set<ResidueSequence> sequences = new HashSet<>();
        if (!orderedResidues.isEmpty()) {
            while (i < orderedResidues.size() && (!orderedResidues.get(i).isAminoAcid() || orderedResidues.get(i).isSolvent())) {
                i++;
            }

            int startSeq = resolveResidueSequence(orderedResidues.get(i));
            int currentSeq = resolveResidueSequence(orderedResidues.get(i));
            
            for (i = i + 1; i < orderedResidues.size(); i++) {
                if (orderedResidues.get(i).isAminoAcid() && !orderedResidues.get(i).isSolvent()) {
                    
                    int prevSeq = resolveResidueSequence(orderedResidues.get(i - 1));
                    currentSeq = resolveResidueSequence(orderedResidues.get(i));
                    if (currentSeq - prevSeq != 1) {
                        sequences.add(new ResidueSequence(startSeq, prevSeq));
                        startSeq = currentSeq;
                    }
                }
            }
            sequences.add(new ResidueSequence(startSeq, currentSeq));
        }
        return sequences;
    }

    private void drawSelection(Graphics2D g2d, ResidueSequence sequence1, ResidueSequence sequence2, Color color1, Color color2, double spaceX, double spaceY) {
        Structure structure = nmaController.getSelectedStructure();
        if (!nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
            List<Chain> testChainList = new ArrayList<>(structure.getChains(new HashSet(nmaController.getTempComputedForChainListByStruct(structure))));

            //int resdiueSequenceOffset = nmaController.getResdiuesFromComputedForChainList().get(0).getSequenceNumber() - 1;
            Residue residueSequence1Start = resolveResidue(testChainList, sequence1.start /*- 1*/ /*- resdiueSequenceOffset*/);
            Residue residueSequence2Start = resolveResidue(testChainList, sequence2.start/* - 1*/ /*- resdiueSequenceOffset*/);
            Residue residueSequence1End = resolveResidue(testChainList, sequence1.end /*- 1*/ /*- resdiueSequenceOffset*/);
            Residue residueSequence2End = resolveResidue(testChainList, sequence2.end /*- 1*/ /*- resdiueSequenceOffset*/);

            if ((residueSequence1Start == null && residueSequence1End == null) || (residueSequence2Start == null
                    && residueSequence2End == null)) {
                return;
            }

//            int resSequenceNumberFirst = /*nmaController.getResdiuesFromComputedForChainList().get(0).getSequenceNumber()*/ 1;
//            int sequence1StartFromChain;
//            int sequence2StartFromChain;
//            int sequence1EndFromChain;
//            int sequence2EndFromChain;
//            if (nmaController.getTempComputedForChainListByStruct(structure).size() == 1) {
//                sequence1StartFromChain = residueSequence1Start == null ? resSequenceNumberFirst : residueSequence1Start.getSequenceNumber() /*- 1*/;
//                sequence2StartFromChain = residueSequence2Start == null ? resSequenceNumberFirst : residueSequence2Start.getSequenceNumber() /*- 1*/;
//                sequence1EndFromChain = residueSequence1End == null ? resSequenceNumberFirst : residueSequence1End.getSequenceNumber();
//                sequence2EndFromChain = residueSequence2End == null ? resSequenceNumberFirst : residueSequence2End.getSequenceNumber();
//            } else {
//                sequence1StartFromChain = sequence1.start /*- 1*/;
//                sequence2StartFromChain = sequence2.start /*- 1*/;
//                sequence1EndFromChain = sequence1.end /*- 1*/;
//                sequence2EndFromChain = sequence2.end /*- 1*/;
//            }
//            int residue1FromChainOffset = 0;
//            int residue2FromChainOffset = 0;
//            if (residueSequence1Start != null && residueSequence2Start != null) {
//                residue1FromChainOffset = residueSequence1Start.getChain().getResidues()
//                        .stream().filter(r -> r.isAminoAcid() && !r.isSolvent()).collect(Collectors.toList()).get(0).getSequenceNumber() /*- 1*/;
//                residue2FromChainOffset = residueSequence2Start.getChain().getResidues()
//                        .stream().filter(r -> r.isAminoAcid() && !r.isSolvent()).collect(Collectors.toList()).get(0).getSequenceNumber() /*- 1*/;
//            } else {
//                //residue1FromChainOffset = resSequenceNumberFirst - 1;
//                /residue2FromChainOffset = resSequenceNumberFirst - 1;
//            }
            //int nbChain = structure.getChainCount();
            /*        
        List<Residue> testResidueList = new ArrayList<>();
        for (Chain chain : testChainList) {
        testResidueList.addAll(chain.getResidues().stream()
        .filter(r -> r.isAminoAcid() && !r.isSolvent()).collect(Collectors.toList()));
        }*/
            int x1 = (int) ((dataArea.getMinX() + (resolveResidueSequence(residueSequence1Start) - 1 /* we need to strat on the left*/) * spaceX));
            int x2 = (int) ((dataArea.getMinX() + (resolveResidueSequence(residueSequence1End)) * spaceX));
            int y1 = (int) ((dataArea.getMaxY() - (resolveResidueSequence(residueSequence2Start) - 1 /* we need to move one down as we render from bottom up*/) * spaceY));
            int y2 = (int) ((dataArea.getMaxY() - (resolveResidueSequence(residueSequence2End)) * spaceY));

            int minX = Math.min(x1, x2);
            int minY = Math.min(y1, y2);
            int maxX = Math.max(x1, x2);
            int maxY = Math.max(y1, y2);

            // horizontal
            g2d.setColor(color1.toColor());
            g2d.drawLine(minX, minY, maxX, minY);
            g2d.drawLine(minX, maxY, maxX, maxY);
            g2d.drawLine(minX, (int) dataArea.getHeight() + 20, maxX, (int) dataArea.getHeight() + 20);

            // vertical
            g2d.setColor(color2.toColor());
            g2d.drawLine(minX, minY, minX, maxY);
            g2d.drawLine(maxX, minY, maxX, maxY);
            g2d.drawLine(CHAIN_OFFSET - 1, minY, CHAIN_OFFSET - 1, maxY);
        }
    }

    public int resolveResidueSequence(Residue residue) {
        Structure s = residue.getStructure();
        int offset = 0;
        for (Chain otherChain : s.getChains()) {
            if (residue.getChain() != otherChain) {
                offset += otherChain.getAminoAcidResidues().size();
            } else {
                return offset + residue.getSequenceNumber() - residue.getChain().getAminoAcidResidues().get(0).getSequenceNumber() + 1;
            }
        }
        throw new IllegalArgumentException("The chain was not found in the structure for given residue.");
    }

    public Residue resolveResidue(List<Chain> compForChainList, int i) {

        List<Residue> res = new ArrayList<>();
        for (Chain chain : compForChainList) {
            for (Residue r : chain.getResidues()) {
                if (r.isAminoAcid() && r.isBase20AminoAcid() && !r.isSolvent()) {
                    res.add(r);
                }
            }
        }
        Residue r = res.get(i - 1);

        return r;

//        String chIndex = null;
//        Residue r = null;
//
//        for (Map.Entry ent : nmaController.getSequenceIdComputedForChainMap().entrySet()) {
//            List<Integer> listInt = (List<Integer>) ent.getValue();
//            if ((listInt.get(0) <= i) && (i <= listInt.get(1))) {
//                Chain ch = (Chain) ent.getKey();
//                chIndex = ch.getIdentifier();
//            }
//        }
//        
//        final String finalChIndex = chIndex;
//        boolean chainIndexInComputed = compForChainList.stream().anyMatch(c -> c.getIdentifier().equals(finalChIndex));
//        
//        final AtomicInteger atomici = new AtomicInteger(i);
//        boolean chainType = compForChainList.stream().allMatch(c -> {
//            List<Residue> resList = c.getResidues().stream().filter(res -> res.isAminoAcid() && !res.isSolvent()).collect(Collectors.toList());
//            if ((resList.get(0).getSequenceNumber() <= atomici.get())
//                    && (atomici.get() <= resList.get(resList.size() - 1).getSequenceNumber())
//                    && resList.get(0).getChain().equals(c)) {
//                return true;
//            } else {
//                return false;
//            }
//        });
//        if (chIndex != null && chainType) {
//            try {
//                r = nmaController.getSelectedStructure().findResidue(chIndex + ":" + String.valueOf(i));
//            } catch (java.lang.NumberFormatException e) {
//                log.error("Finding unique Residue from Correlation chart failed", e);
//                return null;
//            }
//        } else if (chIndex != null && chainIndexInComputed) {
//            try {
//                r = nmaController.getSelectedStructure().findResidueUniqueChain(String.valueOf(i));
//            } catch (java.lang.NumberFormatException e) {
//                log.error("Finding unique Residue from Correlation chart failed", e);
//                return null;
//            }
//        } else {
//            Set<Residue> resis = null;
//            try {
//                resis = nmaController.getSelectedStructure().findResidues(String.valueOf(i));
//            } catch (java.lang.NumberFormatException e) {
//                log.error("Finding unique Residue from Correlation chart failed", e);
//                return null;
//            }
//            if (resis.size() >= 1) {
//                Optional<Residue> rOpt = resis.stream().filter(res -> res.getChain().getIdentifier().equals(compForChainList.get(0).getIdentifier())).findFirst();
//                if (rOpt.isPresent()) {
//                    r = rOpt.get();
//                }
//            }
//        }
//        return r;
    }

//==============================================================================
// DatasetEventListener
//==============================================================================
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        precomputedBuffersByStruct.replace(nmaController.getSelectedStructure(), null); // this should be in the panel
    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
    }

    public NumberAxis getAxis() {
        return axis;
    }

    public Rectangle2D getDataArea() {
        if (dataArea == null) {
            return new Rectangle2D.Float();
        }
        return dataArea;
    }

    public double getBLOCK_WIDTH() {
        return BLOCK_WIDTH;
    }

    public double getBLOCK_HEIGHT() {
        return BLOCK_HEIGHT;
    }

    public Map<Structure, Image> getPrecomputedBuffersByStruct() {
        return precomputedBuffersByStruct;
    }
}
