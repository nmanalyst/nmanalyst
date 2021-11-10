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
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Transparency;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Lookup;

public class CorrelationPlot extends MatrixPlot implements DatasetEventListener {

    public Image buffer = null;
    SelectionController sc = SelectionController.getDefault();
    NMAController controller = NMAController.getDefault();
    SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
    private final NumberAxis axis = new NumberAxis();
    Rectangle2D dataArea;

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

    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {

        int size = 2048;
        Rectangle2D offscreenArea = new Rectangle2D.Float(0, 0, size, size);

        if (buffer == null) {
            GraphicsConfiguration gc = g2d.getDeviceConfiguration();
            this.buffer = gc.createCompatibleImage(size, size, Transparency.TRANSLUCENT);

            Graphics2D offscreen = (Graphics2D) this.buffer.getGraphics();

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
                    Rectangle2D itemArea = new Rectangle2D.Double(offscreenArea.getX() + i * BLOCK_WIDTH, offscreenArea.getY() + j * BLOCK_HEIGHT, BLOCK_WIDTH - 1, BLOCK_HEIGHT - 1);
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
        g2d.drawImage(buffer, transform, null);

        Structure structure = controller.getSelectedStructure();
        if (structure != null) {
            double spaceX = dataArea.getWidth() / structure.getAminoAcidResidueCount();
            double spaceY = dataArea.getHeight() / structure.getAminoAcidResidueCount();
            for (GlobalSelection selection : sc.getActiveSelections()) {

                if (selection.getResidues().size() > 0) {

                    ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME);
                    ColorProfile profile = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection);
                    Color color = uniform.getColor(selection.getId(), profile);
                    g2d.setColor(color.toColor());

                    int residuesOffsetInPDB = structure.getResidues().get(0).getSequenceNumber();

                    // find continuous intervals
                    ArrayList<Residue> ordered = new ArrayList<>(selection.getResidues());
                    Collections.sort(ordered, new Comparator<Residue>() {
                        @Override
                        public int compare(Residue o1, Residue o2) {
                            return Integer.compare(o1.getSequenceNumber(), o2.getSequenceNumber());
                        }
                    });

                    if (selection.getResidues().size() > 10) {
                        Set<ResidueSequence> sequences = new HashSet<>();
                        int startSeq = ordered.get(0).getSequenceNumber() - residuesOffsetInPDB;
                        int currentSeq = ordered.get(0).getSequenceNumber() - residuesOffsetInPDB;
                        for (int i = 1; i < ordered.size(); i++) {
                            int prevSeq = ordered.get(i - 1).getSequenceNumber() - residuesOffsetInPDB;
                            currentSeq = ordered.get(i).getSequenceNumber() - residuesOffsetInPDB;
                            if (currentSeq - prevSeq != 1) {
                                sequences.add(new ResidueSequence(startSeq, prevSeq));
                                startSeq = currentSeq;
                            }
                        }
                        sequences.add(new ResidueSequence(startSeq, currentSeq));

                        for (ResidueSequence sequence1 : sequences) {
                            for (ResidueSequence sequence2 : sequences) {
                                int x1 = (int) (dataArea.getMinX() + sequence1.start * spaceX);
                                int y1 = (int) (dataArea.getMaxY() - sequence2.start * spaceY);
                                int x2 = (int) (dataArea.getMinX() + sequence1.end * spaceX);
                                int y2 = (int) (dataArea.getMaxY() - sequence2.end * spaceY);

                                if (sequence1 == sequence2) {
                                    g2d.setStroke(new BasicStroke(1));
                                } else {
                                    g2d.setStroke(new BasicStroke(4));
                                }
                                g2d.drawRect(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x1 - x2), Math.abs(y1 - y2));
                            }
                        }
                    } else {
                        for (Residue residue1 : selection.getResidues()) {
                            for (Residue residue2 : selection.getResidues()) {
                                if (residue1.isAminoAcid() && residue2.isAminoAcid()) {

                                    if (residue1.getStructure() == structure && residue2.getStructure() == structure) {
                                        int seq1 = residue1.getSequenceNumber() - residuesOffsetInPDB;
                                        int seq2 = residue2.getSequenceNumber() - residuesOffsetInPDB;

                                        double x1 = area.getMinX() + seq1 * spaceX;
                                        double y1 = area.getMaxY() - seq2 * spaceY;
                                        g2d.drawOval((int) x1 - 1, (int) y1 - 2, 2, 2);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        //}

        // Renders the axes
        CorrelationDataset correlationDataset = (CorrelationDataset) dataset;
        axis.setRange(correlationDataset.getMinSeq(), correlationDataset.getMaxSeq());

        g2d.translate(0, dataArea.getHeight() + 20);
        axis.draw(g2d, 0, area, dataArea, RectangleEdge.BOTTOM, null);
        g2d.translate(40, -dataArea.getHeight() - 20);
        axis.draw(g2d, 0, area, dataArea, RectangleEdge.LEFT, null);

        // Draws domain axis.
    }

//==============================================================================
// DatasetEventListener
//==============================================================================
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        buffer = null; // this should be in the panel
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
