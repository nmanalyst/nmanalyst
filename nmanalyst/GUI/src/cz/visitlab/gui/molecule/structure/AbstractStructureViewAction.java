package cz.visitlab.gui.molecule.structure;

import cz.caver.renderer.RenderingType;
import cz.visitlab.gui.molecule.tunnel.*;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.renderer.StructureRenderingListener;
import cz.caver.renderer.StructureRenderingType;
import cz.visitlab.gui.AbstractViewAction;
import java.awt.event.ActionEvent;
import lombok.NonNull;

/**
 * The specialization of {@link AbstractViewAction} for turning on and off the {@link RenderingType}s relevant to
 * structures.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractStructureViewAction extends AbstractViewAction implements StructureRenderingListener {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractTunnelViewAction} object with given values.
     *
     * @param renderingType the rendering type of the controlled strategy
     * @param name          the display name
     * @param description   the sort description
     * @param icon          the display icon
     */
    public AbstractStructureViewAction(@NonNull RenderingType renderingType, @NonNull String name, @NonNull String description, @NonNull String icon) throws IllegalArgumentException {
        super(renderingType, name, description, icon);

        // Registers the stucture rendering event listener.
        renderManager.addStructureRenderingListener(this);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the corresponding rendering type will be activated or deactivated.
     */
    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            renderManager.activateStructureRenderingType(renderingType, true);
        } else {
            renderManager.deactivateStructureRenderingType(renderingType, true);
        }
    }

//==============================================================================
// StructureRenderingListener
//==============================================================================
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
