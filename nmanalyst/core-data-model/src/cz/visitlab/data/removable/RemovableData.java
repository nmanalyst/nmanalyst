package cz.visitlab.data.removable;

/**
 * The default implementation of {@link IRemovableData} interface.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class RemovableData implements IRemovableData {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The flag marking this structure as being removed from the Analyst.
     */
    private boolean removed = false;

//==============================================================================
// IRemovableData
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isMarkedAsRemoved() {
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void markedAsRemoved() {
        removed = true;
    }
}
