package cz.caver.gui.visualization.tunnel;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.TunnelRenderingListener;
import cz.caver.renderer.TunnelRenderingType;
import java.awt.event.ActionEvent;
import java.util.Collection;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

//@ActionID(category = "View", id = "cz.caver.gui.visualization.channel.TunnelReducedSurfaceAction")
//@ActionRegistration(iconBase = "resources/channel_reduced_surface.png", displayName = "#CTL_ChannelReducedSurfaceAction")
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 150),
//    @ActionReference(path = "Toolbars/Channel Visualization", position = 50)
//})
//@Messages("CTL_ChannelReducedSurfaceAction=")
public final class TunnelReducedSurfaceAction extends BooleanStateAction implements TunnelRenderingListener {

    private RenderManager renderManager;

    @Override
    protected void initialize() {
        super.initialize();
        setBooleanState(false);
        setEnabled(false);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        renderManager.addTunnelRenderingListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            renderManager.activateTunnelRenderingType(TunnelRenderingType.TUNNEL_REDUCED_SURFACE);
        } else {
            renderManager.deactivateTunnelRenderingType(TunnelRenderingType.TUNNEL_REDUCED_SURFACE);
        }
    }

    @Override
    public String getName() {
        return "Tunnel Reduced Surface";
    }

    @Override
    protected String iconResource() {
        return "resources/channel_reduced_surface.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    private void refreshState() {
        if (renderManager.isTunnelRenderingTypePresent(TunnelRenderingType.TUNNEL_REDUCED_SURFACE)) {
            setBooleanState(true);
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_REDUCED_SURFACE) {
            refreshState();
        }
    }

    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_REDUCED_SURFACE) {
            refreshState();
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_REDUCED_SURFACE) {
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
}
