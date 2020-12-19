package cz.caver.gui.visualization.tunnel;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.TunnelRenderingListener;
import cz.caver.renderer.TunnelRenderingType;
import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.Collection;
import javax.swing.Action;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.channel.TunnelDetailedSurfaceAction")
@ActionRegistration(displayName = "Detailed Surface", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 200),
    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 110)})
public final class TunnelDetailedSurfaceAction extends BooleanStateAction implements TunnelRenderingListener, TunnelListener {

    private RenderManager renderManager;
    private TunnelController tunnelController;

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Tunnel Detailed Surface");
        setBooleanState(false);
        setEnabled(false);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        renderManager.addTunnelRenderingListener(this);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelController.addTunnelEventListener(this);

        this.addPropertyChangeListener(new PropertyChangeListener() {
            @Override
            public void propertyChange(PropertyChangeEvent evt) {
                if (evt.getPropertyName().equals("enabled")) {
                    boolean state = (boolean) evt.getNewValue();

                    int a = 0;
                }
            }
        });
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            renderManager.activateTunnelRenderingType(TunnelRenderingType.TUNNEL_DETAILED_SURFACE);
        } else {
            renderManager.deactivateTunnelRenderingType(TunnelRenderingType.TUNNEL_DETAILED_SURFACE);
        }
    }

    @Override
    public String getName() {
        return "Detailed Surface";
    }

    @Override
    protected String iconResource() {
        return "resources/tunnel_detailed_surface.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    private void refreshState() {
        if (renderManager.isTunnelRenderingTypePresent(TunnelRenderingType.TUNNEL_DETAILED_SURFACE)) {
            setBooleanState(true);
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_DETAILED_SURFACE) {
            refreshState();
        }
    }

    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_DETAILED_SURFACE) {
            refreshState();
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_DETAILED_SURFACE) {
            refreshState();
        }
    }

    @Override
    public void tunnelRenderingTypesChanged() {
        refreshState();
    }

    @Override
    public void tunnelRenderingStarted() {
        setEnabled(true);
    }

    @Override
    public void tunnelRenderingFinished() {
        setEnabled(false);
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
    }

    private void refreshEnabled() {
        if (!tunnelController.hasActiveTunnels()) {
            setEnabled(false);
        } else if (tunnelController.getActiveDataItemsCount() != 1) {
            setEnabled(false);
        } else {
            setEnabled(true);
        }
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        refreshEnabled();
    }

    @Override
    public void activeTunnelSetsChanged() {
        refreshEnabled();
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // no reaction
    }
}
