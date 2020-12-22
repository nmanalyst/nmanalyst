package cz.visitlab.gui.tunnel.asymmetric;

import cz.*;
import cz.caver.asymmetric.renderer.AsymmetricRenderingType;
import cz.visitlab.gui.molecule.tunnel.AbstractTunnelViewAction;

/**
 * The view action for controlling the {@link TUNNEL_HEALPIX} rendering type.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
//@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.tunnel.TunnelVolumeViewAction")
//@ActionRegistration(displayName = "Volume", lazy = false)
//@ActionReferences({
//    @ActionReference(path = "Menu/Visualization", position = 220),
//    @ActionReference(path = "Toolbars/Tunnel Visualization", position = 270)
//})
public final class TunnelVolumeViewAction extends AbstractTunnelViewAction {

 //==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelVolumeViewAction}.
     */
    public TunnelVolumeViewAction() throws IllegalArgumentException {
        super(AsymmetricRenderingType.TUNNEL_VOLUME, "Volume", "Volume", "resources/structure_surface.png");
    }   
}