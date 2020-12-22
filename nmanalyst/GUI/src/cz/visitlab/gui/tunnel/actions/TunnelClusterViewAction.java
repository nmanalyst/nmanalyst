package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link TUNNEL_CLUSTER_CENTERLINE} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.caver.gui.visualization.channel.TunnelClusterViewAction")
@ActionRegistration(displayName = "Clusters (all snapshots in one)", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 210),
    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 160)})
public final class TunnelClusterViewAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelClusterViewAction}.
     */
    public TunnelClusterViewAction() throws IllegalArgumentException {
        super(TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE, "Clusters (all snapshots in one)", "Tunnel Clusters (all snapshots in one)", "resources/tunnel_clusters.png");
    }
}
