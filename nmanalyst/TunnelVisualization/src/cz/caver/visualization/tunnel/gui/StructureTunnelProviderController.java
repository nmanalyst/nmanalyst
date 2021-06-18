package cz.caver.visualization.tunnel.gui;

import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.visualization.tunnel.aam.AnimoAminoMinerController;
import cz.caver.visualization.tunnel.molecollar.MoleCollarController;
import org.openide.util.Lookup;

/**
 * The abstract base controller defining the shared functionality for both
 * {@link AnimoAminoMinerController} and {@link MoleCollarController}
 * <p>
 * TODO: Consider controlling the functionality here from the TopComponent.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class StructureTunnelProviderController extends StructureProviderController implements TunnelListener {

    /**
     * The {@link TunnelController} object that is used to retrieve information
     * about computed/loaded tunnels.
     */
    protected final TunnelController tunnelController;
    /**
     * The tunnel selected in the GUI for computing MC.
     */
    protected Tunnel activeTunnel;

    /**
     * Constructs a new controller with defined amount of asynchronous requests
     * allowed to run in parallel.
     *
     * @param asyncThroughtput the maximal count of asynchronous requests
     * allowed to run in parallel
     */
    public StructureTunnelProviderController(int asyncThroughtput) {
        super(asyncThroughtput);

        // Registers the TunnelListener.
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelController.addTunnelEventListener(this);
    }

    /**
     * Removes all precomputed data including the dataset.
     */
    protected abstract void clear();

    /**
     * Sets a new active tunnel.
     *
     * @param tunnel the new tunnel
     */
    public void setActiveTunnel(Tunnel tunnel) {
        if (tunnel != activeTunnel) {
            this.activeTunnel = tunnel;
            fireActiveTunnelChanged();
        }
    }

    /**
     * Notifies all registered listeners that the active tunnel was changed.
     */
    public void fireActiveTunnelChanged() {
        if (canBroadcast()) {
            getSpecificListeners(StructureTunnelProviderlListener.class).forEach((listener) -> {
                listener.onActiveTunnelChanged(activeTunnel);
            });

        }
    }

    /**
     * Returns the currently active tunnel.
     *
     * @return the active tunnel
     */
    public Tunnel getActiveTunnel() {
        return activeTunnel;
    }

    //////////////// TunnelListener Interface Implementation ////////////////
    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void tunnelResultAdded(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void tunnelRemoved(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void activeTunnelSetsChanged() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
    }
    //////////////// End of TunnelListener Interface Implementation ////////////////

}
