package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;

/**
 * The view action for controlling the {@link TUNNEL_REDUCED_SURFACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "View", id = "cz.visitlab.gui.tunnel.actions.TunnelReducedSurfaceAction")
//@ActionRegistration(iconBase = "resources/channel_reduced_surface.png", displayName = "Tunnel Reduced Surface")
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 150),
//    @ActionReference(path = "Toolbars/Channel Visualization", position = 50)
//})
public final class TunnelReducedSurfaceAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelReducedSurfaceAction}.
     */
    public TunnelReducedSurfaceAction() {
        super("Tunnel Reduced Surface", "Tunnel Reduced Surface", "resources/channel_reduced_surface.png", TunnelRenderingType.TUNNEL_REDUCED_SURFACE);
    }
}
