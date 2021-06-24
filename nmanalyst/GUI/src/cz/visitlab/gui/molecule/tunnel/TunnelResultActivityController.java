package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.tunnel.model.TunnelResult;
import cz.visitlab.core.controller.AbstractDataController;
import java.util.List;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * A dummy controller that is doing nothing.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = TunnelResultActivityController.class)
public class TunnelResultActivityController extends AbstractDataController<TunnelResult> {

    /**
     * Returns a default instance of this controller using the lookup API.
     *
     * @return the instance of this controller
     */
    public final static TunnelResultActivityController getDefault() {
        return Lookup.getDefault().lookup(TunnelResultActivityController.class);
    }

//==============================================================================
// AbstractDataController
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * Not yet used.
     */
    @Override
    protected void onActiveDataItemAdded(TunnelResult item) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    /**
     * {@inheritDoc}
     * <p>
     * Not yet used.
     */
    @Override
    protected void onActiveDataItemAdded(List<TunnelResult> items) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    /**
     * {@inheritDoc}
     * <p>
     * Not yet used.
     */
    @Override
    protected void onActiveDataItemRemoved(TunnelResult item) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    /**
     * {@inheritDoc}
     * <p>
     * Not yet used.
     */
    @Override
    protected void onActiveDataItemRemoved(List<TunnelResult> items) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

}
