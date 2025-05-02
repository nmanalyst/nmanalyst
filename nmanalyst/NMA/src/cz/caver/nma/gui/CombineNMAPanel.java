package cz.caver.nma.gui;

import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import java.awt.event.MouseEvent;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.plot.Plot;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 *
 * @author Jan Byska
 */
public class CombineNMAPanel extends MatrixPanel<NMACombinationDataset, NMAController> {

    private final NMAController nmaController;

    public CombineNMAPanel() {
        super(NMADataType.COMBINE, NMAController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    public void forceChartRedraw() {
        // Force chart redraw
        fireChartChangeEvent();
        repaint();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Plot generatePlot(IMatrixDataset dataset) {
        MatrixPlot plot = new CombineNMAPlot(dataset);
        //plot.setColorX(Color.BLUE); FIX ME
        return plot;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the shape under the cursor will be selected. The decision is
     * based on the selection mask defined inside the data item shape.
     */
    @Override
    public void mouseClicked(MouseEvent event) {
        super.mouseClicked(event);

        // Gets coordinates.
        double mouseX = event.getX();
        double mouseY = event.getY();

        CombineNMAPlot plot = (CombineNMAPlot) getChart().getPlot();
        int modifiers = event.getModifiers();

//        NMADataset nmaDataset = nmaController.getDataset(NMADataType.NMA);
        if (!plot.getShapes().isEmpty()) {
//            plot.getDataset().setNotify(false);
            plot.getShapes().stream()
                    .filter((shape) -> ((modifiers & shape.getSelectionMask()) == shape.getSelectionMask() && shape.contains(mouseX, mouseY)))
                    .forEach((shape) -> {
                        if (shape.getDataItem() instanceof DefaultStringDataItem
                                && !(shape instanceof SimpleDataItemCombineNMALabelShape)) {
                            DefaultStringDataItem tempItem = (DefaultStringDataItem) shape.getDataItem();
                            if (tempItem.isSelected()) {
                                nmaController.addActiveSphereId(Double.parseDouble(tempItem.getName()));
                            } else if (!tempItem.isSelected()) {
                                nmaController.removeActiveSphereId(Double.parseDouble(tempItem.getName()));
                            }
                            if (nmaController.getDataset(NMADataType.NMA) != null) {
                                WindowManager wm = Lookup.getDefault().lookup(WindowManager.class);
                                SingleNMATopComponent tc = (SingleNMATopComponent) wm.findTopComponent("SingleNMATopComponent");
                                SingleNMAPlot singlePlot = (SingleNMAPlot) tc.getSingleNMAPanel2().getChart().getPlot();
                                singlePlot.getShapes().stream().forEach((AbstractDataItemShape combShape) -> {
                                    if (combShape.getDataItem() instanceof DefaultStringDataItem) {
                                        DefaultStringDataItem tempCombItem = (DefaultStringDataItem) combShape.getDataItem();
                                        if (tempCombItem.getName().equals(tempItem.getName())) {
                                            if (!tempCombItem.isSelected()) {
                                                tempCombItem.setSelection(true);
                                            } else {
                                                tempCombItem.setSelection(false);
                                            }
                                        }
                                    }
                                });
                                nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
                            }
                        }
                    });
        }
    }

    @Override
    public void mouseMoved(MouseEvent event) {
        super.mouseMoved(event);

        // Gets coordinates.
        float mouseX = event.getX();
        float mouseY = event.getY();
        CombineNMAPlot plot = (CombineNMAPlot) getChart().getPlot();

        // Moves the active cursorVertLeft.
        double valueX = 0;
        double valueY = 0;

        if (plot.getRightLabelSphereArea().contains(mouseX, mouseY)) {

            Double pitchX = (mouseX - plot.getCursorsPlotArea().getX()) / plot.getBLOCK_WIDTH();
            valueX = Math.floor(pitchX) * plot.getBLOCK_WIDTH() + plot.getAreaOffsetX();
            Double pitchY = (mouseY - plot.getCursorsPlotArea().getY()) / plot.getBLOCK_HEIGHT();
            valueY = Math.max(plot.getRightLabelSphereArea().getY(),
                    Math.min(plot.getRightLabelSphereArea().getHeight(), Math.floor(pitchY) * plot.getBLOCK_HEIGHT() + plot.getRightLabelSphereArea().getY()));
        }

        /* if (valueX < plot.getCursorsPlotArea().getMinX()) {
        valueX = plot.getCursorsPlotArea().getMinX();
        }
        if (valueX > plot.getCursorsPlotArea().getMaxX()) {
        valueX = plot.getCursorsPlotArea().getMaxX();
        }*/
        plot.getCursorVertLeft().setValue(valueX);
        /*if (valueY < plot.getCursorsPlotArea().getMinY()) {
        valueY = plot.getCursorsPlotArea().getMinY();
        }
        if (valueY > plot.getCursorsPlotArea().getMaxY()) {
        valueY = plot.getCursorsPlotArea().getMaxY();
        }*/
        plot.getCursorHorizontalDown().setValue(valueY);
        fireChartChangeEvent();
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        ((ChartPanel) this).setDismissDelay(3000);
        ((ChartPanel) this).setReshowDelay(1000);
        return super.getToolTipText(e);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected PropertyFilterPanel generateFilterPanel() {
        return new PropertyFilterPanel(controller.getDataset(NMADataType.COMBINE), NMAPropertyID.MODE, NMAPropertyID.SPHERE_RADIUS, NMAPropertyID.SPHERE_RADIUS_CHANGE,
                NMAPropertyID.SPHERE_OVERLAP, NMAPropertyID.SPHERE_FLUCTUATION, NMAPropertyID.SPHERE_ID);
    }

}
