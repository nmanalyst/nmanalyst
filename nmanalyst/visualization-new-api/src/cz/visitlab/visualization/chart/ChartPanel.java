package cz.visitlab.visualization.chart;

import cz.visitlab.visualization.axis.Axis;
import cz.visitlab.visualization.axis.AxisRange;
import cz.visitlab.visualization.axis.AxisType;
import cz.visitlab.visualization.axis.ContinuousAxis;
import cz.visitlab.visualization.data.source.DefaultDataSource;
import cz.visitlab.visualization.data.source.IDataSource;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.DefaultDataView;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.gui.CanvasPanel;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.layout.DefaultCanvasLayout;
import cz.visitlab.visualization.gui.layout.RenderHook;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.renderer.BackgroundRenderer;
import cz.visitlab.visualization.renderer.axis.AxisRenderer;
import java.awt.Color;
import lombok.NonNull;
import cz.visitlab.visualization.gui.layout.ICanvasLayout;
import cz.visitlab.visualization.gui.layout.IRenderHook;
import cz.visitlab.visualization.renderer.IRenderer;
import cz.visitlab.visualization.renderer.TitleRenderer;
import java.util.HashMap;
import java.util.Map;

/**
 * A version of {@link CanvasPanel} that that considers data items to be (X,Y) tuples.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ChartPanel extends CanvasPanel {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The default data view used for the data renderers.
     */
    protected DefaultDataView<IDataItem> view = new DefaultDataView<>(source, IDataItem.class);
    /**
     * The range axes renderers by property.
     */
    protected Map<IPropertyID, AxisRenderer<? extends IDataView<? extends IDataItem>>> rangeRenderers = new HashMap<>();
    /**
     * The domain axes renderers by property.
     */
    protected Map<IPropertyID, AxisRenderer<? extends IDataView<? extends IDataItem>>> domainRenderers = new HashMap<>();
    /**
     * The title renderer.
     */
    protected TitleRenderer titleRenderer = new TitleRenderer();
    /**
     * The grid lines renderer.
     */
    protected GridLinesRenderer gridLinesRenderer = new GridLinesRenderer();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ChartPanel} with a default values. The main purpose of this constructor is to enable
     * drag&drop of the panel using the NetBeans UI editor.
     */
    public ChartPanel() {
        this(new ChartLayout(), "Chart Panel");
    }

    /**
     * Constructs a new {@link ChartPanel} with custom domain, range and colorBy properties that will be used to
     * determine position and coloring for the rendered data items. The constructor is using a {@link ChartLayout}
     * manager.
     *
     * @param layout the layout manager responsible for organization of individual renderers
     * @param name   the name of this canvas that will be depicted in UI
     */
    public ChartPanel(@NonNull ICanvasLayout layout, @NonNull String name) {
        this(new DefaultDataSource<IDataItem>(), layout, name);
    }

    /**
     * Constructs a new {@link ChartPanel} with custom domain, range and colorBy properties that will be used to
     * determine position and coloring for the rendered data items. The constructor enables to also set a custom layout
     * and name for the chart.
     *
     * @param source the data source for this canvas
     * @param layout the layout manager responsible for organization of individual renderers
     * @param name   the name of this canvas that will be depicted in UI
     */
    public ChartPanel(@NonNull IDataSource<IDataItem> source, @NonNull ICanvasLayout layout, @NonNull String name) {
        super(source, layout, name);

        // TODO allow layers
        initiBackRenderers();
        initPrimaryRenderers();
        initFrontRenderers();

        setBackground(Color.white);
    }

