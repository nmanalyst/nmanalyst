package cz.visitlab.gui.molecule.structure;

import cz.caver.renderer.RenderingType;
import cz.visitlab.gui.molecule.tunnel.*;
import cz.caver.renderer.StructureRenderingEvent;
import cz.visitlab.gui.AbstractViewAction;
import java.awt.event.ActionEvent;
import lombok.NonNull;
import cz.visitlab.renderer.events.IStructureRenderingListener;

/**
 * The specialization of {@link AbstractViewAction} for turning on and off the {@link RenderingType}s relevant to
 * structures.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractStructureViewAction extends AbstractViewAction implements IStructureRenderingListener {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractTunnelViewAction} object with given values.
     *
     * @param name           the name to display
     * @param description    the sort description to display
     * @param icon           the icon resource path
     * @param renderingTypes the rendering types controlled by this view action
     */
    public AbstractStructureViewAction(@NonNull String name, @NonNull String description, @NonNull String icon, @NonNull RenderingType... renderingTypes) {
        super(name, description, icon, renderingTypes);

        // Registers the stucture rendering event listener.
        renderManager.registerListener(this);
    }

//==============================================================================
// AbstractViewAction
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the rendering types will be activated or deactivated depending of the current 'Boolean' state.
     */
    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        for (RenderingType renderingType : renderingTypes) {
            if (getBooleanState()) {
                renderManager.activateStructureRenderingType(renderingType, true);
            } else {
                renderManager.deactivateStructureRenderingType(renderingType, true);
            }
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Verifies if the view action can be enabled. The default implementation returns always {@code true}.
     *
     * @return {@code true} if the view action can be activated; {@code false} otherwise
     */
    protected boolean verifyEnabled() {
        return true;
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
    public void structureRenderingTypeActivated(StructureRenderingEvent event) {
        if (renderingTypes.contains(event.getRenderingType())) {
            setBooleanState(true);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the button status will be updated.
     */
    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent event) {
        if (renderingTypes.contains(event.getRenderingType())) {
            setBooleanState(false);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the button status will be updated.
     */
    @Override
    public void structureRenderingStarted() {
        setEnabled(verifyEnabled());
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
     * When invoked the button status will be updated.
     */
    @Override
    public void activeStructuresRemoved() {
        setBooleanState(false);
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event.
     */
    @Override
    public void structureVisibilityChanged(StructureRenderingEvent event) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event.
     */
    @Override
    public void structureLockStateChanged(StructureRenderingEvent event) {
    }

}
