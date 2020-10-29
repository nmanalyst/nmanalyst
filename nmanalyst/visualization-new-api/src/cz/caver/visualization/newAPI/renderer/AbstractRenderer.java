package cz.caver.visualization.newAPI.renderer;

import cz.caver.visualization.newAPI.gui.RenderArea;
import cz.caver.visualization.newAPI.gui.RenderState;
import cz.caver.visualization.newAPI.editable.EditableClassAdapter;
import cz.caver.visualization.newAPI.editable.variables.EditableBoolean;
import java.awt.Graphics2D;
import java.awt.Insets;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariableEventListener;
import lombok.NonNull;

/**
 * The default implementation of {@link IRenderer} interface that can be used as a base class for all renderers. This
 * class provides implementation for most of the methods. However, the actual painting is left to the subclasses.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractRenderer extends EditableClassAdapter implements IRenderer, IEditableVariableEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The active flag, if {@code true} the renderer is active and will be used to render the data.
     */
    protected EditableBoolean active = new EditableBoolean(true, "Active");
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
