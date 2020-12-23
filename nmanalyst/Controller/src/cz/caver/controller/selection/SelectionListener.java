package cz.caver.controller.selection;

/**
 * Interface representing a component which is able to listen and react to
 * selection events.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public interface SelectionListener {

    /**
     * Represents a reaction on a selection addition.
     *
     * @param selection added selection
     */
    void selectionAdded(GlobalSelection selection);

    /**
     * Represents a reaction on a selection removal.
     *
     * @param selection removed selection
     */
    void selectionRemoved(GlobalSelection selection);

    /**
     * Represents a reaction on selection's parameter changes (rename etc.).
     *
     * @param selection changed selection.
     */
    void selectionPropertiesChanged(GlobalSelection selection);
    
}
