package cz.caver.visualization.properties.spatial;

import com.caversoft.color.Color;
import cz.caver.visualization.dataitem.interfaces.IPositionDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The definition of a position property (X coordinate) for any
 * {@link IPositionDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PositionXProperty extends QuantitativeProperty_OLD<IPositionDataItem> {

    /**
     * Constructs a position X property with random colors.
     */
    public PositionXProperty() {
        super(Color.randomBright(), Color.randomBright(), true);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The property value is simply obtained from the data item.
     */
    @Override
    public double computeValue(IPositionDataItem dataItem) {
        return dataItem.getPosition().x;
    }
}
