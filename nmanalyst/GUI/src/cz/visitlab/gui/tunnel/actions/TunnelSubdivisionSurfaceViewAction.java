package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;

/**
 * The view action for controlling the {@link TUNNEL_SUBDIVISION_SURFACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "View", id = "cz.caver.gui.visualization.TunnelSubdivisionSurfaceViewAction")
//@ActionRegistration(displayName = "Tunnel Subdivision Surface", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 140),
//    @ActionReference(path = "Toolbars/Channel Visualization", position = 40)
//})
public final class TunnelSubdivisionSurfaceViewAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelSubdivisionSurfaceViewAction}.
     */
    public TunnelSubdivisionSurfaceViewAction() throws IllegalArgumentException {
        super(TunnelRenderingType.TUNNEL_SUBDIVISION_SURFACE, "Tunnel Subdivision Surface", "Tunnel Subdivision Surface", "resources/channel_spheres.png");
    }
}
