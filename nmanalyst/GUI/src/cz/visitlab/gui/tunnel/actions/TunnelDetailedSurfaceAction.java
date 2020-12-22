package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link TUNNEL_DETAILED_SURFACE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.channel.TunnelDetailedSurfaceAction")
@ActionRegistration(displayName = "Detailed Surface", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 200),
    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 110)})
public final class TunnelDetailedSurfaceAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelDetailedSurfaceAction}.
     */
    public TunnelDetailedSurfaceAction() throws IllegalArgumentException {
        super(TunnelRenderingType.TUNNEL_DETAILED_SURFACE, "Detailed Surface", "Tunnel Detailed Surface", "resources/tunnel_detailed_surface.png");
    }
}
