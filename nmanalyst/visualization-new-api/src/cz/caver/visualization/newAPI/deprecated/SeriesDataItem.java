package cz.caver.visualization.newAPI.deprecated;

import cz.caver.visualization.newAPI.dataitem.DefaultDataItem;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.PropertyID;
import org.apache.commons.lang3.ArrayUtils;

/**
 * The extension of {@link DefaultDataItem} that provides support for rendering series.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SeriesDataItem extends DefaultDataItem {

    /**
     * Constructs a new {@link SeriesDataItem} that will be described by the specified collection of properties. The
     * property values will be initialized to default values.
     *
     * @param seriesID the identifier of a series this data item belongs to - TODO allow data items to belong to
     * multiple data series
     * @param propertyIDs the collection of properties describing this data item
     */
    public SeriesDataItem(String seriesID, IPropertyID... propertyIDs) {
        //super(ArrayUtils.addAll(new IPropertyID[]{PropertyID.SERIES_ID}, propertyIDs));
        //setCategoricalValue(PropertyID.SERIES_ID, seriesID);
    }

}
