package cz.caver.nma.gui;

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
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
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
        
        if (valueX < plot.getCursorsPlotArea().getMinX()) {
            valueX = plot.getCursorsPlotArea().getMinX();
        }
        if (valueX > plot.getCursorsPlotArea().getMaxX()) {
            valueX = plot.getCursorsPlotArea().getMaxX();
        }
        plot.getCursorVertLeft().setValue(valueX);
        if (valueY < plot.getCursorsPlotArea().getMinY()) {
            valueY = plot.getCursorsPlotArea().getMinY();
        }
        if (valueY > plot.getCursorsPlotArea().getMaxY()) {
            valueY = plot.getCursorsPlotArea().getMaxY();
        }
        plot.getCursorHorizontalDown().setValue(valueY);
        fireChartChangeEvent();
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
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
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
                                                    NMAController.getDefault().setActiveCombinationByStruct(nma.getNmas().getNMAResult().getStructure(), comb.getKey());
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
        });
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
            NMADataset nmaDataset = nmaController.getDataset(NMADataType.NMA);
            nmaDataset.registerListener((SingleNMAPlot) getChart().getPlot());
            return new PropertyFilterPanel(nmaDataset, NMAPropertyID.MODE, NMAPropertyID.SPHERE_RADIUS, NMAPropertyID.SPHERE_RADIUS_CHANGE,
                    NMAPropertyID.SPHERE_OVERLAP, NMAPropertyID.SPHERE_FLUCTUATION, NMAPropertyID.SPHERE_ID);
        }
        return null;
    }
    
}
