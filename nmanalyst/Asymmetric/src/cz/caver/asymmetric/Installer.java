package cz.caver.asymmetric;

import cz.caver.asymmetric.renderer.AsymmetricRenderingType;
import cz.caver.asymmetric.renderer.TunnelAsymmetricStrategy;
import cz.caver.renderer.RenderManager;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;

/**
 * 
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.registerRenderingStrategy(AsymmetricRenderingType.TUNNEL_ASYMMETRIC, new TunnelAsymmetricStrategy());
    }
}
