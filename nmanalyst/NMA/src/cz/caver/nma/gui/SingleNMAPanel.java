package cz.caver.nma.gui;

import cz.caver.nma.Interval;
import cz.caver.nma.Interval2D;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.gui.AbstractVisPlot;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.plot.Plot;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 *
 * @author Jan Byska
 */
public class SingleNMAPanel extends MatrixPanel<NMADataset, NMAController> {

    private final NMAController nmaController;

    public SingleNMAPanel() {
        super(NMADataType.NMA, NMAController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);

        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentHidden(ComponentEvent e) {
            }

            @Override
            public void componentShown(ComponentEvent e) {
            }

            @Override
            public void componentMoved(ComponentEvent e) {
            }

            @Override
            public void componentResized(ComponentEvent e) {
                super.componentResized(e); //To change body of generated methods, choose Tools | Templates.
//                SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
//                nmaController.storeSingleMatrixPlotSize(plot.getBLOCK_HEIGHT(), plot.getBLOCK_WIDTH());
                nmaController.getQuad().cleanse();
            }
        });
    }

    public void setSphereSelectionFromNmaPanel(DefaultStringDataItem tempItem) {
        if (tempItem.isSelected()) {
            nmaController.addActiveSphereId(Double.parseDouble(tempItem.getName()));
        } else if (!tempItem.isSelected()) {
            nmaController.removeActiveSphereId(Double.parseDouble(tempItem.getName()));
        }
        // Why Type COMBINE?
        if (nmaController.getDataset(NMADataType.COMBINE) != null) {
            WindowManager wm = Lookup.getDefault().lookup(WindowManager.class);
            CombineNMATopComponent tc = (CombineNMATopComponent) wm.findTopComponent("CombineNMATopComponent");
            CombineNMAPlot combPlot = (CombineNMAPlot) tc.getCombineNMAPanel1().getChart().getPlot();
            combPlot.getShapes().stream().forEach((AbstractDataItemShape combShape) -> {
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
            nmaController.getDataset(NMADataType.COMBINE).repaintJFreeChart();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Plot generatePlot(IMatrixDataset dataset) {
        MatrixPlot plot = new SingleNMAPlot(dataset);
        //plot.setColorX(Color.BLUE); FIX ME
        return plot;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the shape under the cursorVertLeft will be selected. The
     * decision is based on the selection mask defined inside the data item
     * shape.
     */
    @Override
    public void mouseClicked(MouseEvent event) {
        super.mouseClicked(event);

        // Gets coordinates.
        double mouseX = event.getX();
        double mouseY = event.getY();

        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
        int modifiers = event.getModifiers();

//        NMADataset nmaDataset = nmaController.getDataset(NMADataType.NMA);
        if (!plot.getShapes().isEmpty()) {
//            plot.getDataset().setNotify(false);
            plot.getShapes().stream()
                    .filter((shape) -> ((modifiers & shape.getSelectionMask()) == shape.getSelectionMask() && shape.contains(mouseX, mouseY)))
                    .forEach((AbstractDataItemShape shape) -> {
                        if (shape.getDataItem() instanceof DefaultStringDataItem) {
                            DefaultStringDataItem tempItem = (DefaultStringDataItem) shape.getDataItem();
                            setSphereSelectionFromNmaPanel(tempItem);
                        }
                    });
        }
    }

    @Override
    public void mouseMoved(MouseEvent event) {
        super.mouseMoved(event);

        // Prevents the immediate tooltip display after mouse movement
//        Timer t = new Timer(100, (ActionEvent event) -> {
//            displayToolTip = true;
//        });
//        t.start();
        // Gets coordinates.
        float mouseX = event.getX();
        float mouseY = event.getY();
        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();

        // Moves the active cursorVertLeft.
        double valueX = 0;
        double valueY = 0;
        double valuePlotX = 0;
        double valuePlotY = 0;
        if (plot.getRightLabelSphereArea().contains(mouseX, mouseY)) {
            valuePlotX = plot.getDomainAxis().java2DToValue(mouseX, plot.getCursorsPlotArea(), RectangleEdge.TOP);
            valuePlotY = plot.getDomainAxis().java2DToValue(mouseY, plot.getCursorsPlotArea(), RectangleEdge.TOP);

            Double pitchX = (mouseX - plot.getCursorsPlotArea().getX()) / plot.getBLOCK_WIDTH();
            valueX = Math.floor(pitchX) * plot.getBLOCK_WIDTH() + plot.getAreaOffsetX();
            Double pitchY = (mouseY - plot.getCursorsPlotArea().getY()) / plot.getBLOCK_HEIGHT();
            valueY = Math.max(plot.getRightLabelSphereArea().getY(),
                    Math.min(plot.getRightLabelSphereArea().getHeight(), Math.floor(pitchY) * plot.getBLOCK_HEIGHT() + plot.getRightLabelSphereArea().getY()));
        }
        plot.getCursorVertLeft().setValue(valueX);
        plot.getCursorHorizontalDown().setValue(valueY);
        fireChartChangeEvent();

        // ####################### Try 1, real time search #####################
//        int modifiers = event.getModifiers();
//        NMADataset nmaDataset = nmaController.getDataset(NMADataType.NMA);
//        plot.getDataset().setNotify(false);
//        plot.getShapes().stream()
//                //.filter((shape) -> ((modifiers & shape.getSelectionMask()) == shape.getSelectionMask() && shape.contains(mouseX, mouseY)))
//                .filter((shape) -> ((shape.getSelectionMask() == shape.getSelectionMask()) && shape.contains(mouseX, mouseY)))
//                .forEach((shape) -> {
//                    // Possible to also use nmaDataset?
//                    nmaController.setHighlightedNMA(nmaController.getNMAbyNameByStruct(
//                            shape.getDataItem().getPropertyValue(NMAPropertyID.MODE).stringValue()));
//                    nmaController.setHighlightedSphereId(shape.getDataItem().getPropertyValue(NMAPropertyID.SPHERE_ID).doubleValue());
//                });
        // ####################### Try 3, shape QuadTree #######################
        if (plot.getDataset() != null) {
            plot.getDataset().setNotify(false);
            int x = (int) mouseX;
            int y = (int) mouseY;
            int heigth = this.getHeight();
//            int shapeY = heigth / nmaController.getActiveTunnel().getTunnelSnapshotById(0).getSphereCount();
            int width = this.getWidth();
//            int shapeX = width / nmaController.getActiveModeTrajectory().getModeRange() - 6;
//            Integer xmin = Math.max(x - (shapeX / 2), -(x - (shapeX / 2)));
//            Integer ymin = Math.max(y - (shapeY / 2), -(y - (shapeY / 2)));
            int topAxisSize = (int) Math.round(plot.TOP_AXIS_SIZE) + 2 * 5;
            int leftAxisSize = (int) Math.round(plot.LEFT_AXIS_SIZE) - 5;
            Integer xmin = 0;
            Integer ymin = 0;
            Integer xmax = 0;
            Integer ymax = 0;
            if (y <= topAxisSize) {
                xmin = x - (leftAxisSize / 2);
                ymin = y - (topAxisSize / 2);
                xmax = x + (leftAxisSize / 2);
                ymax = y + (topAxisSize / 2);
            } else {
                int shapeX = (int) Math.round(plot.getBLOCK_WIDTH());
                int shapeY = (int) Math.round(plot.getBLOCK_HEIGHT());
                xmin = x - (shapeX / 2);
                ymin = y - (shapeY / 2);
                xmax = x + (shapeX / 2);
                ymax = y + (shapeY / 2);
            }
            Interval<Integer> intX = new Interval<Integer>(xmin, xmax);
            Interval<Integer> intY = new Interval<Integer>(ymin, ymax);
            Interval2D<Integer> rect = new Interval2D<Integer>(intX, intY);

            nmaController.getQuad().query2D(rect);
            if (!nmaController.getShapeList().isEmpty()) {
                AbstractDataItemShape sh = nmaController.getShapeList().get(0);
//                if (sh.getDataItem() instanceof SimpleDataItemNMAShape) {
                if (!(sh.getDataItem() instanceof DefaultStringDataItem)
                        //&& sh.getDataItem().getCategoricalProperties().contains(PropertyController_OLD.getDefault().getCategoricalProperty(NMAPropertyID.MODE))) {
                        && sh.getDataItem().getQuantitativeProperties().contains(PropertyController_OLD.getDefault().getQuantitativeProperty(NMAPropertyID.MODE))) {
                    nmaController.setHighlightedNMA(nmaController.getNMAbyNameByStruct(nmaController.getSelectedStructure(),
                            sh.getDataItem().getPropertyValue(NMAPropertyID.MODE).stringValue()));
                    nmaController.setHighlightedSphereId(sh.getDataItem().getPropertyValue(NMAPropertyID.SPHERE_ID).doubleValue());
                } else if (sh.getDataItem() instanceof DefaultStringDataItem) {
                    DefaultStringDataItem tempItem = (DefaultStringDataItem) sh.getDataItem();
                    nmaController.setHighlightedSphereId(Double.parseDouble(tempItem.getName()));
                } else if (sh.getDataItem() instanceof NMA) {
                    NMA tempItem = (NMA) sh.getDataItem();
                    nmaController.setHighlightedNMA(tempItem);
                }
            }
            plot.getDataset().setNotify(true);
            fireChartChangeEvent();
        }
    }

    private class MyJMenuItem extends JMenuItem {

        public MyJMenuItem(String text) {
            super(text);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            Graphics2D g2d = (Graphics2D) g;

            if (!NMAController.getDefault().getNmaCombinationMapByStruct(nmaController.getSelectedStructure()).isEmpty()) {
                String s1 = this.getText();
                String replace = s1.replace("[", "");
                String replace1 = replace.replace("]", "");
                List<NMA> myList = new ArrayList<>(Arrays.asList(Arrays.stream(replace1.split(","))
                        .map(String::trim).toArray(String[]::new))).stream()
                        .map(x -> NMA.getModeByNameByStruct(nmaController.getSelectedStructure(), x)).collect(Collectors.toList());
                NMAController.getDefault().getNmaCombinationMapByStruct(nmaController.getSelectedStructure()).entrySet().stream().filter((entry) -> (entry.getKey().getNmalist().containsAll(myList) && entry.getKey().getNmalist().size() == myList.size())).map((entry) -> {
                    g2d.setPaint(entry.getKey().getColor());
                    return entry;
                }).map((_item) -> {
                    g2d.drawRect(10, 10, 10, 10);
                    return _item;
                }).forEachOrdered((_item) -> {
                    g2d.fillRect(10, 10, 10, 10);
                });
            }
        }
    }

    @Override
    protected void updateDataSpecificMenuItems(double x, double y) {
        super.updateDataSpecificMenuItems(x, y);

        if (getChart().getPlot() instanceof AbstractVisPlot) {
            AbstractVisPlot<IDataset<IDataItem_OLD>> plot = (AbstractVisPlot<IDataset<IDataItem_OLD>>) getChart().getPlot();
            for (final AbstractDataItemShape shape : plot.getShapes()) {
                if (shape.contains(x, y)) {
                    if (shape.getDataItem() instanceof NMA) {
                        dataSpecificMenuItems = new ArrayList<>();
                        NMA nma = (NMA) shape.getDataItem();
                        if (!NMAController.getDefault().getNmaCombinationMapByStruct(nma.getStructure()).isEmpty()) {
                            getPopupMenu().add(new JPopupMenu.Separator(), 0);
                            for (Entry<NMACombination, Double> comb : NMAController.getDefault().getNmaCombinationMapByStruct(nma.getStructure()).entrySet()) {
                                if (comb.getKey().getNmalist().contains(nma)) {
                                    MyJMenuItem menuItem = new MyJMenuItem(comb.getKey().getNmalist().toString());
                                    menuItem.addActionListener(new ActionListener() {
                                        @Override
                                        public void actionPerformed(ActionEvent e) {
                                            NMAController.getDefault().setActiveCombination(nma.getNmas().getNMAResult().getStructure(), comb.getKey());
                                            NMAController.getDefault().computeCompositionChart_Auto(nma.getNmas().getNMAResult().getStructure());
                                        }
                                    });
                                    dataSpecificMenuItems.add(menuItem);
                                    getPopupMenu().add(menuItem, 0);
                                }
                            }
                        }
                        break;
                    }
                }
            }
        } else {
            // JFreeChart not supported yet
        }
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
        if (controller.getDataset(NMADataType.NMA) != null) {
            return new PropertyFilterPanel(controller.getDataset(NMADataType.NMA), NMAPropertyID.MODE, NMAPropertyID.SPHERE_RADIUS, NMAPropertyID.SPHERE_RADIUS_CHANGE,
                    NMAPropertyID.SPHERE_OVERLAP, NMAPropertyID.SPHERE_FLUCTUATION, NMAPropertyID.SPHERE_ID);
        }
        return null;
    }

}
