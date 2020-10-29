package cz.caver.visualization.properties.basic;

import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The definition of an unique ID property for any {@link IDataItem_OLD}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DataItemIDProperty extends CategoricalProperty_OLD<IDataItem_OLD> {

    /**
     * Constructs an ID property with random colors.
     */
    public DataItemIDProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The unique data item ID is simply obtained from the data item.
     */
    @Override
    public String computeValue(IDataItem_OLD dataItem) {
        return dataItem.getDataItemID();
    }
}
