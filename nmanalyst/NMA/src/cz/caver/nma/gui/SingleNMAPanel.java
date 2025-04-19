package cz.caver.nma.gui;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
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
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.Timer;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.plot.Plot;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 *
 * @author Jan Byska
 */
public class SingleNMAPanel extends MatrixPanel<NMADataset, NMAController> {

    private final NMAController nmaController;

    // Custom cursor state management
    private CursorOverlay cursorOverlay;
    private boolean processedInitialLayout = false;

    // For efficient rendering
    private long lastRepaintTime = 0;

    /**
     * Enum representing the possible cursor states
     */
    private enum CursorState {
        NORMAL, // Normal cursor movement
        CLICKED, // Just clicked, freezing input
        RESETTING, // Resetting cursor state
        COOLDOWN     // Brief cooldown period after reset
    }

    // State management
    private CursorState cursorState = CursorState.NORMAL;
    private long stateChangeTime = 0;
    private Point lastMousePosition = new Point();
    private Timer cursorStateTimer = null;
    private static final int RESET_DELAY = 150;      // Longer reset delay
    private static final int COOLDOWN_PERIOD = 100;  // Period after reset where events are throttled

    private static final Log LOG_NMA = new Log(Functions.class);

    public SingleNMAPanel() {
        super(NMADataType.NMA, NMAController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);

        // Setup components after initial layout
        addHierarchyListener(new HierarchyListener() {
            @Override
            public void hierarchyChanged(HierarchyEvent e) {
                if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0
                        && isShowing() && !processedInitialLayout) {
                    setupCursorOverlay();
                    processedInitialLayout = true;
                }
            }
        });
    }

    /**
     * Creates a cursor overlay component that will be added to the panel's
     * parent container
     */
    private void setupCursorOverlay() {
        try {
            // Create overlay panel
            cursorOverlay = new CursorOverlay();
            cursorOverlay.setOpaque(false);

            // Get our parent container
            Container parent = getParent();
            if (parent == null) {
                return;
            }

            // Add the overlay to the same parent, positioned on top of this panel
            parent.add(cursorOverlay);
            parent.setComponentZOrder(cursorOverlay, parent.getComponentZOrder(this));

            // Position overlay to match this panel
            Rectangle bounds = getBounds();
            cursorOverlay.setBounds(bounds);

            // Add component listener to keep overlay sized with this panel
            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    if (cursorOverlay != null) {
                        cursorOverlay.setBounds(getBounds());
                        cursorOverlay.revalidate();
                    }
                }

                @Override
                public void componentMoved(ComponentEvent e) {
                    if (cursorOverlay != null) {
                        cursorOverlay.setBounds(getBounds());
                        cursorOverlay.revalidate();
                    }
                }
            });

            // Disable built-in cursor visualization if possible
            if (getChart() != null && getChart().getPlot() instanceof SingleNMAPlot) {
                SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
                // For JFreeChart: try to set cursors to be invisible or zero-width
                // This will depend on JFreeChart implementation details
            }

            LOG_NMA.info("Successfully created cursor overlay");
        } catch (Exception ex) {
            LOG_NMA.error("Error creating cursor overlay: " + ex.getMessage());
        }
    }

    /**
     * Add a hook for cursor reset on cell selection
     */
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
     * Transparent overlay panel that draws only the cursors
     */
    private class CursorOverlay extends JPanel {

        private boolean cursorVisible = false;
        private Rectangle cursorCell = new Rectangle();
        private long lastRepaintTime = 0;
        private static final long REPAINT_THROTTLE_MS = 30;

        public CursorOverlay() {
            setOpaque(false);
            setLayout(null); // No layout manager needed
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            if (!cursorVisible) {
                return;
            }

            // Draw cursors
            Graphics2D g2d = (Graphics2D) g;
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // Get plot for coordinate calculations
            SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
            if (plot == null) {
                return;
            }

            // Set cursor drawing properties
            g2d.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2d.setColor(Color.BLACK);

            // Get plot area
            Rectangle2D plotArea = plot.getCursorsPlotArea();

            // Draw vertical lines for cell
            g2d.draw(new Line2D.Double(cursorCell.x, plotArea.getY(),
                    cursorCell.x, plotArea.getY() + plotArea.getHeight()));

            g2d.draw(new Line2D.Double(cursorCell.x + cursorCell.width, plotArea.getY(),
                    cursorCell.x + cursorCell.width, plotArea.getY() + plotArea.getHeight()));

            // Draw horizontal lines for cell
            g2d.draw(new Line2D.Double(plotArea.getX(), cursorCell.y,
                    plotArea.getX() + plotArea.getWidth(), cursorCell.y));

            g2d.draw(new Line2D.Double(plotArea.getX(), cursorCell.y + cursorCell.height,
                    plotArea.getX() + plotArea.getWidth(), cursorCell.y + cursorCell.height));
        }

        /**
         * Update cursor position based on screen coordinates
         */
        public void updateCursorFromPoint(double x, double y) {
            SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
            if (plot == null) {
                return;
            }

            // Check if point is in valid chart area
            Rectangle2D rightLabelArea = plot.getRightLabelSphereArea();
            if (rightLabelArea.contains(x, y)) {
                cursorVisible = true;

                // Calculate cell coordinates
                Rectangle2D cursorsPlotArea = plot.getCursorsPlotArea();
                double cellWidth = plot.getBLOCK_WIDTH();
                double cellHeight = plot.getBLOCK_HEIGHT();

                // Calculate X position
                double relativeX = x - cursorsPlotArea.getX();
                int cellX = (int) (Math.floor(relativeX / cellWidth) * cellWidth + cursorsPlotArea.getX());

                // Calculate Y position
                double relativeY = y - cursorsPlotArea.getY();
                int cellY = (int) (Math.floor(relativeY / cellHeight) * cellHeight + cursorsPlotArea.getY());

                // Update cursor cell
                cursorCell.setRect(cellX, cellY, cellWidth, cellHeight);

                // Throttle repaints
                long currentTime = System.currentTimeMillis();
                if (currentTime - lastRepaintTime > REPAINT_THROTTLE_MS) {
                    repaint();
                    lastRepaintTime = currentTime;
                }
            } else {
                // Hide cursors when mouse exits chart area
                if (cursorVisible) {
                    cursorVisible = false;
                    repaint();
                }
            }
        }
    }

    /**
     * Forces a full chart redraw
     */
    public void forceChartRedraw() {
        super.fireChartChangeEvent();
        repaint();
        if (cursorOverlay != null) {
            cursorOverlay.repaint();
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
     * Handle mouse exit by clearing cursors
     */
    @Override
    public void mouseExited(MouseEvent e) {
        super.mouseExited(e);

        // Get plot
        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
        if (plot == null) {
            return;
        }

        // Reset cursor positions
        plot.getCursorVertLeft().setValue(0);
        plot.getCursorHorizontalDown().setValue(0);

        // Repaint to clear cursors
        repaint();
    }

    // Add these fields to track cursor reset state
    private boolean cursorResetInProgress = false;
    private Timer cursorRestorationTimer = null;

    /**
     * State-machine based mouseClicked implementation
     */
    @Override
    public void mouseClicked(MouseEvent event) {
        // Store mouse position
        lastMousePosition.setLocation(event.getPoint());

        // Let standard event processing happen
        super.mouseClicked(event);

        // Process selection - important to preserve
        SingleNMAPlot plot = (SingleNMAPlot) getChart().getPlot();
        int modifiers = event.getModifiers();

        if (plot != null && !plot.getShapes().isEmpty()) {
            plot.getShapes().stream()
                    .filter((shape) -> ((modifiers & shape.getSelectionMask()) == shape.getSelectionMask()
                    && shape.contains(lastMousePosition.x, lastMousePosition.y)))
                    .forEach((AbstractDataItemShape shape) -> {
                        if (shape.getDataItem() instanceof DefaultStringDataItem) {
                            DefaultStringDataItem tempItem = (DefaultStringDataItem) shape.getDataItem();
                            setSphereSelectionFromNmaPanel(tempItem);
                        }
                    });
        }

        // Apply state machine logic
        if (cursorState == CursorState.NORMAL || cursorState == CursorState.COOLDOWN) {
            // Cancel any pending timers
            if (cursorStateTimer != null && cursorStateTimer.isRunning()) {
                cursorStateTimer.stop();
            }

            // Transition to CLICKED state
            cursorState = CursorState.CLICKED;
            stateChangeTime = System.currentTimeMillis();
            updateCursorOverlayVisibility(); // Add this call

            // Clear JFreeChart cursors immediately
            if (plot != null) {
                clearAllJFreeChartCursors(plot);
            }

            // Force immediate repaints to clear artifacts
            repaint();

            // Schedule transition to RESETTING state
            cursorStateTimer = new Timer(RESET_DELAY, e -> {
                // Transition to RESETTING state
                cursorState = CursorState.RESETTING;
                stateChangeTime = System.currentTimeMillis();
                updateCursorOverlayVisibility(); // Add this call

                // Restore cursor overlay
                if (cursorOverlay != null) {
                    cursorOverlay.updateCursorFromPoint(lastMousePosition.x, lastMousePosition.y);
                    cursorOverlay.repaint();
                }

                // Schedule transition to COOLDOWN state
                cursorStateTimer = new Timer(COOLDOWN_PERIOD, e2 -> {
                    cursorState = CursorState.COOLDOWN;
                    stateChangeTime = System.currentTimeMillis();
                    updateCursorOverlayVisibility(); // Add this call

                    // Schedule transition back to NORMAL
                    cursorStateTimer = new Timer(COOLDOWN_PERIOD, e3 -> {
                        cursorState = CursorState.NORMAL;
                        stateChangeTime = System.currentTimeMillis();
                        updateCursorOverlayVisibility(); // Add this call
                    });
                    cursorStateTimer.setRepeats(false);
                    cursorStateTimer.start();
                });
                cursorStateTimer.setRepeats(false);
                cursorStateTimer.start();
            });
            cursorStateTimer.setRepeats(false);
            cursorStateTimer.start();
        }
    }

    /**
     * Helper method to clear all JFreeChart cursors
     */
    private void clearAllJFreeChartCursors(SingleNMAPlot plot) {
        try {
            // Move cursors way off-screen
            plot.getCursorVertLeft().setValue(-9999);
            plot.getCursorHorizontalDown().setValue(-9999);

            // Try to access and clear other cursors if available
            try {
                plot.getCursorVertRight().setValue(-9999);
                plot.getCursorHorizontalUp().setValue(-9999);
            } catch (Exception ex) {
                // Ignore if these methods aren't available
            }
        } catch (Exception ex) {
            LOG_NMA.warn("Error clearing JFreeChart cursors: " + ex.getMessage());
        }
    }

    /**
     * Override to prevent chart redraws during cursor movements
     */
    @Override
    public void fireChartChangeEvent() {
        // Check if this is called from mouse movement methods
        boolean isFromMouse = false;
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
        for (int i = 0; i < Math.min(8, stackTrace.length); i++) {
            String methodName = stackTrace[i].getMethodName();
            if (methodName.contains("mouse") || methodName.contains("Mouse")) {
                isFromMouse = true;
                break;
            }
        }

        if (isFromMouse) {
            // For mouse movements, update cursor overlay but skip chart redraw
            if (cursorOverlay != null) {
                cursorOverlay.repaint();
            }
            return;
        }

        // For all other events, proceed with normal chart change
        super.fireChartChangeEvent();
    }

    /**
     * State-aware mouseMoved implementation
     */
    @Override
    public void mouseMoved(MouseEvent event) {
        // Always track position
        lastMousePosition.setLocation(event.getPoint());

        // Call super for other behavior
        super.mouseMoved(event);

        // Apply state machine logic for cursor updates
        switch (cursorState) {
            case NORMAL:
                // Normal cursor behavior
                if (cursorOverlay != null) {
                    cursorOverlay.updateCursorFromPoint(event.getX(), event.getY());
                    cursorOverlay.repaint();
                }
                break;

            case CLICKED:
                // Block cursor updates when clicked
                break;

            case RESETTING:
                // Block cursor updates during reset
                break;

            case COOLDOWN:
                // Throttled cursor updates during cooldown
                long timeSinceStateChange = System.currentTimeMillis() - stateChangeTime;
                if (timeSinceStateChange > COOLDOWN_PERIOD / 2) {
                    if (cursorOverlay != null) {
                        cursorOverlay.updateCursorFromPoint(event.getX(), event.getY());
                        cursorOverlay.repaint();
                    }
                }
                break;
        }
    }

    /**
     * Update CursorOverlay visibility based on state
     */
    private void updateCursorOverlayVisibility() {
        if (cursorOverlay == null) {
            return;
        }

        cursorOverlay.setVisible(cursorState != CursorState.CLICKED);
        cursorOverlay.repaint();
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
                NMAController.getDefault().getNmaCombinationMapByStruct(nmaController.getSelectedStructure()).entrySet().stream().filter((entry) -> (entry.getKey().getNmaSet().containsAll(myList) && entry.getKey().getNmaSet().size() == myList.size())).map((entry) -> {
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
                                if (NMAController.getDefault().getNmaCombinationMapByStruct(nma.getStructure()) != null
                                        && !NMAController.getDefault().getNmaCombinationMapByStruct(nma.getStructure()).isEmpty()) {
                                    getPopupMenu().add(new JPopupMenu.Separator(), 0);
                                    for (Entry<NMACombination, Double> comb : NMAController.getDefault().getNmaCombinationMapByStruct(nma.getStructure()).entrySet()) {
                                        if (comb.getKey().getNmaSet().contains(nma)) {
                                            MyJMenuItem menuItem = new MyJMenuItem(comb.getKey().getNmaSet().toString());
                                            menuItem.addActionListener(new ActionListener() {
                                                @Override
                                                public void actionPerformed(ActionEvent e) {
                                                    NMAController.getDefault().setActiveCombinationByStruct(nma.getNmas().getNMAResult().getStructure(), comb.getKey(), true, false);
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
