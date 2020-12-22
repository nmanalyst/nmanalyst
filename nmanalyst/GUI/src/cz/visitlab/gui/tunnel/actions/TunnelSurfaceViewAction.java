package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;

/**
 * The view action for controlling the {@link TUNNEL_SURFACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "View", id = "cz.caver.gui.visualization.TunnelSurfaceViewAction")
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
    public TunnelSurfaceViewAction() throws IllegalArgumentException {
        super(TunnelRenderingType.TUNNEL_SURFACE, "Tube Surface", "Tunnel Tube Surface", "resources/channel_subdivision.png");
    }
}
