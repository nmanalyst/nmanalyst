package cz.caver.visualization.newAPI.filter;

import cz.caver.visualization.newAPI.properties.IPropertyID;

/**
 * The base class for all property filters that can filter data items based on a specific property.
 *
 * @author <a href="mailto:author03@nmanalyst.invalid">Katarína Furmanová</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class PropertyFilter extends Filter {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property associated with this filter.
     */
    protected final IPropertyID property;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link PropertyFilter} associated to a specific property.
     *
     * @param property  the associated property
     * @param type      the filter type
     * @param operation the filter operation type
     */
    public PropertyFilter(IPropertyID property, FilterType type, FilterOperation operation) {
        super(type, operation);
        this.property = property;
    }

//==============================================================================
// Getters & Setters
//============================================================================== 
    /**
     * Returns the associated property.
     *
     * @return the property
     */
    public IPropertyID getProperty() {
        return property;
    }
}
