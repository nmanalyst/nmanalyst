package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;

/**
 * The view action for controlling the {@link TUNNEL_POINTS} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "View", id = "cz.visitlab.gui.tunnel.actions.TunnelPointsViewAction")
//@ActionRegistration(displayName = "Dots", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 170),
//    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 20)})
public final class TunnelPointsViewAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelPointsViewAction}.
     */
    public TunnelPointsViewAction() {
        super("Dots", "Tunnel Dots Surface", "resources/channel_points.png", TunnelRenderingType.TUNNEL_POINTS);
    }
}
