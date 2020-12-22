package cz.visitlab.gui.tunnel.asymmetric;

import cz.caver.asymmetric.renderer.AsymmetricRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * The view action for controlling the {@link TUNNEL_ASYMMETRIC} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ActionID(category = "Visualization", id = "cz.caver.asymmetric.gui.TunnelAsymmetricViewAction")
@ActionRegistration(displayName = "Asymmetric Surface", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 220),
    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 170)
})
public final class TunnelAsymmetricViewAction extends AbstractTunnelViewAction {

 //==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelAsymmetricViewAction}.
     */
    public TunnelAsymmetricViewAction() throws IllegalArgumentException {
        super(AsymmetricRenderingType.TUNNEL_ASYMMETRIC, "Asymmetric Surface", "Tunnel Asymmetric Surface", "resources/tunnel_asymetric.png");
    }   
}
