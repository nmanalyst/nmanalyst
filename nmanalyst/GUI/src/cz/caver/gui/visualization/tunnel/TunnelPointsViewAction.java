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

//@ActionID(category = "View", id = "cz.caver.gui.visualization.TunnelPointsViewAction")
//@ActionRegistration(displayName = "Dots", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 170),
//    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 20)})
public final class TunnelPointsViewAction extends BooleanStateAction implements TunnelRenderingListener, TunnelListener {

    private RenderManager renderManager;
    private TunnelController tunnelController;

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Tunnel Surface");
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
            renderManager.activateTunnelRenderingType(TunnelRenderingType.TUNNEL_POINTS);
        } else {
            renderManager.deactivateTunnelRenderingType(TunnelRenderingType.TUNNEL_POINTS);
        }
    }

    @Override
    public String getName() {
        return "Dots";
    }

    @Override
    protected String iconResource() {
        return "resources/channel_points.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    private void refreshState() {
        if (renderManager.isTunnelRenderingTypePresent(TunnelRenderingType.TUNNEL_POINTS)) {
            setBooleanState(true);
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_POINTS) {
            refreshState();
        }
    }

    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_POINTS) {
            refreshState();
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_POINTS) {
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
        // no action
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        // no action
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        // no action
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        if (!tunnelController.hasActiveTunnels()) {
            setEnabled(false);
        } else if (tunnelController.getActiveTunnelResults().isEmpty()) {
            setEnabled(true);
        } else {
            setEnabled(false);
        }
    }

    @Override
    public void activeTunnelSetsChanged() {
        if (!tunnelController.hasActiveTunnels()|| tunnelController.getActiveDataItemsCount() != 1) {
            setEnabled(false);
        } else if (tunnelController.getActiveTunnelResults().isEmpty()) {
            setEnabled(true);
        } else {
            setEnabled(false);
        }
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // no reaction
    }
}
