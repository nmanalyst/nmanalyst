package cz.visitlab.visualization.filter;

import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.properties.IPropertyID;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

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
     * @param operation the filter operation type
     */
    public PropertyFilter(IPropertyID property, FilterOperation operation) {
        super(FilterType.PROPERTY, operation);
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

//==============================================================================
// Object
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The two property filters are considered to be the same if {@link Filter#equals(Object)} returns {@code true} and
     * they represent the same {@link #property}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            PropertyFilter rhs = (PropertyFilter) obj;
            return new EqualsBuilder()
                    .appendSuper(super.equals(obj))
                    .append(this.property, rhs.property);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link Filter#hashCode()} and {@link #property}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .appendSuper(super.hashCode())
                .append(this.property)
                .toHashCode();

    }
}
