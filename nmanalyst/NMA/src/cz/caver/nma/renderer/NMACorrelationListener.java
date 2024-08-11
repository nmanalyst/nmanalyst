package cz.caver.nma.renderer;

import com.caversoft.structure.Structure;
import cz.visitlab.core.events.IGenericEventListener;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface NMACorrelationListener extends IGenericEventListener {

    /**
     * Invoked when correlation threshold is changed via controller.
     */
    public void onCorrelationThresholdChanged();

    /**
     * Invoked when correlation threshold is changed via controller.
     */
    public void onCorrelationsComputed(Structure structure);

    public void onCorrelationSticksChanged(Structure structure);
}
