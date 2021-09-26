package cz.caver.visualization.tunnel;

import com.caversoft.color.Color;
import cz.visitlab.visualization.color.ContinuousColorScale;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.ScalarProperty;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;
import cz.visitlab.visualization.properties.AngularProperty;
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
        PropertyController.getDefault().registerProperty(AAMPropertyID.RESIDUE_ANGLE, new AngularProperty(new ContinuousColorScale(Color.RED, Color.GREEN)));
        PropertyController.getDefault().registerProperty(AAMPropertyID.TUNNEL_SLICE_ID, new ScalarProperty());
        PropertyController.getDefault().registerProperty(AAMPropertyID.SLICE_INNER_RADIUS, new ScalarProperty());
        PropertyController.getDefault().registerProperty(AAMPropertyID.SLICE_OUTER_RADIUS, new ScalarProperty());

    }

}
