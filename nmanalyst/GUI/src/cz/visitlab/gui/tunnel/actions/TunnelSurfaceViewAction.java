package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;

/**
 * The view action for controlling the {@link TUNNEL_SURFACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "View", id = "cz.visitlab.gui.tunnel.actions.TunnelSurfaceViewAction")
//@ActionRegistration(displayName = "Tube Surface", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 190),
//    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 60)})
public final class TunnelSurfaceViewAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelSurfaceViewAction}.
     */
    public TunnelSurfaceViewAction() {
        super("Tube Surface", "Tunnel Tube Surface", "resources/channel_subdivision.png", TunnelRenderingType.TUNNEL_SURFACE);
    }
}
