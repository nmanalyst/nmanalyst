package cz.caver.visualization.newAPI.filter;

/**
 * The enum describing various filter operations.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public enum FilterOperation {
    REMOVE("Remove"),
    REMOVE_COMPLEMENT("Remove complement"),
    ADD("Add"),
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
