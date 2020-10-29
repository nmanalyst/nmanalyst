package cz.caver.visualization.properties.basic;

import cz.caver.visualization.dataitem.AggregatedDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * Defines a number of merged items inside any {@link AggregatedDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MergedItemsCountProperty extends QuantitativeProperty_OLD<AggregatedDataItem> {

    /**
     * Constructs a new 2-colored, non-cacheable quantitative property with
     * default colors.
     */
    public MergedItemsCountProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The property value is computed from the dataset size.
     */
    @Override
    public double computeValue(AggregatedDataItem dataItem) {
        return dataItem.size();
    }
}
