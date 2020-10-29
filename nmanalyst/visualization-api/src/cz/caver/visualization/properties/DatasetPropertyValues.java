package cz.caver.visualization.properties;

import com.caversoft.core.utilities.CodeUtils;
import java.util.Set;
import org.jfree.data.Range;

/**
 * This class stores some property values aggregated over a dataset. The main
 * purpose of this class is to store the needed values for each dataset
 * separately and to make the code little bit easier to read.
 * <p>
 * TODO: consider merging into {@link GenericProperty} and create several
 * instances of a property object.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DatasetPropertyValues {

    /**
     * The property which values are aggregated in this object.
     */
    public final GenericProperty property;
    /**
     * The flag determining whether a property can be used to filter data items.
     */
    public boolean isFilter = false;
    /**
     * The min/max range of property values for all data items (applicable only
     * for quantitative properties).
     */
    public Range range = null;
    /**
     * The min/max range of property values for visible data items (applicable
     * only for quantitative properties).
     */
    public Range visibleRange = null;
    /**
     * The set of categorical property values for all data items (applicable
     * only for categorical properties).
     */
    public Set<String> categoricalValues = null;
    /**
     * The set of categorical property values for visible data items (applicable
     * only for categorical properties).
     */
    public Set<String> visibleCategoricalValues = null;
    /**
     * The range filter values. If {@link #isRangeFilterInverted} is {@code true}
     * the values inside this range should be visible; otherwise (i.e., if
     * {@link #isRangeFilterInverted} is {@code false}) the values outside this
     * range should be visible.
     */
    public Range rangeFilter = null;
    /**
     * The categorical filter values.
     */
    public Set<String> categoricalFilter = null;
    /**
     * The flag determining whether the range of filter values should be
     * considered to be inverted. The inverted range means that the valid
     * property values are the ones outside the stored range.
     */
    public boolean isRangeFilterInverted = false;

    /**
     * Constructs a new storage for property values.
     *
     * @param property the corresponding property
     * @throws IllegalArgumentException if {@code property} is {@code null}
     */
    public DatasetPropertyValues(GenericProperty property) throws IllegalArgumentException {
        this.property = CodeUtils.requireNonNull(property, "property");
    }

    /**
     * Inverts the current value of the flag determining whether the range of
     * filter values should be considered to be inverted.
     *
     */
    public void invertFilterThreshold() {
        isRangeFilterInverted = !isRangeFilterInverted;
    }

//    /**
//     * Returns the  min/max range of property values for all data items.
//     *
//     * @return the  range of property values; can be {@code null}
//     */
//    public Range getRange() {
//        return range;
//    }
//    /**
//     * Sets a new  min/max range of property values for all data items.
//     *
//     * @param range the new range of property values to be ; can be
//     * {@code null}
//     */
//    public void setRange(Range range) {
//        this.range = range;
//    }
//
//    /**
//     * Returns the  min/max range of property values for visible data
//     * items.
//     *
//     * @return the  range of property values; can be {@code null}
//     */
//    public Range getVisibleRange() {
//        return visibleRange;
//    }
//
//    /**
//     * Sets a new  min/max range of property values for visible data
//     * items.
//     *
//     * @param range the new range of property values to be ; can be
//     * {@code null}
//     */
//    public void setVisibleRange(Range range) {
//        this.visibleRange = range;
//    }
//
//    /**
//     * Returns the  set of categorical property values for all data items.
//     *
//     * @return the  set of categorical property values; can be
//     * {@code null}
//     */
//    public Set<String> getCategoricalValues() {
//        return categoricalValues;
//    }
//
//    /**
//     * Sets a new  set of categorical property values for all data items.
//     *
//     * @param categoricalValues the new categorical values to be ; can be
//     * {@code null}
//     */
//    public void setCategoricalValues(Set<String> categoricalValues) {
//        this.categoricalValues = categoricalValues;
//    }
//    
//    /**
//     * Returns the  set of categorical property values for visible data items.
//     *
//     * @return the  set of categorical property values; can be
//     * {@code null}
//     */
//    public Set<String> getCategoricalValues() {
//        return categoricalValues;
//    }
//
//    /**
//     * Sets a new  set of categorical property values for visible data items.
//     *
//     * @param categoricalValues the new categorical values to be ; can be
//     * {@code null}
//     */
//    public void setCategoricalValues(Set<String> categoricalValues) {
//        this.categoricalValues = categoricalValues;
//    }
//
//    /**
//     * Returns the  range of filter values.
//     *
//     * @return the range of filter values
//     */
//    public Range getFilterRange() {
//        return rangeFilter;
//    }
//
//    /**
//     * Sets a new  range of filter values.
//     *
//     * @param rangeFilter the new range of filter values to be set
//     * @throws IllegalArgumentException if {@code range} is {@code null}.
//     */
//    public void setFilterRange(Range rangeFilter) throws IllegalArgumentException {
//        this.rangeFilter = CodeUtils.checkNull(rangeFilter, "rangeFilter");
//    }
//
//    /**
//     * Returns the  flag determining whether the range of filter values
//     * should be considered to be inverted. The inverted range means that the
//     * valid property values are the ones outside the stored range.
//     *
//     * @return {@code true} if the flag filter range is inverted; {@code false}
//     * otherwise
//     */
//    public boolean hasInvertedFilterRange() {
//        return inverted;
//    }
//
}
