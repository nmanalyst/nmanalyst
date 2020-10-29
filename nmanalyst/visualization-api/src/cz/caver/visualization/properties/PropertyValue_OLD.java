package cz.caver.visualization.properties;

import java.util.Objects;

/**
 * The wrapper for a property value.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PropertyValue_OLD implements Comparable<PropertyValue_OLD> {

    /**
     * The public enum identifying a data type of this property value.
     */
    public enum PropertyValueType {
        QUANTITATIVE,
        CATEGORICAL
    }

    /**
     * The data type of this property value.
     */
    private final PropertyValueType type;
    /**
     * The numerical representation of the property value (if applicable).
     */
    private Double numericValue = Double.NaN;
    /**
     * The categorical representation of the property value (if applicable).
     */
    private String categoryValue = "";

    /**
     * Constructs a new quantitative property value.
     *
     * @param value the value
     */
    public PropertyValue_OLD(double value) {
        this.type = PropertyValueType.QUANTITATIVE;
        this.numericValue = value;
    }

    /**
     * Constructs a new categorical property value.
     *
     * @param value the value
     */
    public PropertyValue_OLD(String value) {
        this.type = PropertyValueType.CATEGORICAL;
        this.categoryValue = value;
    }

    /**
     * Returns a representation of the property value as double. Returns Double.NaN for categorical values.
     *
     * @return the property value
     */
    public Double doubleValue() {
        return numericValue;
    }

    /**
     * Returns a representation of the property value as string. The quantitative property values are casted to string.
     *
     * @return the property value
     */
    public String stringValue() {
        switch (type) {
            case CATEGORICAL:
                return categoryValue;
            case QUANTITATIVE:
                return numericValue.toString();
            default:
                return "ERROR";
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The property values are compared either based on the numerical values if they are both quantitative or string values otherwise.
     */
    @Override
    public int compareTo(PropertyValue_OLD other) {
        if (this.type == PropertyValueType.QUANTITATIVE && other.type == PropertyValueType.QUANTITATIVE) {
            return this.doubleValue().compareTo(other.doubleValue());
        }
        return this.stringValue().compareTo(other.stringValue());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        int hash = 5;
        hash = 89 * hash + Objects.hashCode(this.type);
        hash = 89 * hash + Objects.hashCode(this.numericValue);
        hash = 89 * hash + Objects.hashCode(this.categoryValue);
        return hash;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final PropertyValue_OLD other = (PropertyValue_OLD) obj;
        if (!Objects.equals(this.categoryValue, other.categoryValue)) {
            return false;
        }
        if (this.type != other.type) {
            return false;
        }
        if (!Objects.equals(this.numericValue, other.numericValue)) {
            return false;
        }
        return true;
    }

}
