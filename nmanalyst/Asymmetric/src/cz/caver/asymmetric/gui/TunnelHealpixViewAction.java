package cz.caver.asymmetric.gui;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.asymmetric.renderer.AsymmetricRenderingType;
import cz.caver.asymmetric.renderer.TunnelHealPixStrategy;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.TunnelRenderingListener;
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


//@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.tunnel.TunnelHealpixViewAction")
//@ActionRegistration(displayName = "Healpix", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 220),
//    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 270)
//})
/**
 * 
 * @author Jan Byška <author01@nmanalyst.invalid>
 */
public final class TunnelHealpixViewAction extends BooleanStateAction implements TunnelRenderingListener {

    private RenderManager renderManager;

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Healpix");
        setBooleanState(false);
        setEnabled(false);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        renderManager.registerRenderingStrategy(AsymmetricRenderingType.TUNNEL_HEALPIX, new TunnelHealPixStrategy());
        renderManager.addTunnelRenderingListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        setBooleanState(!getBooleanState());
        if (getBooleanState()) {
            renderManager.activateTunnelRenderingType(AsymmetricRenderingType.TUNNEL_HEALPIX);
        } else {
            renderManager.deactivateTunnelRenderingType(AsymmetricRenderingType.TUNNEL_HEALPIX);
            ((TunnelHealPixStrategy) renderManager.getTunnelRenderingStrategy(AsymmetricRenderingType.TUNNEL_HEALPIX)).clear();
        }
    }

    @Override
    public String getName() {
        return "Healpix";
    }

    @Override
    protected String iconResource() {
        return "resources/structure_dots.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    private void refreshState() {
        if (renderManager.isTunnelRenderingTypePresent(AsymmetricRenderingType.TUNNEL_HEALPIX)) {
            setBooleanState(true);
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == AsymmetricRenderingType.TUNNEL_HEALPIX) {
            refreshState();
        }
    }

    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == AsymmetricRenderingType.TUNNEL_HEALPIX) {
            refreshState();
        } else {
            setBooleanState(false);
        }
    }

    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        if (type == AsymmetricRenderingType.TUNNEL_HEALPIX) {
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
