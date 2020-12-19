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
import java.util.Collection;
import javax.swing.Action;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

@ActionID(category = "View", id = "cz.caver.gui.visualization.channel.TunnelClusterViewAction")
@ActionRegistration(displayName = "Clusters (all snapshots in one)", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 210),
    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 160)})
public final class TunnelClusterViewAction extends BooleanStateAction implements TunnelRenderingListener, TunnelListener {

    private RenderManager renderManager;
    private TunnelController tunnelController;

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Tunnel Clusters (all snapshots in one)");
        setBooleanState(false);
        setEnabled(false);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        renderManager.addTunnelRenderingListener(this);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelController.addTunnelEventListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            renderManager.activateTunnelRenderingType(TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE);
        } else {
            renderManager.deactivateTunnelRenderingType(TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE);
        }
    }

    @Override
    public String getName() {
        return "Clusters (all snapshots in one)";
    }

    @Override
    protected String iconResource() {
        return "resources/tunnel_clusters.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    private void refreshState() {
        if (renderManager.isTunnelRenderingTypePresent(TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE)) {
            setBooleanState(true);
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE) {
            refreshState();
        }
    }

    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE) {
            refreshState();
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE) {
            refreshState();
        }
    }

    @Override
    public void tunnelRenderingTypesChanged() {
        refreshState();
    }

    private boolean verifyEnabled() {
        if (tunnelController.hasActiveTunnels()) {
            for (Tunnel tunnel : tunnelController.getActiveDataItems()) {
                if ((tunnel.getStructure().getSnapshotCount() == 1)) {
                    return false;
                }
            }
            return true;
        } else {
            return false;
        }
    }

    @Override
    public void tunnelRenderingStarted() {
        setEnabled(verifyEnabled());
    }

    @Override
    public void tunnelRenderingFinished() {
        setEnabled(false);
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        setEnabled(verifyEnabled());
    }

    @Override
    public void activeTunnelSetsChanged() {
        setEnabled(verifyEnabled());
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // no reaction
    }
}
