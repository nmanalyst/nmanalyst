package cz.caver.nma.gui.correlation;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.nma.NMAController;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Image;
import java.awt.Shape;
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
import java.util.Set;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

public class CorrelationPlot extends MatrixPlot implements DatasetEventListener {

    SelectionController sc = SelectionController.getDefault();
    NMAController controller = NMAController.getDefault();
    SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
    private final NumberAxis axis = new NumberAxis();
    Rectangle2D dataArea;
    public Map<Structure, Image> precomputedBuffersByStruct = new HashMap();

    public CorrelationPlot(CorrelationDataset dataset) {
        super(dataset);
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

        if (!precomputedBuffersByStruct.containsKey(controller.getSelectedStructure())) {
            GraphicsConfiguration gc = g2d.getDeviceConfiguration();
            precomputedBuffersByStruct.put(controller.getSelectedStructure(), gc.createCompatibleImage(size, size, Transparency.TRANSLUCENT));

            Image buffer = precomputedBuffersByStruct.get(controller.getSelectedStructure());

            Graphics2D offscreen = (Graphics2D) buffer.getGraphics();

            List<PropertyValue_OLD> rowKeys = dataset.getRowKeys();
            List<PropertyValue_OLD> columnKeys = dataset.getColumnKeys();

            for (PropertyValue_OLD rowKey : rowKeys) {
                LEFT_AXIS_SIZE = Math.max(offscreen.getFontMetrics().stringWidth(rowKey.stringValue()), LEFT_AXIS_SIZE);
            }

            for (PropertyValue_OLD columnKey : columnKeys) {
                TOP_AXIS_SIZE = Math.max(offscreen.getFontMetrics().stringWidth(columnKey.stringValue()), TOP_AXIS_SIZE);
            }

            BLOCK_WIDTH = offscreenArea.getWidth() / (float) columnKeys.size();
            BLOCK_HEIGHT = offscreenArea.getHeight() / (float) rowKeys.size();

            int i = 0;
            for (PropertyValue_OLD columnKey : columnKeys) {
                int j = 0;
                for (PropertyValue_OLD rowKey : rowKeys) {
                    IDataItem_OLD pair = dataset.getPair(rowKey, columnKey);
                    Rectangle2D itemArea = new Rectangle2D.Double(offscreenArea.getMaxX() - i * BLOCK_WIDTH, offscreenArea.getMaxY() - j * BLOCK_HEIGHT, BLOCK_WIDTH - 1, BLOCK_HEIGHT - 1);
                    if (pair != null && pair.isVisible()) {
                        SimpleDataItemShape<? extends Shape> itemShape = getDataItemShape(pair, itemArea);
                        registerDataItemShape(itemShape);
                        itemShape.setRenderingStyle(true, true);
                        itemShape.draw(offscreen);
                    } else {
                        offscreen.setColor(new Color(230, 230, 230).toColor());
                        offscreen.fill(itemArea);
                    }
                    j++;
                }
                i++;
            }
        }

        // Various legend settings.
        int LEGEND_HEIGHT = 200;
        int LEGEND_WIDHT = 80;
        int LEGEND_TOP_PADDING = (int) (area.getHeight() - LEGEND_HEIGHT) / 2;

        // Renders the legend.
        Rectangle2D legend = new Rectangle2D.Double(area.getWidth() - LEGEND_WIDHT, LEGEND_TOP_PADDING, LEGEND_WIDHT, LEGEND_HEIGHT);
        dataset.getZProperty().drawLegend(g2d, RectangleEdge.LEFT, legend, dataset);

        // Updates the area explucing the legend.
        int insets = 10;
        int axis_offset = 30;
        dataArea = new Rectangle2D.Double(area.getX() + insets + axis_offset, area.getY() + insets, area.getWidth() - LEGEND_WIDHT - 2 * insets - axis_offset, area.getHeight() - 2 * insets - axis_offset);

        // Renders the precomputed matrix.
        double scaleX = dataArea.getWidth() / size;
        double scaleY = dataArea.getHeight() / size;
        AffineTransform transform = AffineTransform.getTranslateInstance(dataArea.getX(), dataArea.getY());
        transform.scale(scaleX, scaleY);
        Structure structure = controller.getSelectedStructure();
        g2d.drawImage(precomputedBuffersByStruct.get(structure), transform, null);

        ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME);

