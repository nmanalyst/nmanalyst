package cz.visitlab.gui;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.renderer.StructureRenderingListener;
import cz.visitlab.core.assertion.Assert;
import java.awt.event.ActionEvent;
import javax.swing.Action;
import lombok.NonNull;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

/**
 * The abstract class that can be used to create a user-defined toggle action that can turn on and off any structure
 * rendering strategy.
 * <p>
 * Note that a proper annotations have to be still defined in the extending class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractViewAction extends BooleanStateAction implements StructureRenderingListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The render manager object.
     */
    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Stores a short description for the action.
     */
    private final String name;
    /**
     * Stores a short description for the action.
     */
    private final String description;
    /**
     * The rendering type of a controlled strategy.
     */
    private final RenderingType renderingType;
    /**
     * The button icon.
     */
    private final String iconResource;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Creates a new {@link AbstractViewAction} object with given values.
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

        // Registers the stucture rendering event listener.
        rm.addStructureRenderingListener(this);

    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the controlled rendering strategy will be activated or deactivated.
     */
    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            rm.activateStructureRenderingType(renderingType, true);
        } else {
            rm.deactivateStructureRenderingType(renderingType, true);
        }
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

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the button status will be updated.
     */
    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == renderingType) {
            setBooleanState(true);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the button status will be updated.
     */
    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
        if (e.getRenderingType() == renderingType) {
            setBooleanState(false);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the button status will be updated.
     */
    @Override
    public void structureRenderingTypesChanged() {
        setBooleanState(false);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the button status will be updated.
     */
    @Override
    public void structureRenderingStarted() {
        setEnabled(true);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the button status will be updated.
     */
    @Override
    public void structureRenderingFinished() {
        setEnabled(false);
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event.
     */
    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event.
     */
    @Override
    public void structureStateChanged(StructureRenderingEvent e) {
    }
}
