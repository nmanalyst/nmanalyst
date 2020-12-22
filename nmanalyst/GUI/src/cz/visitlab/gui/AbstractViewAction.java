package cz.visitlab.gui;

import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.visitlab.core.assertion.Assert;
import java.util.Arrays;
import java.util.List;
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
     * The short description for the action.
     */
    protected final String name;
    /**
     * The description for the action.
     */
    protected final String description;
    /**
     * The rendering types controlled by this view action.
     */
    protected final List<RenderingType> renderingTypes;
    /**
     * The icon resource path for this view action.
     */
    protected final String iconResource;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractViewAction} object with given values.
     *
     * @param name           the name to display
     * @param description    the sort description to display
     * @param icon           the icon resource path
     * @param renderingTypes the rendering types controlled by this view action
     *
     * @throws IllegalArgumentException if the {@code name} is an empty string
     * @throws IllegalArgumentException if the {@code icon} is an empty string
     * @throws IllegalArgumentException if the {@code renderingTypes} is an empty array
     */
    public AbstractViewAction(@NonNull String name, @NonNull String description, @NonNull String icon, @NonNull RenderingType... renderingTypes) {
        this.description = description;
        this.name = Assert.nonEmpty(name, "name");
        this.renderingTypes = Assert.nonEmpty(Arrays.asList(renderingTypes));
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
