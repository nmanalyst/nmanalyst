package cz.visitlab.visualization.filter;

/**
 * The enum defining various filter types.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public enum FilterType {

//==============================================================================
// Enum
//==============================================================================
    /**
     * Indicates that a filter is of system type.
     */
    SYSTEM("System Filter"),
    /**
     * Indicates that a filter is filtering a single item type.
     */
    SINGLE("Single Item"),
    /**
     * Indicates that a filter is filtering a selection of items.
     */
    SELECTION("Selection"),
    /**
     * Indicates that a filter is filtering items based on a property.
     */
    PROPERTY("Property");

//==============================================================================
// Variables
//==============================================================================    
    /**
     * The human readable name of the filter type.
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
     * Returns a human readable name of this filter type.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }
}
