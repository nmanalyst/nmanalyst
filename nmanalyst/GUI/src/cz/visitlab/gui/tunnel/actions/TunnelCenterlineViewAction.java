package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.RenderingType;
import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link TUNNEL_CENTERLINE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.caver.gui.visualization.TunnelCenterlineViewAction")
@ActionRegistration(displayName = "Centerline", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 160),
    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 10)})
public final class TunnelCenterlineViewAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelCenterlineViewAction}.
     */
    public TunnelCenterlineViewAction() throws IllegalArgumentException {
        super(TunnelRenderingType.TUNNEL_CENTERLINE, "Centerline", "Tunnel Centerline", "resources/channel_centerline.png");
    }
}
