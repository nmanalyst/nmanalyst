package cz.caver.gui.visualization.tunnel;

import com.caversoft.tunnel.model.Tunnel;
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

@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.channel.TunnelDotsViewAction")
@ActionRegistration(displayName = "Points", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 150),
    @ActionReference(path = "Toolbars/Tunnel Visualization", position = -90)})
public final class TunnelDotsViewAction extends BooleanStateAction implements TunnelRenderingListener {

    private RenderManager renderManager;

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Tunnel Points");
        setBooleanState(false);
        setEnabled(false);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        renderManager.addTunnelRenderingListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            renderManager.activateTunnelRenderingType(TunnelRenderingType.TUNNEL_DOTS);
        } else {
            renderManager.deactivateTunnelRenderingType(TunnelRenderingType.TUNNEL_DOTS);
        }
    }

    @Override
    public String getName() {
        return "Points";
    }

    @Override
    protected String iconResource() {
        return "resources/tunnel_points.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    private void refreshState() {
        if (renderManager.isTunnelRenderingTypePresent(TunnelRenderingType.TUNNEL_DOTS)) {
            setBooleanState(true);
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_DOTS) {
            refreshState();
        }
    }

    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_DOTS) {
            refreshState();
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == TunnelRenderingType.TUNNEL_DOTS) {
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
