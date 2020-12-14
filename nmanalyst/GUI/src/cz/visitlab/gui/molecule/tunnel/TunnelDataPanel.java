package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.TunnelRenderingListener;
import cz.visitlab.gui.molecule.MolecularDataPanel;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import java.util.Collection;
import org.openide.util.Lookup;

/**
 * An abstract panel representing and controlling {@link Tunnel}s or {@link TunnelResult}s in the
 * {@link StructureTopComponent} whose visibility can be turned on and off.
 *
 * @param <T> the type of data controlled by this panel
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class TunnelDataPanel<T> extends MolecularDataPanel implements TunnelListener, TunnelRenderingListener {

//==============================================================================
// Variables
//==============================================================================
//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelDataPanel}.
     */
    public TunnelDataPanel() {
        // Registers the listeners.
        tunnelController.addTunnelEventListener(this);
        renderManager.addTunnelRenderingListener(this);
    }

//==============================================================================
// TunnelListener
//==============================================================================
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
    public void activeTunnelsChanged(TunnelEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void activeTunnelSetsChanged() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
    }

//==============================================================================
// TunnelRenderingListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingTypesChanged() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingStarted() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingFinished() {
    }

}