        if (structure != null) {
            double spaceX = dataArea.getWidth() / structure.getAminoAcidResidueCount();
            double spaceY = dataArea.getHeight() / structure.getAminoAcidResidueCount();

            g2d.setStroke(new BasicStroke(4));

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

//            for (GlobalSelection selection : sc.getActiveSelections()) {
//                if (selection.getResidues().size() > 0) {
//
//                    ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME);
//                    ColorProfile profile = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection);
//                    Color color = uniform.getColor(selection.getId(), profile);
//                    g2d.setColor(color.toColor());
//
//                    int residuesOffsetInPDB = structure.getResidues().get(0).getSequenceNumber();
//
//                    // find continuous intervals
//                    ArrayList<Residue> ordered = new ArrayList<>(selection.getResidues());
//                    Collections.sort(ordered, new Comparator<Residue>() {
//                        @Override
//                        public int compare(Residue o1, Residue o2) {
//                            return Integer.compare(o1.getSequenceNumber(), o2.getSequenceNumber());
//                        }
//                    });
//
//                    if (selection.getResidues().size() > 10) {
//                        Set<ResidueSequence> sequences = new HashSet<>();
//                        int startSeq = ordered.get(0).getSequenceNumber() - residuesOffsetInPDB;
//                        int currentSeq = ordered.get(0).getSequenceNumber() - residuesOffsetInPDB;
//                        for (int i = 1; i < ordered.size(); i++) {
//                            int prevSeq = ordered.get(i - 1).getSequenceNumber() - residuesOffsetInPDB;
//                            currentSeq = ordered.get(i).getSequenceNumber() - residuesOffsetInPDB;
//                            if (currentSeq - prevSeq != 1) {
//                                sequences.add(new ResidueSequence(startSeq, prevSeq));
//                                startSeq = currentSeq;
//                            }
//                        }
//                        sequences.add(new ResidueSequence(startSeq, currentSeq));
//
//                        for (ResidueSequence sequence1 : sequences) {
//                            for (ResidueSequence sequence2 : sequences) {
//                                int x1 = (int) (dataArea.getMinX() + sequence1.start * spaceX);
//                                int y1 = (int) (dataArea.getMaxY() - sequence2.start * spaceY);
//                                int x2 = (int) (dataArea.getMinX() + sequence1.end * spaceX);
//                                int y2 = (int) (dataArea.getMaxY() - sequence2.end * spaceY);
//
//                                if (sequence1 == sequence2) {
//                                    g2d.setStroke(new BasicStroke(1));
//                                } else {
//                                    g2d.setStroke(new BasicStroke(4));
//                                }
//                                g2d.drawRect(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x1 - x2), Math.abs(y1 - y2));
//                            }
//                        }
//                    } else {
//                        for (Residue residue1 : selection.getResidues()) {
//                            for (Residue residue2 : selection.getResidues()) {
//                                if (residue1.isAminoAcid() && residue2.isAminoAcid()) {
//
//                                    if (residue1.getStructure() == structure && residue2.getStructure() == structure) {
//                                        int seq1 = residue1.getSequenceNumber() - residuesOffsetInPDB;
//                                        int seq2 = residue2.getSequenceNumber() - residuesOffsetInPDB;
//
//                                        double x1 = area.getMinX() + seq1 * spaceX;
//                                        double y1 = area.getMaxY() - seq2 * spaceY;
//                                        g2d.drawOval((int) x1 - 1, (int) y1 - 2, 2, 2);
//                                    }
//                                }
//                            }
//                        }
//                    }
//                }
//            }
//        }
        }

        // Renders the axes.
        CorrelationDataset correlationDataset = (CorrelationDataset) dataset;
        axis.setRange(correlationDataset.getMinSeq(), correlationDataset.getMaxSeq());

        g2d.translate(0, dataArea.getHeight() + 20);
        axis.draw(g2d, 0, area, dataArea, RectangleEdge.BOTTOM, null);
        g2d.translate(40, -dataArea.getHeight() - 20);
        axis.draw(g2d, 0, area, dataArea, RectangleEdge.LEFT, null);
    }

    private Set<ResidueSequence> getSequences(Set<Residue> residues) {
        ArrayList<Residue> ordered = new ArrayList<>(residues);
        Collections.sort(ordered, new Comparator<Residue>() {
            @Override
            public int compare(Residue o1, Residue o2) {
                return Integer.compare(o1.getSequenceNumber(), o2.getSequenceNumber());
            }
        });

        int i = 0;
        Set<ResidueSequence> sequences = new HashSet<>();
        if (!ordered.isEmpty()) {
            try {
                while (!ordered.get(i).isAminoAcid()) {
                    i++;
                }
            } catch (Exception e) {
                // The selection contains only non amino acid residues
                i = 0;
                Exceptions.printStackTrace(e);
            }

            int startSeq = ordered.get(i).getSequenceNumber();
            int currentSeq = ordered.get(i).getSequenceNumber();
            for (i = i + 1; i < ordered.size(); i++) {
                if (ordered.get(i).isAminoAcid()) {
                    int prevSeq = ordered.get(i - 1).getSequenceNumber();
                    currentSeq = ordered.get(i).getSequenceNumber();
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
        int residuesOffsetInPDB = controller.getSelectedStructure().getResidues().get(0).getSequenceNumber();

        int x1 = (int) (dataArea.getMinX() + (sequence1.start - residuesOffsetInPDB) * spaceX);
        int y1 = (int) (dataArea.getMaxY() - (sequence2.start - residuesOffsetInPDB) * spaceY);
        int x2 = (int) (dataArea.getMinX() + (sequence1.end - residuesOffsetInPDB) * spaceX);
        int y2 = (int) (dataArea.getMaxY() - (sequence2.end - residuesOffsetInPDB) * spaceY);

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
        g2d.drawLine(40, minY, 40, maxY);
    }

//==============================================================================
// DatasetEventListener
//==============================================================================
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        precomputedBuffersByStruct.replace(controller.getSelectedStructure(), null); // this should be in the panel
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
}
