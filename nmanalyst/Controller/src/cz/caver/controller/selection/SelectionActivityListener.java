package cz.caver.controller.selection;

import java.util.Collection;

/**
 * Interface representing a component which is able to listen and react to
 * selection(s) activity events. <<interface>>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public interface SelectionActivityListener {

    /**
     * Represents a reaction on active selection(s) addition.
     *
     * @param selections activated selection(s)
     */
    void activeSelectionsAdded(Collection<GlobalSelection> selections);

    /**
     * Represents a reaction on active selection(s) removal.
     *
     * @param selections deactivated selection(s)
     */
    void activeSelectionsRemoved(Collection<GlobalSelection> selections);
}
