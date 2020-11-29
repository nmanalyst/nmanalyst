package cz.caver.gui.undertesting;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.renderer.StructureRenderingListener;
import cz.visitlab.core.assertion.Assert;
import java.awt.event.ActionEvent;
import javax.swing.Action;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

/**
 * The abstract class that can be used to create a user-defined toggle action
 * that can turn on and off any rendering strategy.
 * <p>
 * Note that a proper annotations have to be still defined in the extending
 * class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractViewAction extends BooleanStateAction implements StructureRenderingListener {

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

    /**
     * Creates a new object with given values.
     *
     * @param renderingType the rendering type of the controlled strategy
     * @param name the display name
     * @param description the sort description
     * @param iconResource the display icon
     *
     * @throws IllegalArgumentException if the {@code renderingType} is
     * {@code null}
     * @throws IllegalArgumentException if the {@code name} is {@code null} or
     * an empty string.
     * @throws IllegalArgumentException if the {@code icon} is {@code null} or
     * an empty string.
     */
    public AbstractViewAction(RenderingType renderingType, String name, String description, String iconResource) throws IllegalArgumentException {
        this.description = description;
        this.name = CodeUtils.nonEmptyString(name, "name");
        this.renderingType =  Assert.nonNull(renderingType, "renderingType");
        this.iconResource = CodeUtils.nonEmptyString(iconResource, "iconResource");
    }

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
     * When invoked the controlled rendering strategy will be activated or
     * deactivated.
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
