package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;

/**
 * The view action for controlling the {@link TUNNEL_REDUCED_SURFACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "View", id = "cz.caver.gui.visualization.channel.TunnelReducedSurfaceAction")
//@ActionRegistration(iconBase = "resources/channel_reduced_surface.png", displayName = "#CTL_ChannelReducedSurfaceAction")
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 150),
//    @ActionReference(path = "Toolbars/Channel Visualization", position = 50)
//})
//@Messages("CTL_ChannelReducedSurfaceAction=")
public final class TunnelReducedSurfaceAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelReducedSurfaceAction}.
     */
    public TunnelReducedSurfaceAction() throws IllegalArgumentException {
        super(TunnelRenderingType.TUNNEL_REDUCED_SURFACE, "Tunnel Reduced Surface", "Tunnel Reduced Surface", "resources/channel_reduced_surface.png");
    }
}
