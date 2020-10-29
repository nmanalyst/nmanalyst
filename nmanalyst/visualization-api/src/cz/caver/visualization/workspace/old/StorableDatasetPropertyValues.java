package cz.caver.visualization.workspace.old;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.DatasetPropertyValues;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.Optional;
import java.util.Set;

/**
 * The storable counterpart of an {@link DatasetPropertyValue}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "cbd9e0b3-3de0-4a39-aa2f-5b6d06f47f8e",
        fieldOrder = {"propertyID", "rangeFilterMin", "rangeFilterMax", "categoricalFilter", "isRangeFilterInverted"})
public class StorableDatasetPropertyValues {

    /**
     * The ID of a property whose dataset related values are stored in this
     * storable object.
     */
    @XStreamAlias("propertyID")
    public IPropertyID propertyID;
    /**
     * The stored min value of the range filter values.
     */
    @XStreamAlias("rangeFilterMin")
    public Optional<Double> rangeFilterMin = Optional.empty();
    /**
     * The stored max value of the range filter values.
     */
    @XStreamAlias("rangeFilterMap")
    public Optional<Double> rangeFilterMax = Optional.empty();
    /**
     * The stored categorical filter values.
     */
    @XStreamAlias("categoricalFilter")
    public Optional<Set<String>> categoricalFilter = Optional.empty();

    /**
     * The stored flag determining whether the range of filter values should be
     * considered to be inverted.
     */
    @XStreamAlias("isRangeFilterInverted")
    public boolean isRangeFilterInverted;

    /**
     * An empty constructor used for deserialization.
     */
    public StorableDatasetPropertyValues() {
    }

    /**
     * Constructs a new storable object by extracting values from a given
     * {@link DatasetPropertyValues} object.
     *
     * @param propertyValues the property values to be stored
     */
    public StorableDatasetPropertyValues(DatasetPropertyValues propertyValues) {
        propertyID = PropertyController_OLD.getDefault().getIdentifier(propertyValues.property);
        if (propertyValues.rangeFilter != null) {
            rangeFilterMin = Optional.of(propertyValues.rangeFilter.getLowerBound());
            rangeFilterMax = Optional.of(propertyValues.rangeFilter.getUpperBound());
        }
        if (propertyValues.categoricalFilter != null) {
            categoricalFilter = Optional.of(propertyValues.categoricalFilter);
        }
        isRangeFilterInverted = propertyValues.isRangeFilterInverted;
    }

}
