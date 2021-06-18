package cz.caver.visualization.tunnel.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.tunnel.controller.TunnelListener;
import cz.caver.visualization.controllers.AbstractVisController;
import org.openide.util.Lookup;

/**
 * The abstract base controller defining the shared functionality for all top components that can work with molecular
 * structures.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class StructureProviderController extends AbstractVisController implements StructureListener, TunnelListener {

    /**
     * The currently selected structure in the GUI.
     */
    protected Structure activeStructure;

    /**
     * Constructs a new {@link StructureProviderController} with defined amount of asynchronous requests allowed to run
     * in parallel.
     *
     * @param throughtput the maximal count of asynchronous requests allowed to run in parallel
     */
    public StructureProviderController(int throughtput) {
        super(throughtput);

        // Registers the StructureListener.
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        structureController.addStructureListener(this);
    }

    /**
     * Removes all precomputed data including the dataset.
     */
    protected abstract void clear();

    /**
     * Sets a new active structure.
     *
     * @param structure the new active structure to be set
     */
    public void setActiveTunnel(Structure structure) {
        if (structure != activeStructure) {
            this.activeStructure = structure;
            fireActiveStructureChanged();
        }
    }

    /**
     * Notifies all registered listeners that the active structure was changed.
     */
    public void fireActiveStructureChanged() {
        if (canBroadcast()) {
            getSpecificListeners(StructureProviderListener.class).forEach((listener) -> {
                listener.onActiveStructureChanged(activeStructure);
            });

        }
    }

    /**
     * Returns the currently active structure.
     *
     * @return the active structure
     */
    public Structure getActiveStructure() {
        return activeStructure;
    }

    //////////////// StructureListener Interface Implementation ////////////////
    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void structureAdded(StructureEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void structureRemoved(StructureEvent e) {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void structureChanged(StructureEvent e) {
    }
    //////////////// End of StructureListener Interface Implementation ////////////////
}
