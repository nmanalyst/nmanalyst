package cz.visitlab.data.removable;

import cz.visitlab.data.IData;

/**
 * The interface defining functionality for all removable data.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IRemovableData extends IData {

//==============================================================================
// Interface Methods
//==============================================================================
    /**
     * Checks if the data is marked as removed.
     *
     * @return {@code true} if the data is being removed; {@code false} otherwise
     */
    public boolean isMarkedAsRemoved();

    /**
     * Marks the data as being removed.
     */
    public void markedAsRemoved();
}
