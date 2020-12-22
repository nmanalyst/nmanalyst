package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link TUNNEL_DOTS} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.channel.TunnelDotsViewAction")
@ActionRegistration(displayName = "Points", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 150),
    @ActionReference(path = "Toolbars/Tunnel Visualization", position = -90)})
public final class TunnelDotsViewAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelDotsViewAction}.
     */
    public TunnelDotsViewAction() throws IllegalArgumentException {
        super(TunnelRenderingType.TUNNEL_DOTS, "Points", "Tunnel Points", "resources/tunnel_points.png");
    }
}
