package cz.visitlab.visualization.gui;

import com.caversoft.color.Color;
import cz.visitlab.core.events.IGenericEventListener;
import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.data.source.DefaultDataSource;
import cz.visitlab.visualization.data.source.IDataSource;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.IDataView;
import cz.visitlab.visualization.dataview.IDataViewEventListener;
import cz.visitlab.visualization.editable.EditableClassAdapter;
import cz.visitlab.visualization.editable.ui.SettingsDialog;
import java.awt.Graphics;
import javax.swing.JPanel;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import cz.visitlab.visualization.renderer.AbstractRenderer;
import cz.visitlab.visualization.gui.layout.IRenderHook;
import cz.visitlab.visualization.filter.gui.PropertyFilterPanel;
import cz.visitlab.visualization.renderer.IRenderer;
import cz.visitlab.visualization.renderer.shape.AbstractVisualMark;
import cz.visitlab.visualization.renderer.shape.AbstractSelectorShape;
import cz.visitlab.visualization.renderer.shape.ShapeProvider;
import cz.visitlab.visualization.renderer.shape.selectors.SelectorShapeID;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.event.InputEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import lombok.NonNull;
import org.jfree.svg.SVGGraphics2D;
import org.jfree.svg.SVGUtils;
import org.openide.util.Exceptions;
import cz.visitlab.visualization.editable.IEditableEventListener;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.util.Set;
import javax.swing.ToolTipManager;
import org.jfree.text.G2TextMeasurer;
import org.jfree.text.TextBlock;
import org.jfree.text.TextBlockAnchor;
import org.jfree.text.TextUtilities;
import cz.visitlab.visualization.editable.IEditableClass;
import cz.visitlab.visualization.renderer.IDataRenderer;
import java.util.HashSet;
import cz.visitlab.visualization.gui.layout.ICanvasLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import javax.swing.SwingUtilities;