//==============================================================================
// Initializers
//==============================================================================
    /**
     * Initializes the background renderers.
     * <p>
     * This method was separated from constructor to allow easy changes of renderers in child classes.
     */
    protected void initiBackRenderers() {
        registerRenderer(new BackgroundRenderer(), RenderHook.DATA_AREA); // the background renderer should be the first
        registerRenderer(gridLinesRenderer, RenderHook.DATA_AREA);
        registerRenderer(titleRenderer, RenderHook.HORIZONTAL_TITLE_AREA);
    }

    /**
     * Initializes the primary renderers.
     * <p>
     * This method was separated from constructor to allow easy changes of renderers in child classes.
     */
    protected void initPrimaryRenderers() {
        //addChartRenderers(SpecialPropertyID.NONE, SpecialPropertyID.NONE);
        //registerRenderer(new BarRenderer(view), RenderHook.DATA_AREA);
    }

    /**
     * Initializes the foreground renderers.
     * <p>
     * This method was separated from constructor to allow easy changes of renderers in child classes.
     */
    protected void initFrontRenderers() {
        registerRenderer(new CursorRenderer(), RenderHook.DATA_AREA);
    }

//==============================================================================
// CanvasPanel
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * Additionally the axis renderers are added to the respective maps for further use.
     */
    @Override
    public void registerRenderer(IRenderer renderer, IRenderHook hook) {

        super.registerRenderer(renderer, hook);
        if (hook == RenderHook.DOMAIN_AXIS_AREA && renderer instanceof AxisRenderer) {
            AxisRenderer<IDataView<IDataItem>> axisRenderer = (AxisRenderer<IDataView<IDataItem>>) renderer;
            domainRenderers.put(axisRenderer.getAxisProperty(), axisRenderer);
        }
        if (hook == RenderHook.RANGE_AXIS_AREA && renderer instanceof AxisRenderer) {
            AxisRenderer<IDataView<IDataItem>> axisRenderer = (AxisRenderer<IDataView<IDataItem>>) renderer;
            rangeRenderers.put(axisRenderer.getAxisProperty(), axisRenderer);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Adds a new set of renderers for specified properties.
     *
     * @param domain  the domain property
     * @param range   the range property
     * @param colorBy the property that will be used to color the data items
     * @param series  the property defining the series
     *
     * @return the created data renderer
     */
    protected XYRenderer addXYRenderer(@NonNull IPropertyID domain, @NonNull IPropertyID range, @NonNull IPropertyID colorBy, @NonNull IPropertyID series) {
        return addXYRenderer(domain, range, colorBy, series, view);
    }

    /**
     * Adds a new set of renderers for specified properties.
     *
     * @param domain  the domain property
     * @param range   the range property
     * @param colorBy the property that will be used to color the data items
     * @param series  the property defining the series
     * @param view    the data view that will be used with the renderer
     *
     * @return the created data renderer
     */
    protected XYRenderer addXYRenderer(@NonNull IPropertyID domain, @NonNull IPropertyID range, @NonNull IPropertyID colorBy, @NonNull IPropertyID series, @NonNull DefaultDataView<? extends IDataItem> view) {
        // Data renderer
        XYRenderer xyRenderer = new XYRenderer(view);
        xyRenderer.getEditableDomainProperty().set(domain);
        xyRenderer.getEditableRangeProperty().set(range);
        xyRenderer.getEditableColorByProperty().set(colorBy);
        xyRenderer.getEditableSeriesProperty().set(series);

        // Creates renderer the domain and range axes.
        createDomainAxisRenderer(domain);
        createRangeAxisRenderer(range);

        // Links the renderers
        registerXYRenderer(xyRenderer);
        return xyRenderer;
    }

    /**
     * Adds a new {@link XYRenderer} and links it with the corresponding axis renderers.
     *
     * @param renderer the renderer to add
     */
    protected void registerXYRenderer(@NonNull XYRenderer renderer) {
        registerRenderer(renderer, RenderHook.DATA_AREA);

        IPropertyID domain = renderer.getEditableDomainProperty().get();
        IPropertyID range = renderer.getEditableRangeProperty().get();

        // Links Renderers
        if (domainRenderers.containsKey(domain)) {
            domainRenderers.get(domain).getEditableAxisProperty().link(renderer.getEditableDomainProperty());
        }
        //domainAxisRender.getEditableColor().link(xyRenderer.getEditableColor()); // we should not link the domain axis

        if (rangeRenderers.containsKey(range)) {
            rangeRenderers.get(range).getEditableAxisProperty().link(renderer.getEditableRangeProperty());
            rangeRenderers.get(range).getEditableColor().link(renderer.getEditableColor());
            rangeRenderers.get(range).getUniformColorFlag().link(renderer.getUniformColorFlag());
        }
    }

    /**
     * Creates a new domain axis for specified property.
     *
     * @param domain the domain property
     */
    protected void createDomainAxisRenderer(@NonNull IPropertyID domain) {
        // Domain axis
        if (!domainRenderers.containsKey(domain)) {
            AxisRenderer<IDataView<IDataItem>> domainAxisRender = new AxisRenderer<>(view, domain, AxisType.HORIZONTAL);
            registerRenderer(domainAxisRender, RenderHook.DOMAIN_AXIS_AREA);
        }
    }

    /**
     * Creates a new range axis for specified property. The axis renderer is created only if there no
     *
     * @param range the domain property
     */
    protected void createRangeAxisRenderer(@NonNull IPropertyID range) {
        // Range axis
        if (!rangeRenderers.containsKey(range)) {
            AxisRenderer<IDataView<IDataItem>> rangeAxisRender = new AxisRenderer<>(view, range, AxisType.VERTICAL);
            registerRenderer(rangeAxisRender, RenderHook.RANGE_AXIS_AREA);
        }
    }

//==============================================================================
// OLD CODE
//==============================================================================
////    /**
////     * Sets a new property defining the domain axis.
////     *
////     * @param property the property to be set
////     */
////    public void setDomainProperty(@NonNull IPropertyID property) {
////        getView().setDomainProperty(property);
////    }
////
////    /**
////     * Sets a new properties defining the range axes.
////     *
////     * @param properties the properties to be set
////     *
////     * @throws IllegalArgumentException if {@code properties} is empty
////     */
////    public void setRangeProperties(@NonNull IPropertyID... properties) {
////        Assert.nonEmpty(properties, "There has to be at least one range property.");
////        //getView().setRangeProperty(properties);
////        ranges.set(properties);
////    }
////    /**
////     * Updates the links between the axis renderers and the data renderers.
////     */
////    protected void linkRenderers() {
////        // link properties
////        for (XYRenderer dataRenderer : layout.getRenderers(RenderHook.DATA_AREA, XYRenderer.class)) {
////            for (AxisRenderer domainAxisRenderer : layout.getRenderers(RenderHook.DOMAIN_AXIS_AREA, AxisRenderer.class)) {
////                domainAxisRenderer.getEditableAxisProperty().link(dataRenderer.getView().getEditableDomainProperty());
////            }
////            for (AxisRenderer rangeAxisRenderer : layout.getRenderers(RenderHook.RANGE_AXIS_AREA, AxisRenderer.class)) {
////                rangeAxisRenderer.getEditableAxisProperty().link(dataRenderer.getView().getEditableRangeProperty());
////            }
////        }
////    }
////    /**
////     * Updates the links between the domainAxisSettings axis renderer and the data renderer.
////     *
////     * @param link if {@code true} the links will be created; if {@code false} the links will be broken
////     */
////    private void updateDomainLinks(boolean link) {
////        if (domainAxisRenderer != null && dataRenderer != null) {
////            if (link) {
////                domainAxisRenderer.getSettings().link(dataRenderer.getDomainAxisSettings());
////                //domainAxisRenderer.getPropertyVariable().link(dataRenderer.getEditableDomainProperty());
////                //domainAxisRenderer.getDiscreteVariable().link(dataRenderer.getEnforceDiscreteDomain());
////            } else {
////                domainAxisRenderer.getSettings().unlink(dataRenderer.getDomainAxisSettings());
////                // domainAxisRenderer.getPropertyVariable().unlink(dataRenderer.getEditableDomainProperty());
////                //domainAxisRenderer.getDiscreteVariable().unlink(dataRenderer.getEnforceDiscreteDomain());
////            }
////        }
////    }
//    /**
//     * Updates the links between the rangeAxisSettings axis renderer and the data renderer.
//     *
//     * @param link if {@code true} the links will be created; if {@code false} the links will be broken
//     */
////    private void updateRangeLinks(boolean link) {
////        if (rangeAxisRenderer != null && dataRenderer != null) {
////            if (link) {
////                rangeAxisRenderer.getSettings().link(dataRenderer.getRangeAxisSettings());
////                //rangeAxisRenderer.getPropertyVariable().link(dataRenderer.getEditableRangeProperty());
////                //rangeAxisRenderer.getDiscreteVariable().link(dataRenderer.getEnforceDiscreteRange());
////            } else {
////                rangeAxisRenderer.getSettings().unlink(dataRenderer.getRangeAxisSettings());
////                //rangeAxisRenderer.getPropertyVariable().unlink(dataRenderer.getEditableRangeProperty());
////                //rangeAxisRenderer.getDiscreteVariable().unlink(dataRenderer.getEnforceDiscreteRange());
////            }
////        }
////    }
//    /**
//     * Sets a new axis renderer that will be used to render a domainAxisSettings axis.
//     *
//     * @param renderer the new renderer to be set
//     */
////    protected void setDomainAxisRenderer(AxisRenderer renderer) {
////        // Removes the previous renderer.
////        if (domainAxisRenderer != null) {
////            removeRenderer(domainAxisRenderer, RenderHook.DOMAIN_AXIS_AREA);
////            updateDomainLinks(false);
////        }
////
////        // Adds a new renderer.
////        domainAxisRenderer = renderer;
////        registerRenderer(renderer, RenderHook.DOMAIN_AXIS_AREA);
////        updateDomainLinks(true);
////    }
//    /**
//     * Sets a new axis renderer that will be used to render a rangeAxisSettings axis.
//     *
//     * @param renderer the new renderer to be set
//     */
////    protected void setRangeAxisRenderer(AxisRenderer renderer) {
////        // Removes the previous renderer.
////        if (rangeAxisRenderer != null) {
////            removeRenderer(rangeAxisRenderer, RenderHook.RANGE_AXIS_AREA);
////            updateRangeLinks(false);
////        }
////
////        rangeAxisRenderer = renderer;
////        registerRenderer(renderer, RenderHook.RANGE_AXIS_AREA);
////        updateRangeLinks(true);
////    }
//    /**
//     * Sets a new renderer that will be used to render the actual data.
//     *
//     * @param renderer the new renderer to be set
//     */
////    protected void registerDataRenderer(XYRenderer renderer) {
////        // Removes the previosu renderer.
////        if (dataRenderer != null) {
////            removeRenderer(dataRenderer, RenderHook.DATA_AREA);
////            updateDomainLinks(false);
////            updateRangeLinks(false);
////        }
////
////        dataRenderer = renderer;
////        registerRenderer(renderer, RenderHook.DATA_AREA);
////        updateDomainLinks(true);
////        updateRangeLinks(true);
////    }
////==============================================================================
//// Getters & Setters
////==============================================================================
//    /**
//     * Sets a new domain axis property.
//     *
//     * @param property the property to be set
//     */
//    public void setDomainProperty(@NonNull IPropertyID property) {
//        for (AxisRenderer axisRenderer : layout.getRenderers(RenderHook.DOMAIN_AXIS_AREA, AxisRenderer.class)) {
//            axisRenderer.setProperty(property);
//        }
//    }
//
//    /**
//     * Sets a new range axis property.
//     *
//     * @param property the property to be set
//     */
//    public void setRangeProperty(@NonNull IPropertyID property) {
//        for (AxisRenderer axisRenderer : layout.getRenderers(RenderHook.RANGE_AXIS_AREA, AxisRenderer.class)) {
//            axisRenderer.setProperty(property);
//        }
//    }
//
//    /**
//     * Sets a new "color by" property for all data renderers.
//     *
//     * @param property the property to be set
//     */
//    public void setColorByProperty(@NonNull IPropertyID property) {
//        for (AbstractDataRenderer<?> renderer : layout.getRenderers(RenderHook.DATA_AREA, AbstractDataRenderer.class)) {
//            renderer.setColorBytProperty(property);
//        }
//    }
//
//    /**
//     * Returns a current domainAxisSettings axis renderer.
//     *
//     * @return the current domainAxisSettings axis renderer
//     */
////    public AxisRenderer getDomainAxisRenderer() {
////        return domainAxisRenderer;
////    }
//    /**
//     * Returns a current rangeAxisSettings axis renderer.
//     *
//     * @return the current rangeAxisSettings axis renderer
//     */
////    public AxisRenderer getRangeAxisRenderer() {
////        return rangeAxisRenderer;
////    }
////    /**
////     * Returns a current source renderer.
////     *
////     * @return the current source renderer
////     */
////    public XYRenderer getDataRenderer() {
////        return dataRenderer;
////    }
////    /**
////     * Sets a new collection of ranges properties.
////     *
////     * @param properties the properties to set
////     *
////     * @throws IllegalArgumentException if the collection of {@code properties} is empty
////     */
////    public void setRangeProperties(@NonNull IPropertyID... properties) {
////        if (properties.length == 0) {
////            throw new IllegalArgumentException("There has to be at least one rangeAxisSettings property specified.");
////        }
////        rangeAxisSettings.set(Arrays.asList(properties));
////    }
//    /**
//     * Sets a new property defining the series axis.
//     *
//     * @param property the property to be set
//     */
//    /*public void setSeriesProperty(@NonNull IPropertyID property) {
//        layout.getRenderers(RenderHook.DATA_AREA, XYRenderer.class
//        ).forEach(r -> {
//            r.setSeriesProperty(property);
//        }
//        );
//    }*/
//    /**
//     * Sets a new property that will be used to determine the color of individual data items.
//     *
//     * @param property the property to be set to be set
//     */
//    /*public void setColorProperty(@NonNull IPropertyID property) {
//        layout.getRenderers(RenderHook.DATA_AREA, XYRenderer.class
//        ).forEach(r -> {
//            r.setColorProperty(property);
//        }
//        );
//    }*/
    @Override
    protected void handleZoom() {
        double startX = viewport.getMinX();
        double startY = viewport.getMinY();
        double endY = viewport.getMaxY();
        double endX = viewport.getMaxX();
        if (layout instanceof ChartLayout) {
            RenderArea area = ((ChartLayout) layout).getHookArea(RenderHook.DATA_AREA);

            //vertical axis
            for (IPropertyID property : rangeRenderers.keySet()) {
                Axis axis = view.getAxis(property, false);
                if (axis instanceof ContinuousAxis) {
                    AxisRange range = ((ContinuousAxis) view.getAxis(property, false)).getRange();

                    double rangeEnd = ((range.getEnd() - range.getStart()) / (area.getMaxY() - area.getMinY())) * (area.getMaxY() - startY) + range.getStart();
                    double rangeStart = ((range.getEnd() - range.getStart()) / (area.getMaxY() - area.getMinY())) * (area.getMaxY() - endY) + range.getStart();

                    ((ContinuousAxis) view.getAxis(property, false)).setCustomAxisRange(rangeStart, rangeEnd);
                }
            }

            //horizontal axis
            for (IPropertyID property : domainRenderers.keySet()) {
                Axis axis = view.getAxis(property, false);
                if (axis instanceof ContinuousAxis) {
                    AxisRange range = ((ContinuousAxis) view.getAxis(property, false)).getRange();

                    double rangeStart = ((range.getEnd() - range.getStart()) / (area.getMaxX() - area.getMinX())) * (startX - area.getMinX()) + range.getStart();
                    double rangeEnd = ((range.getEnd() - range.getStart()) / (area.getMaxX() - area.getMinX())) * (endX - area.getMinX()) + range.getStart();

                    ((ContinuousAxis) view.getAxis(property, false)).setCustomAxisRange(rangeStart, rangeEnd);
                }
            }
        }

    }

    @Override
    protected void onZoomResetmenuItemPressed() {
        for (IPropertyID property : rangeRenderers.keySet()) {
            Axis axis = view.getAxis(property, false);
            if (axis instanceof ContinuousAxis) {
                ((ContinuousAxis) view.getAxis(property, false)).resetRangeToDefault();

            }
        }

        //horizontal axis
        for (IPropertyID property : domainRenderers.keySet()) {
            Axis axis = view.getAxis(property, false);
            if (axis instanceof ContinuousAxis) {
                ((ContinuousAxis) view.getAxis(property, false)).resetRangeToDefault();
            }
        }
        this.repaint();

    }

    @Override
    protected void handlePan() {
        if (layout instanceof DefaultCanvasLayout) {
            RenderArea area = ((DefaultCanvasLayout) layout).getHookArea(RenderHook.DATA_AREA);

            //vertical axis
            for (IPropertyID property : rangeRenderers.keySet()) {
                Axis axis = view.getAxis(property, false);
                if (axis instanceof ContinuousAxis) {
                    AxisRange range = ((ContinuousAxis) view.getAxis(property, false)).getCustomRange();

                    double dragEndValue = ((range.getEnd() - range.getStart()) / (area.getMaxY() - area.getMinY())) * (area.getMaxY() - mouseInteractionEndPoint.getY()) + range.getStart();
                    double dragStartValue = ((range.getEnd() - range.getStart()) / (area.getMaxY() - area.getMinY())) * (area.getMaxY() - mouseInteractionStartPoint.getY()) + range.getStart();
                    double diff = dragEndValue - dragStartValue;

                    ((ContinuousAxis) view.getAxis(property, false)).setPanningAxisRange(range.getStart() - diff, range.getEnd() - diff);
                }
            }

            //horizontal axis
            for (IPropertyID property : domainRenderers.keySet()) {
                if (view.contains(property)) {
                    Axis a = view.getAxis(property, false);
                    if (a instanceof ContinuousAxis) {
                        AxisRange range = ((ContinuousAxis) view.getAxis(property, false)).getCustomRange();

                        double dragStartValue = ((range.getEnd() - range.getStart()) / (area.getMaxX() - area.getMinX())) * (mouseInteractionStartPoint.getX() - area.getMinX()) + range.getStart();
                        double dragEndValue = ((range.getEnd() - range.getStart()) / (area.getMaxX() - area.getMinX())) * (mouseInteractionEndPoint.getX() - area.getMinX()) + range.getStart();
                        double diff = dragEndValue - dragStartValue;

                        ((ContinuousAxis) view.getAxis(property, false)).setPanningAxisRange(range.getStart() - diff, range.getEnd() - diff);
                    }
                }
            }
        }
        this.repaint();
    }

    @Override
    protected void releasePan() {
        if (layout instanceof DefaultCanvasLayout) {
            //RenderArea area = ((DefaultCanvasLayout) layout).getHookArea(RenderHook.DATA_AREA);

            //vertical axis
            for (IPropertyID property : rangeRenderers.keySet()) {
                Axis axis = view.getAxis(property, false);
                if (axis instanceof ContinuousAxis) {
                    AxisRange range = ((ContinuousAxis) view.getAxis(property, false)).getPanningRange();
                    if (range != null) {
                        ((ContinuousAxis) view.getAxis(property, false)).setCustomAxisRange(range.getStart(), range.getEnd());
                    }
                }
            }

            //horizontal axis
            for (IPropertyID property : domainRenderers.keySet()) {
                if (view.contains(property)) {
                    Axis axis = view.getAxis(property, false);
                    if (axis instanceof ContinuousAxis) {
                        AxisRange range = ((ContinuousAxis) view.getAxis(property, false)).getPanningRange();
                        if (range != null) {
                            ((ContinuousAxis) view.getAxis(property, false)).setCustomAxisRange(range.getStart(), range.getEnd());
                        }
                    }
                }
            }
        }
        this.repaint();
    }
}
