package cz.caver.visualization.newAPI.filter;

/**
 * The enum defining various filter types.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public enum FilterType {
    SYSTEM("System Filter"),
    SINGLE("Single Item"),
    SELECTION("Selection"),
    RANGE("Range");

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
     * Constructs a new {@link FilterType} with a human readable name.
     *
     * @param name the name
     */
    private FilterType(String name) {
        this.name = name;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns a human readable name of the filter type.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }
}