/**
 * A Swing GUI component for displaying a visualization. The final visualization
 * consist of multiple layers each rendered by a specific
 * {@link AbstractRenderer}. The panel is redrawn automatically upon of a
 * notification from any of the renderer.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class CanvasPanel extends JPanel implements IEditableClass, IRendererManager, MouseListener, MouseMotionListener, IEditableEventListener, IDataViewEventListener, ComponentListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The adapter providing implementation of {@link IEditableClass} interface.
     * TODO remove if not necessary in the future.
     */
    protected final EditableClassAdapter editableAdapter;
    /**
     * The linked data source.
     */
    protected final IDataSource<IDataItem> source;
    /**
     * The layout manager responsible for placing the renderers.
     */
    protected ICanvasLayout layout;
    /**
     * The popup menu with various controls.
     */
    private JPopupMenu popup;
    /**
     * The JMenuItem for showing and hiding filters. The reference is needed in
     * order to change its text.
     */
    private JMenuItem filtersJMenuItem;
    /**
     * The instance storing information relevant to the mouse cursor.
     */
    private Cursor cursor = new Cursor();
    /**
     * The mask for mouse events to trigger selection.
     */
    protected final int selectionMask;
    /**
     * The mask for mouse events to trigger zooming.
     */
    protected final int zoomingMask;
    /**
     * The start point of a user-defined selection.
     */
    protected Point2D mouseInteractionStartPoint;
    /**
     * The end point of a user-defined selection.
     */
    protected Point2D mouseInteractionEndPoint;
    /**
     * The current render state.
     */
    protected RenderState state = new RenderState();
    /**
     * The current viewport.
     */
    public RenderArea viewport = new RenderArea(0, 0);
    /**
     * The filter panel.
     */
    protected PropertyFilterPanel filterPanel;
    /**
     * The message to display if no source is available.
     */
    private String noDataMessage = "There are no data items to display, please compute some data first.";
    /**
     * The default dismiss timeout for the tooltip used to restore the original
     * values.
     */
    private final int defaultDismissTimeout = ToolTipManager.sharedInstance().getDismissDelay();
    
    /**
     * True when zooming is performed.
     */
    private boolean isZooming;
    /**
     * True when panning is performed.
     */
    private boolean isPanning;
    /**
     * True when selection is performed.
     */
    private boolean isSelecting;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link CanvasPanel} with a custom layout manager and
     * name.
     *
     * @param layout the layout manager responsible for organization of
     * individual renderers
     * @param name the name of this canvas that will be depicted in UI
     */
    public CanvasPanel(@NonNull ICanvasLayout layout, @NonNull String name) {
        this(new DefaultDataSource<IDataItem>(), layout, name);
    }

    /**
     * Constructs a new {@link CanvasPanel} with a custom layout manager and
     * name for specified data source.
     *
     * @param source the data source for this canvas
     * @param layout the layout manager responsible for organization of
     * individual renderers
     * @param name the name of this canvas that will be depicted in UI
     */
    public CanvasPanel(@NonNull IDataSource<IDataItem> source, @NonNull ICanvasLayout layout, @NonNull String name) {
        this.editableAdapter = new EditableClassAdapter(name);

        this.layout = layout;
        this.source = source;
        source.registerListener(this);

        // For MacOSX we can't use the CTRL key for mouse drags, see:
        // http://developer.apple.com/qa/qa2004/qa1362.html 
        String osName = System.getProperty("os.name").toLowerCase();
        if (osName.startsWith("mac os x")) {
            this.selectionMask = InputEvent.ALT_MASK;
            this.zoomingMask = InputEvent.CTRL_MASK;
        } else {
            this.selectionMask = InputEvent.CTRL_MASK;
            this.zoomingMask = InputEvent.ALT_MASK;
        }

        // Adds mouse listeners.
        addMouseListener(this);
        addMouseMotionListener(this);

        // Adds component listener.
        addComponentListener(this);

        // Creates a popup menu.
        this.popup = this.createPopupMenu(true);

        // Registers this canvas to show and hide a tooltip.
        ToolTipManager.sharedInstance().registerComponent(this);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Generates a new render state that stores information about the rendering
     * process.
     *
     * @return the generated render state
     */
    protected RenderState generateRenderState() {
        return new RenderState();
    }

    /**
     * Determines whether a selector shape can be rendered. The default
     * implementation only checks if a user is currently performing a selection.
     *
     * @return {@code true if the renderer can render selector at this moment}
     */
    protected boolean canRenderSelector() {       
        return (this.mouseInteractionStartPoint != null && this.mouseInteractionEndPoint != null) && (isZooming || isSelecting);
    }

//==============================================================================
// Painting
//==============================================================================
    /**
     * Draws a message that informs the user that there is no data to plot.
     *
     * @param g2 the graphics device.
     * @param area the area within which the plot should be drawn.
     */
    protected void drawNoDataMessage(@NonNull Graphics2D g2, @NonNull Rectangle2D area) {
        Shape savedClip = g2.getClip();
        g2.clip(area);
        String message = this.noDataMessage;

        Font noDataMessageFont = new Font("SansSerif", Font.PLAIN, 12);
        Color noDataMessageColor = Color.DEFAULT_COLOR;

        if (message != null) {
            // TODO: for some reason TextUtilities.createTextBlock starts cycling for small regions
            if (area.getWidth() > 50) {
                g2.setFont(noDataMessageFont);
                g2.setPaint(noDataMessageColor.toColor());
                TextBlock block = TextUtilities.createTextBlock(
                        this.noDataMessage,
                        noDataMessageFont,
                        noDataMessageColor.toColor(),
                        0.9f * (float) area.getWidth(),
                        new G2TextMeasurer(g2));
                block.draw(g2, (float) area.getCenterX(), (float) area.getCenterY(), TextBlockAnchor.CENTER);
            }
        }
        g2.setClip(savedClip);
    }

//==============================================================================
// Menu
//==============================================================================    
    /**
     * Creates a new popup menu.
     *
     * @param save if {@code true} a menu item for saving the chart will be
     * included
     *
     * @return the created popup menu
     */
    protected JPopupMenu createPopupMenu(boolean save) {
        JPopupMenu menu = new JPopupMenu("Menu");

        JMenuItem properties = new JMenuItem("Properties");
        menu.add(properties);
        properties.addActionListener(l -> {
            onPropertiesMenuItemPressed();
        });

        if (save) {
            JMenuItem saveAs = new JMenuItem("Save as..");
            menu.add(saveAs);
            saveAs.addActionListener(l -> {
                onSaveAsMenuItemPressed();
            });
        }

        filtersJMenuItem = new JMenuItem("Show Filers");
        menu.add(filtersJMenuItem);
        filtersJMenuItem.addActionListener(l -> {
            onFilterMenuItemPressed();
        });

        JMenuItem zoomReset = new JMenuItem("Reset zoom");
        menu.add(zoomReset);
        zoomReset.addActionListener(l -> {
            onZoomResetmenuItemPressed();
        });

        return menu;
    }

    /**
     * This method is invoked when a "Properties" menu item is pressed in the
     * popup menu. When invoked the properties dialog will be shown.
     */
    protected void onPropertiesMenuItemPressed() {
        SettingsDialog dialog = new SettingsDialog(JOptionPane.getFrameForComponent(this));

        dialog.addTab(this);
        for (IRenderer renderer : layout.getRenderers()) {
            dialog.addTab(renderer);
        }

        dialog.setVisible(true);
    }

    /**
     * This method is invoked when a "Save as.." menu item is pressed in the
     * popup menu.
     */
    protected void onSaveAsMenuItemPressed() {
        final SaveAsDialog dialog;
        // creates a shallow copy using the current layout
//        CanvasPanel panel = new CanvasPanel(this.layout, "Preview");
//        dialog = new SaveAsDialog(panel, JOptionPane.getFrameForComponent(this), true);
//        dialog.setVisible(true);
    }

    /**
     * This method is invoked when a "Show/Hide Filters" menu item is pressed in
     * the popup menu.
     */
    protected void onFilterMenuItemPressed() {
        if (filterPanel == null) {
            showFilterPanel();
        } else {
            hideFilterPanel();
        }
    }

    /**
     * This method is invoked when a Reset Zoom" menu item is pressed in the
     * popup menu.
     */
    protected abstract void onZoomResetmenuItemPressed();

    /**
     * Exports the visualization to SVG file.
     *
     * @param width the width of the exported image
     * @param height the height of the exported image
     * @param file the file used for the export
     */
    public void exportSVG(int width, int height, @NonNull File file) {
        SVGGraphics2D g2 = new SVGGraphics2D(width, height);

        RenderArea available = new RenderArea(width, height);
        layout.paint(g2, available, generateRenderState(), cursor);

        try {
            SVGUtils.writeToSVG(file, g2.getSVGElement());
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /**
     * Generates and shows a new filter panel.
     */
    private void showFilterPanel() {
        // Removes the previous filter panel.
        hideFilterPanel();

        // Creates a new filter panel.
        filterPanel = generateFilterPanel();
        if (filterPanel != null) {
            // Resets the layout and adds the panel.
            Dimension preferredSize = this.getPreferredSize();
            this.setLayout(new BorderLayout());
            this.add(filterPanel, BorderLayout.EAST);
            this.setPreferredSize(preferredSize);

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
            remove(filterPanel);
            filterPanel.dispose();
            revalidate();
            repaint();
        }
        filterPanel = null;
        filtersJMenuItem.setText("Show Filters");
    }

    /**
     * Creates a new filter panel.
     *
     * @return the new filter panel object
     */
    protected PropertyFilterPanel generateFilterPanel() {
        Set<IDataView<? extends IDataItem>> views = new HashSet<>();
        for (IDataRenderer<?> renderer : layout.getRenderers(IDataRenderer.class)) {
            views.add(renderer.getView());
        }
        return new PropertyFilterPanel(views);
    }

//==============================================================================
// JComponent
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * Draws the visualization onto the canvas panel such that it fills the
     * entire panel.
     *
     * @param g the graphics device for drawing on
     */
    @Override
    public void paintComponent(@NonNull Graphics g) {
        super.paintComponent(g);

        Graphics2D g2d = (Graphics2D) g.create();

        // Determines the render area.
        Dimension size = getSize();
        Insets insets = getInsets();
        RenderArea area = new RenderArea(
                insets.left,
                insets.top,
                size.width - insets.left - insets.right,
                size.height - insets.top - insets.bottom
        );

        // Sets rendering hints.
        RenderingHints rh = new RenderingHints(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHints(rh);

        // Safety check.
        if (source == null || source.isEmpty()) {
            drawNoDataMessage(g2d, area);
            return;
        }

        // Allocates space for the filter panel.
        if (filterPanel != null) {
            area.width -= filterPanel.getWidth();
        }

        // Stores the current transformation.
        AffineTransform originalTransform = g2d.getTransform();

        // Stores the current clip area and sets a new one based on the canvas size.
        Rectangle2D originalClip = g2d.getClipBounds();
        g2d.setClip(area);

        if (viewport == null) {
            viewport = new RenderArea(area);
        }

        state = generateRenderState();
        layout.paint(g2d, area, state, cursor);

        // Renders the selection shape.
        if (canRenderSelector()) {
            AbstractSelectorShape selector = ShapeProvider.getShape(SelectorShapeID.RECTANGLE, mouseInteractionStartPoint, mouseInteractionEndPoint);
            selector.paint(g2d);
        }

        //g2d.setColor(Color.red);
        //g2d.draw(viewport);
        // Restores the original clip area.
        g2d.setClip(originalClip);

        g2d.setTransform(originalTransform);
        g2d.dispose();
    }

//==============================================================================
// IEditableClass & INotificationBroadcaster
//==============================================================================    
    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<IEditableVariable<?>> getExposedVariables() {
        return editableAdapter.getExposedVariables();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return editableAdapter.getName();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void registerListener(@NonNull IGenericEventListener listener) {
        editableAdapter.registerListener(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Deprecated
    @Override
    public void addListener(@NonNull IGenericEventListener listener) {
        editableAdapter.addListener(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeListener(@NonNull IGenericEventListener listener) {
        editableAdapter.removeListener(listener);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<IGenericEventListener> getListeners() {
        return editableAdapter.getListeners();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends IGenericEventListener> Set<T> getSpecificListeners(@NonNull Class<T> clazz) {
        return editableAdapter.getSpecificListeners(clazz);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canBroadcast() {
        return editableAdapter.canBroadcast();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void disableBroadcast() {
        editableAdapter.disableBroadcast();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void restoreBroadcast() {
        editableAdapter.restoreBroadcast();
    }

//==============================================================================
// IRendererManager
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * This method also registers the canvas panel as an event listener to the
     * specified renderer.
     */
    @Override
    public void registerRenderer(@NonNull IRenderer renderer, @NonNull IRenderHook hook) {
        layout.registerRenderer(renderer, hook);

        // IEditableEventListener: to invoke repaint when an editable variable is modified
        renderer.registerListener(this);

        // IDataViewEventListener: to invoke repaint when a view is modified
        if (renderer instanceof IDataRenderer) {
            ((IDataRenderer<?>) renderer).getView().registerListener(this);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method also removes the canvas panel from the event listeners of the
     * specified renderer.
     */
    @Override
    public void removeRenderer(@NonNull IRenderer renderer, @NonNull IRenderHook hook) {
        layout.removeRenderer(renderer, hook);

        // IEditableEventListener: to no longer invoke repaint when an editable variable is modified
        renderer.registerListener(this);

        // IDataViewEventListener: to no longer invoke repaint when a view is modified
        if (renderer instanceof IDataRenderer) {
            ((IDataRenderer<?>) renderer).getView().removeListener(this);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method also removes the canvas panel from the event listeners of the
     * renderers.
     */
    @Override
    public void removeRenderers(@NonNull IRenderHook hook) {
        for (IRenderer renderer : layout.getRenderers(hook)) {
            renderer.removeListener(this);
        }
        layout.removeRenderers(hook);
    }

//==============================================================================
// IRendererListener / IEditableClass
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked this panel will be repainted.
     */
    @Override
    public void onEditableVariablesModified(@NonNull IEditableClass editable, @NonNull Collection<IEditableVariable<?>> variables) {
        repaint();
    }

//==============================================================================
// IDataViewEventListener (reacts to events from both the source and all views)
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked this panel will be repainted.
     */
    @Override
    public void onDataContainerModified(@NonNull IDataContainer<? extends IDataItem> container, @NonNull Collection<? extends IDataItem> added, @NonNull Collection<? extends IDataItem> removed) {
        repaint();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked this panel will be repainted.
     */
    @Override
    public void onDataItemsVisibilityModified(@NonNull IDataView<? extends IDataItem> view, @NonNull Collection<? extends IDataItem> items) {
        repaint();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked this panel will be repainted.
     */
    @Override
    public void onDataItemsSelectionModified(@NonNull IDataView<? extends IDataItem> view, @NonNull Collection<? extends IDataItem> items) {
        repaint();
    }

    /**
     * {@inheritDoc}
     * <p>
     * No reaction at this moment.
     */
    @Override
    public void onFiltersModified(@NonNull IDataView<? extends IDataItem> view) {
        // no repaint needed as changing filters will lead to container change (onDataContainerModified will be called if needed)
    }

//==============================================================================
// MouseListener
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseClicked(MouseEvent event) {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mousePressed(MouseEvent event) {
        //boolean repaint = false; // to avoid rendering if not necessary

        // Handles popup menu.
        if (event.isPopupTrigger()) {
            if (this.popup != null) {
                this.popup.show(event.getComponent(), event.getX(), event.getY());
            }
        }

        // Handles selection & viewpoort manipulation.
        int modifiers = event.getModifiers();
        if (((modifiers & this.selectionMask) == this.selectionMask) || ((modifiers & this.zoomingMask) == this.zoomingMask) || SwingUtilities.isLeftMouseButton(event)) {
            this.mouseInteractionStartPoint = event.getPoint();
            //    repaint = true;
        }

        // if (repaint) {
        //     repaint();
        //}
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseReleased(MouseEvent event) {
        boolean repaint = false; // to avoid rendering if not necessary

        int modifiers = event.getModifiers();

        // Handles popup menu.
        if (event.isPopupTrigger()) {
            if (this.popup != null) {
                this.popup.show(event.getComponent(), event.getX(), event.getY());
            }
        } // Handles viewport manipulation.
        else if (mouseInteractionStartPoint != null && mouseInteractionEndPoint != null) {
            if ((modifiers & this.zoomingMask) == this.zoomingMask) {
                AbstractSelectorShape shape = ShapeProvider.getShape(SelectorShapeID.RECTANGLE, mouseInteractionStartPoint, mouseInteractionEndPoint);
                viewport.setFrame((Rectangle2D) shape.getShape());
                handleZoom();
                isZooming = false;
            } else {
                isPanning = false;
                releasePan();
            }
        }

        if (mouseInteractionStartPoint != null || mouseInteractionEndPoint != null) {
            // Handles selection.
            isSelecting = false;
            repaint = true;
            this.mouseInteractionEndPoint = null;
            this.mouseInteractionStartPoint = null;
        }

        if (repaint) {
            repaint();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseEntered(MouseEvent event) {
        ToolTipManager.sharedInstance().setDismissDelay(60000);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseExited(MouseEvent event) {
        ToolTipManager.sharedInstance().setDismissDelay(defaultDismissTimeout);
    }

//==============================================================================
// MouseMotionListener
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseDragged(MouseEvent event) {
        boolean repaint = false; // to avoid rendering if not necessary
        int modifiers = event.getModifiers();

        // Handles selection and viweport manipulation.
        if (((modifiers & this.selectionMask) == this.selectionMask) || SwingUtilities.isLeftMouseButton(event)) {
            if (this.mouseInteractionStartPoint == null) {
                this.mouseInteractionStartPoint = event.getPoint();
            }

            this.mouseInteractionEndPoint = event.getPoint();
            repaint = true;

            if ((modifiers & this.selectionMask) == this.selectionMask) {
                isSelecting = true;
                if (this.mouseInteractionStartPoint != null && this.mouseInteractionEndPoint != null) {
                    AbstractSelectorShape selector = ShapeProvider.getShape(SelectorShapeID.RECTANGLE, mouseInteractionStartPoint, mouseInteractionEndPoint);
                    //source.disableBroadcast(); // disable notifications to avoid repaiting for every single source item
                    //HashSet<IDataItem> modifiedItems = new HashSet<>();
                    //for (AbstractVisualMark shape : state.marks) {
                    //    if (shape.intersects(selector)) {
//                            if (source.select(shape.getDataItem())) {
//                                modifiedItems.add(shape.getDataItem());
//                  //          }
                    //   } else {
//                            if (source.deselect(shape.getDataItem())) {
//                                modifiedItems.add(shape.getDataItem());
//                            }
                    //    }
                    //}
                    //source.restoreBroadcast(); // reenable notifications
                    //if (!modifiedItems.isEmpty()) {
                    //    repaint = false; // repaint will be invoked from the fired event
                    //source.fireOnDataItemsSelectionModified(source, modifiedItems);
                    //}
                }
            }else if ((modifiers & this.zoomingMask) == this.zoomingMask) {  
                isZooming = true;
            } 
            else if (SwingUtilities.isLeftMouseButton(event) ) {                
                if (this.mouseInteractionStartPoint != null && this.mouseInteractionEndPoint != null) {
                    isPanning = true;
                    handlePan();
                }
            }

        }

        if (repaint) {
            repaint();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The purpose of this method is to primally update the {@link cursor}
     * object.
     */
    @Override
    public void mouseMoved(MouseEvent event) {
        // Updates the mouse position.
        cursor.x = event.getX();
        cursor.y = event.getY();

        // Updates the mark under the cursor.
        cursor.mark = null;
        for (AbstractVisualMark mark : state.marks) {
            if (mark.contains(event.getX(), event.getY())) {
                if (mark != cursor.mark) {
                    cursor.mark = mark;
                    repaint();
                }
                break;
            }
        }

        // Updates tooltip.
        if (cursor.mark != null) {
            setToolTipText(cursor.mark.getDataItem().getToolTipText());
        } else {
            setToolTipText(null);
        }
    }

//==============================================================================
// ComponentListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * There is no action map to this event yet.
     */
    @Override
    public void componentResized(ComponentEvent e) {
        layout.resize();
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action map to this event yet.
     */
    @Override
    public void componentMoved(ComponentEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action map to this event yet.
     */
    @Override
    public void componentShown(ComponentEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action map to this event yet.
     */
    @Override
    public void componentHidden(ComponentEvent e) {
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the data source associated with this canvas.
     *
     * @return the data source
     */
    public IDataSource<IDataItem> getSource() {
        return source;
    }
//
//    /**
//     * Sets a new data source.
//     *
//     * @param source the data source to be set
//     */
//    public void setSource(IDataSource<IDataItem> source) {
//        if (this.source != null) {
//            this.source.removeListener(this);
//        }
//        this.source = source;
//        this.source.registerListener(this);
//
//        initRenderers();
//    }
//    /**
//     * Returns the data handler associated with this canvas.
//     *
//     * @return the data handler
//     */
//    public IDataHandler getDataHandler() {
//        return handler;
//    }
//
//    /**
//     * Sets a new data handler for this canvas.
//     *
//     * @param handler the data handler to be set
//     */
//    public void setDataHandler(IDataHandler handler) {
//        if (this.handler != null) {
//            // this.handler.removeListener(this);
//        }
//        this.handler = handler;
//        //this.handler.registerListener(this);
//
//        initRenderers();
//    }

    /**
     * Returns the instance of the canvas layout.
     *
     * @return the canvas layout
     */
    public ICanvasLayout getCanvasLayout() {
        return layout;
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    // protected abstract void initRenderers();
    /**
     * Handles zooming action.
     */
    protected abstract void handleZoom();
     /**
     * Handles panning action.
     */
    protected abstract void handlePan();
    /**
     * Handles end of panning action.
     */
    protected abstract void releasePan();
}
