package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.tunnel.model.TunnelResult;
import cz.visitlab.core.controller.AbstractDataActivityController;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * TODO if kept
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = TunnelResultActivityController.class)
public class TunnelResultActivityController extends AbstractDataActivityController<TunnelResult> {

    /**
     * Returns a default instance of this controller using the lookup API.
     *
     * @return the instance of this controller
     */
    public final static TunnelResultActivityController getDefault() {
        return Lookup.getDefault().lookup(TunnelResultActivityController.class);
    }
}
