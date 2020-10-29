package cz.caver.visualization.tunnel.gui;

import com.caversoft.structure.Structure;
import cz.caver.visualization.controllers.VisualizationEventListener;

/**
 * The listener interface for receiving events from {@link StructureProviderController}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface StructureProviderListener extends VisualizationEventListener {

    /**
     * Invokes when the active structure is changed.
     *
     * @param structure the new active structure
     */
    public void onActiveStructureChanged(Structure structure);
}
