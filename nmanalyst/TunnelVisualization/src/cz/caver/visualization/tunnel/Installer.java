package cz.caver.visualization.tunnel;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.color.ContinuousColorScale;
import cz.caver.visualization.newAPI.properties.PropertyController;
import cz.caver.visualization.newAPI.properties.ScalarProperty;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import org.openide.modules.ModuleInstall;

/**
 * The installer for the TunnelVisualization module that registers the extra properties required by this module.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Installer extends ModuleInstall {

    /**
     * {@inheritDoc}
     * <p>
     * Registers the extra properties required by this module
     */
    @Override
    public void restored() {
        PropertyController.getDefault().registerProperty(AAMPropertyID.RESIDUE_ANGLE, new ScalarProperty());
        PropertyController.getDefault().registerProperty(AAMPropertyID.TUNNEL_SLICE_ID, new ScalarProperty());
        PropertyController.getDefault().registerProperty(AAMPropertyID.TUNNEL_SLICE_RADIUS, new ScalarProperty(new ContinuousColorScale(Color.RED, Color.GREEN)));

    }

}
