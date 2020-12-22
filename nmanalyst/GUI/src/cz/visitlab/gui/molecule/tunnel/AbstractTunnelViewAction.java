package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.renderer.RenderingType;
import cz.visitlab.gui.AbstractViewAction;
import cz.visitlab.renderer.events.ITunnelRenderingListener;
import java.awt.event.ActionEvent;
import java.util.Collection;
import lombok.NonNull;

/**
 * The specialization of {@link AbstractViewAction} for turning on and off the {@link RenderingType}s relevant to
 * tunnels.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractTunnelViewAction extends AbstractViewAction implements ITunnelRenderingListener, TunnelListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The instance of the tunnel controller.
     */
    private TunnelController tunnelController = TunnelController.getDefault();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractTunnelViewAction}.
     *
     * @param renderingType the rendering type of the controlled strategy
     * @param name          the display name
     * @param description   the sort description
     * @param icon          the display icon
     */
    public AbstractTunnelViewAction(@NonNull RenderingType renderingType, @NonNull String name, @NonNull String description, @NonNull String icon) throws IllegalArgumentException {
        super(renderingType, name, description, icon);

        // Registers the event listeners.
        renderManager.registerListener(this);
        tunnelController.addTunnelEventListener(this);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Refreshes the 'Boolean' state of this view action based on the currently active tunnel rendering types.
     */
    private void refreshBooleanState() {
        if (renderManager.isTunnelRenderingTypePresent(renderingType)) {
            setBooleanState(true);
        } else {
            setBooleanState(false);
        }
    }

    /**
     * Refreshes the 'Enabled' state of this view action based on the currently active tunnel.
     */
    private void refreshEnabledState() {
        if (!tunnelController.hasActiveTunnels() || tunnelController.getActiveDataItemsCount() != 1) {
            setEnabled(false);
        } else {
            setEnabled(true);
        }
    }

//==============================================================================
// AbstractViewAction
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked
     */
    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            renderManager.activateTunnelRenderingType(renderingType);
        } else {
            renderManager.deactivateTunnelRenderingType(renderingType);
        }
    }

//==============================================================================
// ITunnelRenderingListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the 'Boolean' state of this view action will be refreshed.
     */
    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == renderingType) {
            refreshBooleanState();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the 'Boolean' state of this view action will be refreshed.
     */
    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == renderingType) {
            refreshBooleanState();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the 'Boolean' state of this view action will be refreshed.
     */
    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == renderingType) {
            refreshBooleanState();
        } else {
            setBooleanState(false);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the 'Boolean' state of this view action will be refreshed.
     */
    @Override
    public void tunnelRenderingTypesChanged() {
        refreshBooleanState();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked this view action will be enabled.
     */
    @Override
    public void tunnelRenderingStarted() {
        setEnabled(true);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked this view action will be disabled.
     */
    @Override
    public void tunnelRenderingFinished() {
        setEnabled(false);
    }

//==============================================================================
// TunnelListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the 'Enabled' state of this view action will be refreshed.
     */
    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        refreshEnabledState();
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the 'Enabled' state of this view action will be refreshed.
     */
    @Override
    public void activeTunnelSetsChanged() {
        refreshEnabledState();
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelResultAdded(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRemoved(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
    }
}
