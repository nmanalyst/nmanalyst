package cz.visitlab.visualization.renderer;

import com.caversoft.color.Color;
import com.caversoft.log.Log;
import cz.visitlab.visualization.gui.RenderArea;
import cz.visitlab.visualization.gui.RenderState;
import cz.visitlab.visualization.editable.EditableComponentAdapter;
import cz.visitlab.visualization.editable.variables.EditableBoolean;
import cz.visitlab.visualization.editable.variables.EditableColor;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import java.awt.Graphics2D;
import java.awt.Insets;
import cz.visitlab.visualization.editable.variables.IEditableVariableEventListener;
import lombok.NonNull;

/**
 * The default implementation of {@link IRenderer} interface that can be used as a base class for all renderers. This
 * class provides implementation for most of the methods. However, the actual painting is left to the subclasses.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractRenderer extends EditableComponentAdapter implements IRenderer, IEditableVariableEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The default log.
     */
    protected Log log = new Log(getClass().getSimpleName());
    /**
     * The active flag, if {@code true} the renderer is active and will be used to render the data.
     */
    protected EditableBoolean active = new EditableBoolean(true, "Active");
    /**
     * The default color that should be used by this renderer when painting.
     */
    protected final EditableColor color = new EditableColor(Color.BLACK, "Color");
    /**
     * The required insets.
     */
    private Insets insets = new Insets(0, 0, 0, 0);

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractRenderer} with a custom name.
     *
     * @param name the renderer name
     */
    public AbstractRenderer(@NonNull String name) {
        super(name);
        exposeVariable(active);
        exposeVariable(color);
    }

//==============================================================================
// IRenderer
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public void activate() {
        active.set(true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deactivate() {
        active.set(false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isActive() {
        return active.get();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The generic renderer is considered to be ready when it is activated by a user.
     */
    @Override
    public boolean isReady() {
        return isActive();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked it unlinks all variables exposed withing the renderer.
     * <P>
     * TODO: Calling this method could be problematic if a single renderer would be registered with multiple layouts.
     */
    @Override
    public void dispose() {
        for (IEditableVariable<?> variable : getExposedVariables()) {
            variable.unlinkAll();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The default implementation returns an empty area.
     */
    @Override
    public RenderArea getMinimumRequiredArea(Graphics2D g2d, RenderState state) {
        return new RenderArea(0, 0, 0, 0);
    }

//==============================================================================
// Getters & Setters
//============================================================================== 
    /**
     * Returns the editable active flag determining if the renderer should be used or not.
     * <p>
     * The primary use case for this method is to enable changing the value programmatically outside the UI. It also
     * allows linking this variable with other variables from different renderers.
     *
     * @return the editable active flag
     *
     * @see #activate()
     * @see #deactivate()
     */
    public EditableBoolean getEditableActiveFlag() {
        return active;
    }

    /**
     * Returns the editable color variable used by this renderer.
     * <p>
     * The primary use case for this method is to enable changing the value programmatically outside the UI. It also
     * allows linking this variable with other variables from different renderers.
     *
     * @return the editable color variable used by this renderer when painting
     */
    public EditableColor getEditableColor() {
        return color;
    }

    /**
     * {@inheritDoc}
     *
     * @see #setRequiredInsets()
     */
    @Override
    public Insets getRequiredInsets() {
        return insets;
    }

    /**
     * Sets a new required insets.
     *
     * @param insets the insets to be set
     *
     * @see #getRequiredInsets()
     */
    public void setRequiredInsets(Insets insets) {
        this.insets = insets;
    }
}
