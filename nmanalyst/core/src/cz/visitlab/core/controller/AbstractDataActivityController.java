package cz.visitlab.core.controller;

import java.util.HashSet;

/**
 * The abstract controller providing common functionality for controlling the data activity.
 * <p>
 * Note that a proper @ServiceProvider(service = XXX.class) annotation has to be still defined in the extending class.
 *
 * @param <T> the type of the data items whose activity can be controlled by this controller
 */
public class AbstractDataActivityController<T> extends AbstractController {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The set of activeDataItems data items.
     */
    protected final HashSet<T> activeDataItems = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Returns a set of currently active data items.
     * <p>
     * When calling outside EDT, the programmer should create a new copy before passing the result to a separate thread
     * as this is not "thread safe" and can cause {@code java.util.ConcurrentModificationException}.
     *
     * @return the set of activeDataItems data items
     */
    public HashSet<T> getActiveDataItems() {
        return activeDataItems;
    }

    /**
     * Determines whether a given data item is activeDataItems.
     *
     * @param item the data item to checks
     *
     * @return {@code true} if data item is activeDataItems, {@code false} otherwise
     */
    public boolean isActive(T item) {
        return activeDataItems.contains(item);
    }

    /**
     * Counts currently activeDataItems data items.
     *
     * @return the number of currently activeDataItems data items
     */
    public int getActiveDataItemsCount() {
        return activeDataItems.size();
    }

    /**
     * Returns one of the active data items. Since the data items are stored using a {@link HashSet}, the returned data
     * item will be chosen more or less randomly.
     *
     * @return one of the activeDataItems data item or {@code null} if there is no activeDataItems data item
     */
    public T getFirstActiveDataItem() {
        return activeDataItems.isEmpty() ? null : activeDataItems.iterator().next();
        //return activeDataItems.stream().findFirst().get();
    }
}
