package cz.caver.visualization.properties.basic;

import com.caversoft.color.Color;
import cz.caver.visualization.dataitem.interfaces.ITimeDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The definition of a time property for any {@link ITimeDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TimeProperty extends QuantitativeProperty_OLD<ITimeDataItem> {

    /**
     * Constructs a time property with default values.
     */
    public TimeProperty() {
        super(new Color(0, 0, 0), new Color(255, 100, 0));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return "FRAME";
    }

    /**
     * {@inheritDoc}
     * <p>
     * The property value is simply obtained from the data item.
     */
    @Override
    public double computeValue(ITimeDataItem dataItem) {
        return dataItem.getKeyframe();
    }
}
