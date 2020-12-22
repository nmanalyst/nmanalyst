package cz.visitlab.gui;

import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.visitlab.core.assertion.Assert;
import java.awt.event.ActionEvent;
import javax.swing.Action;
import lombok.NonNull;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

/**
 * The abstract class that can be used to create a user-defined toggle action that can turn on and off any rendering
 * strategy.
 * <p>
 * Note that a proper annotations have to be still defined in the extending class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractViewAction extends BooleanStateAction {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The instance of the render manager.
     */
    protected RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Stores a short description for the action.
     */
    protected final String name;
    /**
     * Stores a short description for the action.
     */
    protected final String description;
    /**
     * The rendering type of a controlled strategy.
     */
    protected final RenderingType renderingType;
    /**
     * The button icon.
     */
    protected final String iconResource;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractViewAction} object with given values.
     *
     * @param renderingType the rendering type of the controlled strategy
     * @param name          the display name
     * @param description   the sort description
     * @param icon          the display icon
     *
     * @throws IllegalArgumentException if the {@code name} is an empty string.
     * @throws IllegalArgumentException if the {@code icon} is an empty string.
     */
    public AbstractViewAction(@NonNull RenderingType renderingType, @NonNull String name, @NonNull String description, @NonNull String icon) throws IllegalArgumentException {
        this.description = description;
        this.name = Assert.nonEmpty(name, "name");
        this.renderingType = renderingType;
        this.iconResource = Assert.nonEmpty(icon, "iconResource");

        setBooleanState(false);
        setEnabled(false);
    }

//==============================================================================
// BooleanStateAction
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the basic button properties are set.
     */
    @Override
    protected void initialize() {
        super.initialize();

        // Sets a short description.
        putValue(Action.SHORT_DESCRIPTION, description);
        setBooleanState(false);
        setEnabled(false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return name;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected String iconResource() {
        return iconResource;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }
}
