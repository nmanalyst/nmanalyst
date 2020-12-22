package cz.visitlab.gui.tunnel.actions;

import cz.caver.renderer.TunnelRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link TUNNEL_SPHERES} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "View", id = "cz.visitlab.gui.tunnel.actions.TunnelSpheresViewAction")
@ActionRegistration(displayName = "Spheres", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 180),
    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 30)})
public final class TunnelSpheresViewAction extends AbstractTunnelViewAction {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelSpheresViewAction}.
     */
    public TunnelSpheresViewAction() {
        super("Spheres", "Tunnel Spheres", "resources/channel_spheres.png", TunnelRenderingType.TUNNEL_SPHERES);
    }
}
