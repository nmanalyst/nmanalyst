package cz.visitlab.core.controller;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;

/**
 * The abstract controller providing common functionality for controlling the data.
 * <p>
 * Note that a proper @ServiceProvider(service = XXX.class) annotation has to be still defined in the extending class.
 *
 * @param <T> the type of the data items whose activity can be controlled by this controller
 */
public class AbstractDataController<T> extends AbstractController {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The set of active data items.
     */
    protected final HashSet<T> activeDataItems = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractDataController} with a single asynchronous request allowed to run at a time.
     */
    protected AbstractDataController() {
        this(1);
    }

    /**
     * Constructs a new {@link AbstractDataController} with defined amount of asynchronous requests allowed to run in
     * parallel.
     *
     * @param throughtput the maximal number of asynchronous requests allowed to run in parallel
     */
    protected AbstractDataController(int throughtput) {
        super(throughtput);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns a set of currently active data items.
     * <p>
     * When calling outside EDT, the programmer should create a new copy before passing the result to a separate thread
     * as this is not "thread safe" and can cause {@code java.util.ConcurrentModificationException}.
     *
     * @return the set of active data items
     */
    public HashSet<T> getActiveDataItems() {
        return activeDataItems;
    }

    /**
     * Determines whether a given data item is active.
     *
     * @param item the data item to checks
     *
     * @return {@code true} if data item is active, {@code false} otherwise
     */
    public boolean isActive(T item) {
        return activeDataItems.contains(item);
    }

    /**
     * Counts currently active data items.
     *
     * @return the number of currently active data items
     */
    public int getActiveDataItemsCount() {
        return activeDataItems.size();
    }

    /**
     * Returns one of the active data items. Since the data items are stored using a {@link HashSet}, the returned data
     * item will be chosen more or less randomly.
     *
     * @return one of the active data item or {@code null} if there is no active data item
     */
    public T getFirstActiveDataItem() {
        return activeDataItems.isEmpty() ? null : activeDataItems.iterator().next();
        //return activeDataItems.stream().findFirst().get();
    }

//==============================================================================
// DataItem Manipulation
//==============================================================================
    /**
     * Sets a specified data item as the only active one.
     *
     * @param item the data item to activate
     */
    public void setActiveDataItem(T item) {
        if (!activeDataItems.isEmpty()) {
            List<T> structuresToRemove = new ArrayList<>(activeDataItems);
            for (T str : structuresToRemove) {
                if (item != str) {
                    removeActiveDataItem(str);
                }
            }
        }
        addActiveDataItem(item);
    }

    /**
     * Activates a specified data item.
     *
     * @param item the data item to activate
     *
     * @return {@code true} if the set of active items changed as a result of this call; {@code false} otherwise
     */
    public boolean addActiveDataItem(T item) {
        return activeDataItems.add(item);
    }

    /**
     * Activates a collection of data items.
     *
     * @param items the items to activate
     *
     * @return {@code true} if the set of active items changed as a result of this call; {@code false} otherwise
     */
    public boolean addActiveDataItems(Collection<T> items) {
        return activeDataItems.addAll(items);
    }

    /**
     * Deactivates a specified collection of data items.
     *
     * @param items the collection of items to deactivate
     *
     * @return {@code true} if the set of active items changed as a result of this call; {@code false} otherwise
     */
    public boolean removeActiveDataItems(Collection<T> items) {
        return activeDataItems.removeAll(items);
    }

    /**
     * Deactivates a specified data item.
     *
     * @param item the data item to deactivate
     *
     * @return {@code true} if the set of active items changed as a result of this call; {@code false} otherwise
     */
    public boolean removeActiveDataItem(T item) {
        return activeDataItems.remove(item);
    }

    /**
     * Clears the list of active structures.
     *
     * @return {@code true} if the set of active items changed as a result of this call; {@code false} otherwise
     */
    public boolean clearActiveDataItems() {
        boolean result = activeDataItems.isEmpty();
        activeDataItems.clear();
        return result;
    }

}
