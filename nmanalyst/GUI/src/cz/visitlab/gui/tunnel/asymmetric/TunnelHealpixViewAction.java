package cz.visitlab.gui.tunnel.asymmetric;

import cz.caver.asymmetric.renderer.AsymmetricRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;

/**
 * The view action for controlling the {@link TUNNEL_HEALPIX} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.tunnel.TunnelHealpixViewAction")
//@ActionRegistration(displayName = "Healpix", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 220),
//    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 270)
//})
public final class TunnelHealpixViewAction extends AbstractTunnelViewAction {

    //==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelHealpixViewAction}.
     */
    public TunnelHealpixViewAction() throws IllegalArgumentException {
        super("Healpix", "Healpix", "resources/structure_dots.png", AsymmetricRenderingType.TUNNEL_HEALPIX);
    }
}
