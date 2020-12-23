package cz.caver.controller.selection;

import com.caversoft.structure.StructureElement;
import java.util.Collection;

/**
 * Interface representing a component which is able to listen and react to
 * selection inner changes.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public interface SelectionChangeListener {

    /**
     * Implements reaction on selection's element(s) addition.
     *
     * @param elements changed element(s)
     */
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements);

    /**
     * Implements reaction on selection's element(s) removal.
     *
     * @param elements changed element(s)
     */
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements);

    /**
     * Implements reaction on selection's element(s) mixed change, e.g. removal
     * and addition at one time (selection invert).
     */
    public void selectionChanged(GlobalSelection selection);
    
}
