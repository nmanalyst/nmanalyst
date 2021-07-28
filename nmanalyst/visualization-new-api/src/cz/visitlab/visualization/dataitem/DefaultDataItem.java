package cz.visitlab.visualization.dataitem;

import cz.visitlab.core.events.NotificationBroadcasterAdapter;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.PropertyController;
import cz.visitlab.visualization.properties.PropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import cz.visitlab.visualization.properties.values.BindablePropertyValue;
import cz.visitlab.visualization.properties.values.CategoricalValue;
import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.properties.values.ScalarValue;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Set;
import java.util.function.Supplier;
import lombok.NonNull;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

/**
 * The default implementation of {@link IDataItem} that can be used as a base class for all data items.
 *
 * Additionally any class implementing {@link IDataItemEventListener} can register for receiving notification about the
 * data item changes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultDataItem extends NotificationBroadcasterAdapter implements IDataItem {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The set of properties (keys) describing this data item together with their values.
     */
    protected final HashMap<IPropertyID, PropertyValue> propertyValues = new HashMap<>();

    /**
     * The precomputed hash code to speed up the rendering.
     * <p>
     * TODO: possibly remove this when we get rid of the data snapshoting in multi-chart layout.
     */
    //protected int hashCode;
    /**
     * The flag that can be used to prevent hash code updates. The primary use case is to prevent multiple hash code
     * updates when adding multiple property values at the same time. Note that when you use this flag you should also
     * disable the notifications and fire the notification manually after.
     */
    //protected boolean canUpdateHashCode = true;
//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link DefaultDataItem} described by the {@link PropertyID.ID}.
     * <p>
     * DEPRECAED DESCRIPTION: Constructs a new {@link DefaultDataItem} that will be described by the specified
     * collection of properties. The property values will be initialized to default values.
     */
    public DefaultDataItem() {
        // Sets the default properties and their values.
        setPropertyValue(SpecialPropertyID.ID, String.valueOf(getClass().getSimpleName() + "_" + System.identityHashCode(this)));
        setPropertyValue(SpecialPropertyID.CLASS, String.valueOf(getClass().getSimpleName()));

        // Adds the properties defined by the arguments.
        /*for (IPropertyID property : propertyIDs) {
            Objects.requireNonNull(property, "At least one of the property IDs was null.");
            this.properties.put(property, propertyController.getProperty(property).getDefaultValue());
        }*/
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * A convenience method that takes double value and creates a {@link ScalarValue} that is then stored using
     * {@link #setPropertyValue} method.
     *
     * @param property the property which value should be set
     * @param value    the new value to be set
     */
    public void setPropertyValue(@NonNull IPropertyID property, double value) {
        setPropertyValue(property, new ScalarValue(value));
    }

    /**
     * A convenience method that takes string value and creates a {@link CategoricalValue} that is then stored using
     * {@link #setPropertyValue} method.
     *
     * @param property the property which value should be set
     * @param value    the new value to be set
     *
     * @throws IllegalArgumentException if the {@code value} is an empty string
     */
    public void setPropertyValue(@NonNull IPropertyID property, @NonNull String value) {
        setPropertyValue(property, new CategoricalValue(Assert.nonEmpty(value, "value")));
    }

    /**
     * A convenience method that takes any Supplier<?> and creates a {@link BindablePropertyValue} that is then stored
     * using {@link #setPropertyValue} method.
     *
     * @param property the property which value should be set
     * @param value    the new value to be set
     */
    public void bindPropertyValue(IPropertyID property, Supplier<?> value) {
        setPropertyValue(property, new BindablePropertyValue(value));
    }

    /**
     * Generates a new {@link HashCodeBuilder} builder using the property values.
     * <p>
     * TODO: Note that the hash code is updated only if {@link #canUpdateHashCode} is {@code true}.
     */
//    protected void updateHashCode() {
//        HashCodeBuilder builder = new HashCodeBuilder();
//        for (IPropertyID property : getProperties()) {
//            builder.append(getPropertyValue(property));
//        }
//        this.hashCode = builder.toHashCode();
//    }
//==============================================================================
// IDataItem
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The returned set is an unmodifiable set.
     */
    @Override
    public Set<IPropertyID> getProperties() {
        return Collections.unmodifiableSet(propertyValues.keySet());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasProperty(@NonNull IPropertyID property) {
        return getProperties().contains(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasProperties(Collection<IPropertyID> properties) {
        for (IPropertyID property : properties) {
            if (!hasProperty(property)) {
                return false;
            }
        }
        return true;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if the data item does not posses the requested property
     */
    @Override
    public PropertyValue getPropertyValue(@NonNull IPropertyID property) {
        if (!hasProperty(property)) {
            throw new IllegalArgumentException("The data item (" + getClass().getSimpleName() + ") does not posses the requested property ('" + property + "').");
        }
        return this.propertyValues.get(property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setPropertyValue(@NonNull IPropertyID property, @NonNull PropertyValue value) {
        propertyValues.put(property, value);
//        updateHashCode();
        IDataItemEventListener.fireDataItemPropertyChanged(this, property);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getToolTipText() {
        StringBuilder string = new StringBuilder("<HTML>");

        getProperties().forEach((property) -> {

            int VALUE_LIMIT = 50;
            String propertyValue = getPropertyValue(property).stringValue();

            string.append("<i>").append(PropertyController.getDefault().getProperty(property).getName()).append(": ");

            if (propertyValue.length() > VALUE_LIMIT) {
                string.append(propertyValue.substring(0, VALUE_LIMIT)).append("...[update settings to see more]"); // TODO actually put VALUE_LIMIT to settings
            } else {
                string.append(getPropertyValue(property).stringValue());
            }

            string.append("</i><BR>");
        });
        string.append("</HTML>");
        return string.toString();
    }
//==============================================================================
// Object
//==============================================================================

    /**
     * {@inheritDoc}
     * <p>
     * The string is generated using the property values.
     */
    @Override
    public String toString() {
        return this.propertyValues.toString();
    }

//    /**
//     * {@inheritDoc}
//     * <p>
//     * The two data items are considered to be the same if they have the same {@link #propertyValues}.
//     */
//    @Override
//    public boolean equals(Object obj) {
//        return CodeUtils.equalsBuilder(this, obj, () -> {
//            DefaultDataItem rhs = (DefaultDataItem) obj;
//            if (rhs.getProperties().size() != getProperties().size()) {
//                return new EqualsBuilder().append(true, false); // returns a builder that always return false
//            }
//            EqualsBuilder builder = new EqualsBuilder();
//            for (IPropertyID property : getProperties()) {
//                builder.append(getPropertyValue(property), rhs.getPropertyValue(property));
//            }
//            return builder;
//        });
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The hash code is computed using the {@link #propertyValues}.
//     *
//     * @see #updateHashCode()
//     */
//    @Override
//    public int hashCode() {
//        return hashCode;
//    }
    /**
     * {@inheritDoc}
     * <p>
     * The two data items are considered to be the same if they have the same {@link #propertyValues}.
     */
    @Override
    public boolean equals(Object obj) {
        return CodeUtils.equalsBuilder(this, obj, () -> {
            DefaultDataItem rhs = (DefaultDataItem) obj;
            return new EqualsBuilder()
                    .append(this.propertyValues, rhs.propertyValues);
        });
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hashcode is computed using the {@link #propertyValues}.
     */
    @Override
    public int hashCode() {
        return new HashCodeBuilder()
                .append(this.propertyValues)
                .toHashCode();

    }
}
