package cz.visitlab.visualization.filter;

/**
 * The enum describing various filter operations.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public enum FilterOperation {
    /**
     * The filter operation that will remove items satisfying a filter.
     */
    REMOVE("Remove"),
    /**
     * The filter operation that will remove items NOT satisfying a filter.
     */
    REMOVE_COMPLEMENT("Remove complement"),
    /**
     * The filter operation that will add items satisfying a filter.
     */
    ADD("Add"),
    /**
     * The filter operation that will prevent items satisfying a filter from removing.
     */
    FIX("Fix");

//==============================================================================
// Variables
//==============================================================================
    /**
     * The human readable name of an operation.
     */
    private final String name;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link FilterOperrationType} with a human readable name.
     *
     * @param name the name
     */
    private FilterOperation(String name) {
        this.name = name;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns a human readable name of the operation type.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }

}
