package cz.caver.nma.renderer;

import cz.visitlab.core.events.IGenericEventListener;

/**
 *
 * @author pierreb
 */
public interface NMAVoronoiListener extends IGenericEventListener {

    public void onVoronoiDiagramComputed();
}
