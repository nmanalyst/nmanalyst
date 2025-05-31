package cz.caver.visualization.gui;

import cz.caver.visualization.controllers.AbstractVisController;
import cz.caver.visualization.controllers.VisualizationEventListener;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BoxLayout;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.border.LineBorder;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.ChartRenderingInfo;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.event.ChartChangeEvent;
import org.jfree.chart.plot.Plot;
import org.jfree.chart.plot.XYPlot;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Lookup;
import cz.caver.visualization.dataitem.DatasetDataItem;
import java.util.ArrayList;
import cz.caver.visualization.IDataType;
import javax.swing.JPopupMenu.Separator;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.core.assertion.Assert;

/**
 * The abstract base class for all panels that can be used to render a
 * visualization. The actual rendering is delegated to an
 * {@link AbstractVisPlot} class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of corresponding dataset
 * @param <C> the type of controller that handles data
 */
public abstract class AbstractVisPanel<T extends IDataset<? extends IDataItem_OLD>, C extends AbstractVisController>
        extends ChartPanel implements VisualizationEventListener {

    /**
     * Clear selection action command.
     */
    public static final String CLEAR_SELECTION_COMMAND = "CLEAR_SELECTION";
    /**
     * Show filters action command.
     */
    public static final String SHOW_FILTERS = "SHOW_FILTERS";
    /**
     * The controller responsible for handling data.
     */
    protected C controller;
    /**
     * The type of visualization rendered by this panel.
     */
    protected final IDataType dataType;
    /**
     * The start point of a user-defined selection.
     */
    protected Point2D selectionStartPoint;
    /**
     * The end point of a user-defined selection.
     */
    protected Point2D selectionEndPoint;
    /**
     * The mask for mouse events to trigger selection.
     */
    protected final int selectionMask;
    /**
     * The filter panel.
     */
    protected PropertyFilterPanel filterPanel;
    /**
     * The JMenuItem for showing and hiding filters. The reference is needed in
     * order to change its text.
     */
    private JMenuItem filtersJMenuItem;

    /**
     * The list of data specific pop up menu items.
     */
    protected ArrayList<JMenuItem> dataSpecificMenuItems;

    /**
     * The flag determining whether the panel can return tool tip text, used to
     * suppress the tool tips when moving the mouse.
     */
    //private boolean displayToolTip = false;
    protected boolean useShapeStreamingForSelection = true; // Default

    /**
     * Constructs a new visualization panel with default values and initialize a
     * corresponding controller from a specified class.
     *
     * @param dataType TODO JavaDoc or remove
     * @param controllerClass the class of a corresponding controller
     */
    public AbstractVisPanel(IDataType dataType, Class<? extends C> controllerClass) {
        this(null, dataType, controllerClass); // TODO: there should be a better way then passing null
    }

    /**
     * Constructs a new visualization panel with default values and initialize a
     * corresponding controller from a specified class.
     *
     * @param chart the corresponding JFreeChart instance
     * @param dataType TODO JavaDoc or remove
     * @param controllerClass the class of a corresponding controller
     */
    public AbstractVisPanel(JFreeChart chart, IDataType dataType, Class<? extends C> controllerClass) {
        super(chart, true, true, false, false, true);
        this.dataType = dataType;

        // for MacOSX we can't use the CTRL key for mouse drags, see:
        // http://developer.apple.com/qa/qa2004/qa1362.html 
        String osName = System.getProperty("os.name").toLowerCase();
        if (osName.startsWith("mac os x")) {
            this.selectionMask = InputEvent.ALT_MASK;
        } else {
            this.selectionMask = InputEvent.CTRL_MASK;
        }
        this.panMask = InputEvent.SHIFT_MASK;

        // Initlializes the controller.
        controller = (C) Lookup.getDefault().lookup(Assert.nonNullArgument(controllerClass, "controllerClass"));
        if (controller == null) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, "The controller initialization failed. Check whether the controller supporsts Lookup API or whether there isn't a problem in the default constuctor of this controller!");
        } else {
            controller.registerListener(this);
            setChart(generateChart((T) controller.getDataset(dataType)));
        }
        createOptionalPopUpMenu();

        // Ensures the correct proportions up to the minimum and maximum drawing size.
        setMinimumDrawWidth(1);
        setMinimumDrawHeight(1);
        setMaximumDrawWidth(3000);
        setMaximumDrawHeight(3000);

        // Overrides the tooltip settings.
        setInitialDelay(1000);
        setDismissDelay(10000);
        setReshowDelay(1000);

    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IDataType getDataType() {
        return dataType;
    }

    /**
     * Adds a new filter panel based on the current dataset.
     */
    private void showFilterPanel() {
        // Removes the previous filter panel.
        hideFilterPanel();

        // Creates a new filter panel.
        filterPanel = generateFilterPanel();
        if (filterPanel != null) {
            // Resets the layout and creates a new filter panel.
            this.setLayout(new FlowLayout(FlowLayout.RIGHT));
            // Sets the correct loaction for the filter panel component.
            filterPanel.setSize(PropertyFilterPanel.WIDTH, getHeight());
            filterPanel.setLocation(getWidth() - filterPanel.getWidth(), 0);
            this.add(filterPanel);
            // Change UI text.
            filtersJMenuItem.setText("Hide Filters");
            revalidate();
            repaint();
        }
    }

    /**
     * Hides (removes) the filter panel.
     */
    protected void hideFilterPanel() {
        if (filterPanel != null) {
            this.remove(filterPanel);
            revalidate();
            repaint();
        }
        filterPanel = null;
        filtersJMenuItem.setText("Show Filters");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void paintComponent(Graphics g) {
        if (filterPanel != null) {
            // Ensures the correct layout - not sure if this is a wise solution but it works.
            this.setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
            // Sets the correct loaction for the filter panel component.
            filterPanel.setSize(PropertyFilterPanel.WIDTH, getHeight());
            filterPanel.setLocation(getWidth() - filterPanel.getWidth(), 0);
            filterPanel.setBorder(new LineBorder((java.awt.Color) getChart().getPlot().getOutlinePaint()));

        }
        super.paintComponent(g);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getToolTipText(MouseEvent e) {
        String toolTipText = super.getToolTipText(e);
        if (getChart().getPlot() instanceof AbstractVisPlot) {
            AbstractVisPlot<IDataset<IDataItem_OLD>> plot = (AbstractVisPlot<IDataset<IDataItem_OLD>>) getChart().getPlot();
            if (plot.getToolTipText() != null) {
                if (!plot.getToolTipText().equals(toolTipText)) {
                    if (toolTipText != null) {
                        toolTipText += "<HR>";
                        toolTipText += plot.getToolTipText();
                    } else {
                        toolTipText = plot.getToolTipText();
                    }

                }
            }
        }

        // Removes possible HTML tags.
        if (toolTipText != null) {
            toolTipText = toolTipText.replace("<HTML>", "");
            toolTipText = toolTipText.replace("</HTML>", "");
        }
        return "<HTML>" + toolTipText + "</HTML>";
    }

    /**
     * If a filter panel is not {@code null}, it allocates the required space on
     * the right side; otherwise just the insets obtained from
     * {@code super.getInsets()} are returned.
     *
     * @return the value of the insets property
     */
    @Override
    public Insets getInsets() {
        Insets insets = super.getInsets();
        if (filterPanel != null) {
            insets.set(insets.top, insets.left, insets.bottom, insets.right + filterPanel.getWidth());
        }
        return insets;
    }

    /**
     * Defines sorting properties for this panel.
     *
     * @return a map of sorting properties and corresponding datasets that will
     * be controlled
     * <p>
     * TODO: Handle this more elegantly using some register method and
     * automatically update the datasets.
     */
    public Map<GenericProperty, List<IDataset<IDataItem_OLD>>> getSortingProperties() {
        return Collections.EMPTY_MAP;
    }

    /**
     * Adds an optional menu items into the JFreeChart popup menu.
     */
    protected void createOptionalPopUpMenu() {
        // Creates a menu item for reseting the selections.
        JMenuItem clearSelection = new JMenuItem("Clear Selection & Filters");
        clearSelection.setActionCommand(CLEAR_SELECTION_COMMAND);
        clearSelection.addActionListener(this);

        filtersJMenuItem = new JMenuItem("Show Filters");
        filtersJMenuItem.setActionCommand(SHOW_FILTERS);
        filtersJMenuItem.addActionListener(this);

        this.getPopupMenu().add(new JPopupMenu.Separator());
        this.getPopupMenu().add(clearSelection);
        this.getPopupMenu().add(filtersJMenuItem);
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method handles additional action events generated by the additional
     * popup menu items specified in this class.
     */
    @Override
    public void actionPerformed(ActionEvent event) {
        super.actionPerformed(event);

        if (getChart().getPlot() instanceof AbstractVisPlot) {
            AbstractVisPlot<IDataset<IDataItem_OLD>> abstractVisPlot = (AbstractVisPlot<IDataset<IDataItem_OLD>>) getChart().getPlot();

            if (event.getActionCommand().equals(CLEAR_SELECTION_COMMAND)) {
                if (abstractVisPlot.getDataset() != null) {
                    // Updates the visibility and selected flags.
                    // TODO possibly fires twice the dataset 
                    abstractVisPlot.getDataset().showDataItems();
                    if (abstractVisPlot.getDataset() instanceof DatasetDataItem) {
                        ((DatasetDataItem) abstractVisPlot.getDataset()).deselectAllDataItemsRecursively();
                    }
                }
                if (filterPanel != null) {
                    filterPanel.resetFilters();
                }
            }
            if (event.getActionCommand().equals(SHOW_FILTERS)) {
                if (filterPanel == null) {
                    showFilterPanel();
                } else {
                    hideFilterPanel();
                }
            }
        }
    }

    /**
     * Creates a chart for a dataset.
     * <p>
     * The default implementation creates the most simple {@link JFreeChart}
     * using {@link #generatePlot(AbstractVisDataset)} method.
     *
     * @param dataset the dataset to be visualized; it can be {@code null}
     * @return the generated chart
     */
    protected JFreeChart generateChart(final T dataset) {
        return new JFreeChart(generatePlot(dataset));
    }

    /**
     * Creates a plot for a dataset.
     *
     * @param dataset the dataset to be visualized; it can be {@code null}
     * @return the generated chart
     */
    protected abstract Plot generatePlot(final T dataset);

    /**
     * Creates a new filter panel.
     * <p>
     * The default implementation uses the current dataset.
     *
     * @return the new filter panel object or {@code null}
     */
    protected PropertyFilterPanel generateFilterPanel() {
        IDataset<IDataItem_OLD> dataset = controller.getDataset(dataType);
        if (dataset != null) {
            return new PropertyFilterPanel(dataset, dataset.getDataItemsProperties());
        } else {
            return null;
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding plot will be updated with the new dataset
     * and repainted. Also the filter panel will be updated using the new
     * dataset.
     *
     * @param dataset {@inheritDoc}
     */
    @Override
    public void onDatasetReplaced(IDataType dataType, IDataset<? extends IDataItem_OLD> dataset) {
        if (dataType.equals(this.dataType)) {
            hideFilterPanel();

            if (getChart().getPlot() instanceof AbstractVisPlot) {
                AbstractVisPlot<IDataset<? extends IDataItem_OLD>> notBoringPlot = (AbstractVisPlot<IDataset<? extends IDataItem_OLD>>) getChart().getPlot();
                notBoringPlot.setDataset(dataset);
            } else {
                // Boring JFreeChart plots need to be recreated from scratch :(
                setChart(generateChart((T) controller.getDataset(dataType)));
            }
        }
    }

    /**
     * When invoked the method will simply call
     * {@link #chartChanged(ChartChangeEvent)} with new {@link ChartChangeEvent}
     * object.
     */
    protected void fireChartChangeEvent() {
        chartChanged(new ChartChangeEvent(this));
    }

    //////////////// MouseListener Interface Implementation ////////////////
    @Override
    public void mouseMoved(MouseEvent e) {
        super.mouseMoved(e);

        // Prevents the immediate tooltip display after mouse movement
        //displayToolTip = true;
        //Timer t = new Timer(100, (ActionEvent event) -> {
        //    displayToolTip = true;
        //});
        //t.start();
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

        int modifiers = event.getModifiers();
        if (useShapeStreamingForSelection && getChart().getPlot() instanceof AbstractVisPlot) {
            AbstractVisPlot<IDataset<IDataItem_OLD>> plot = (AbstractVisPlot<IDataset<IDataItem_OLD>>) getChart().getPlot();
            plot.getShapes().stream()
                    .filter((shape) -> ((modifiers & shape.getSelectionMask()) == shape.getSelectionMask() && shape.contains(mouseX, mouseY)))
                    .forEach((shape) -> {
                        shape.getDataItem().toggleSelect();
                    });
        } else {
            // JFreeChart plot usually handle the selection in different way.
        }
    }

    /**
     * Updates the data specific popup menu items.
     */
    protected void updateDataSpecificMenuItems(double x, double y) {
        if (dataSpecificMenuItems != null) {
            dataSpecificMenuItems.forEach((menuItem) -> {
                getPopupMenu().remove(menuItem);
            });
        }
        if (getPopupMenu().getComponent(0) instanceof Separator) {
            getPopupMenu().remove(0);
        }
        getPopupMenu().revalidate();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the start point of a selection shape will be set.
     */
    @Override
    public void mousePressed(MouseEvent event) {
        // Gets coordinates.
        double mouseX = event.getX();
        double mouseY = event.getY();

        if (event.isPopupTrigger()) {
            updateDataSpecificMenuItems(mouseX, mouseY);
        }

        super.mousePressed(event);
        int modifiers = event.getModifiers();
        if ((modifiers & this.selectionMask) == this.selectionMask) {
            this.selectionStartPoint = event.getPoint();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the end point of a selection will be set and the selection
     * shape will be updated.
     */
    @Override
    public void mouseDragged(MouseEvent event) {
        super.mouseDragged(event);

        int modifiers = event.getModifiers();
        if ((modifiers & this.selectionMask) == this.selectionMask) {
            this.selectionEndPoint = event.getPoint();
            if (this.selectionStartPoint != null && this.selectionEndPoint != null) {
                if (getChart().getPlot() instanceof AbstractVisPlot) {
                    AbstractSelectionShape<? extends Shape> selectionShape;
                    AbstractVisPlot<IDataset<IDataItem_OLD>> plot = (AbstractVisPlot<IDataset<IDataItem_OLD>>) getChart().getPlot();
                    if (plot.getDataset() != null && !plot.getDataset().isEmpty()) {
                        // Suppresses notifications on the dataset.
                        plot.getDataset().disableBroadcast();
                        selectionShape = generateSelectionShape(this.selectionStartPoint, this.selectionEndPoint);

                        ArrayList<IDataItem_OLD> modified = new ArrayList<>();
                        if (selectionShape != null) {
                            for (AbstractDataItemShape shape : plot.getShapes()) {
                                if (shape.getDataItem().setSelection(shape.intersects(selectionShape))) {
                                    modified.add(shape.getDataItem());
                                }
                            }
                        }

                        // Allows notifications on the dataset and fires manually the dataset items modified event.
                        plot.getDataset().restoreBroadcast();
                        plot.getDataset().fireDatasetItemsSelectionModifiedEvent(modified);

                    }
                    setSelectionShapeToPlot(generateSelectionShape(this.selectionStartPoint, this.selectionEndPoint));
                }
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the selection shape will be deleted and all shapes
     * intersecting it will be selected.
     */
    @Override
    public void mouseReleased(MouseEvent event) {
        double mouseX = event.getX();
        double mouseY = event.getY();

        if (event.isPopupTrigger()) {
            updateDataSpecificMenuItems(mouseX, mouseY);
        }

        super.mouseReleased(event);

        this.selectionEndPoint = null;
        this.selectionStartPoint = null;
        setSelectionShapeToPlot(null);
    }

    //////////////// End of MouseListener Interface Implementation ////////////////
    /**
     * Invoked when a selection is changed.
     */
    //protected void onSelectionChanged() {
    //}
    /**
     * Returns am instance of a selection shape based on given start and end
     * points.
     * <p>
     * The default implementation simply return {@code null} indicating that
     * this plot does not support selections.
     *
     * @param selectionStartPoint the start point for the selection shape
     * @param selectionEndPoint the end point for the selection shape
     * @return the selection shape
     */
    public AbstractSelectionShape<? extends Shape> generateSelectionShape(Point2D selectionStartPoint, Point2D selectionEndPoint) {
        return null;
    }

    /**
     * Sets a given selection shape to the plot for drawing.
     *
     * @param selectionShape the selection shape
     */
    protected void setSelectionShapeToPlot(AbstractSelectionShape<? extends Shape> selectionShape) {
        if (getChart().getPlot() instanceof AbstractVisPlot) {
            AbstractVisPlot<IDataset<IDataItem_OLD>> plot = (AbstractVisPlot<IDataset<IDataItem_OLD>>) getChart().getPlot();
            plot.setSelectionShape(selectionShape);
        }
    }

    /**
     * Computes a point in this chart based on a given mouse position.
     * <p>
     * Note that currently a plot displayed by this chart has to be an instance
     * of {@link XYPlot} otherwise {@code null} will be returned.
     *
     * @param x the integer indicating horizontal position of a mouse relative
     * to the component
     * @param y the integer indicating horizontal position of a mouse relative
     * to the component
     * @return the corresponding point in this chart or {@code null} if the
     * unsupported plot is used
     */
    public Point2D.Float getPointInXYPlot(int x, int y) {
        if (!(getChart().getPlot() instanceof XYPlot)) {
            return null;
        }

        Insets insets = getInsets();
        int mouseX = (x - insets.left);
        int mouseY = (y - insets.top);

        Point2D p = this.translateScreenToJava2D(new Point(mouseX, mouseY));
        XYPlot plot = (XYPlot) getChart().getPlot();
        ChartRenderingInfo info = this.getChartRenderingInfo();
        Rectangle2D dataArea = info.getPlotInfo().getDataArea();

        ValueAxis domainAxis = plot.getDomainAxis();
        RectangleEdge domainAxisEdge = plot.getDomainAxisEdge();
        ValueAxis rangeAxis = plot.getRangeAxis();
        RectangleEdge rangeAxisEdge = plot.getRangeAxisEdge();

        float chartX = (float) domainAxis.java2DToValue(p.getX(), dataArea, domainAxisEdge);
        float chartY = (float) rangeAxis.java2DToValue(p.getY(), dataArea, rangeAxisEdge);
        return new Point2D.Float(chartX, chartY);
    }
}
