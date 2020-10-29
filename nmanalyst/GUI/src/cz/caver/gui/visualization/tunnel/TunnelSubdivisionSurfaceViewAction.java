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

//@ActionID(category = "View", id = "cz.caver.gui.visualization.TunnelSubdivisionSurfaceViewAction")
//@ActionRegistration(displayName = "Tunnel Subdivision Surface", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 140),
//    @ActionReference(path = "Toolbars/Channel Visualization", position = 40)
//})
public final class TunnelSubdivisionSurfaceViewAction extends BooleanStateAction implements TunnelRenderingListener {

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
            renderManager.activateTunnelRenderingType(TunnelRenderingType.TUNNEL_SUBDIVISION_SURFACE);
        } else {
            renderManager.deactivateTunnelRenderingType(TunnelRenderingType.TUNNEL_SUBDIVISION_SURFACE);
        }
    }

    @Override
    public String getName() {
        return "Tunnel Subdivision Surface";
    }

    @Override
    protected String iconResource() {
        return "resources/channel_subdivision.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    private void refreshState() {
        if (renderManager.isTunnelRenderingTypePresent(TunnelRenderingType.TUNNEL_SUBDIVISION_SURFACE)) {
            setBooleanState(true);
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_SUBDIVISION_SURFACE) {
            refreshState();
        }
    }

    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_SUBDIVISION_SURFACE) {
            refreshState();
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_SUBDIVISION_SURFACE) {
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
