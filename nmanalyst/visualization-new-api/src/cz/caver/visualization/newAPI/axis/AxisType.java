package cz.caver.visualization.newAPI.axis;

/**
 * The enum describing possible types for axes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public enum AxisType {
    HORIZONTAL("Horizontal"),
    VERTICAL("Vertical"),
    CIRCULAR("Circular");

//==============================================================================
// Variables
//==============================================================================
    /**
     * The human readable name of the orientation.
     */
    private final String name;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AxisOrientation} with a human readable name.
     *
     * @param name the name
     */
    private AxisType(String name) {
        this.name = name;
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns a human readable name of the orientation.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }
}
