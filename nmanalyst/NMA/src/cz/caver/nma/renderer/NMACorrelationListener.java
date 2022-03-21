package cz.caver.nma.renderer;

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
    public void onCorrelationsComputed();

    public void onCorrelationSticksChanged();
}
