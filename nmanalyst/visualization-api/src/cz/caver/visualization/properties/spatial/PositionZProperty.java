package cz.caver.visualization.properties.spatial;

import com.caversoft.color.Color;
import cz.caver.visualization.dataitem.interfaces.IPositionDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The definition of a position property (Z coordinate) for any
 * {@link IPositionDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PositionZProperty extends QuantitativeProperty_OLD<IPositionDataItem> {

    /**
     * Constructs a position Z property with random colors.
     */
    public PositionZProperty() {
        super(Color.randomBright(), Color.randomBright(), true);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The property value is simply obtained from the data item.
     */
    @Override
    public double computeValue(IPositionDataItem dataItem) {
        return dataItem.getPosition().z;
    }
}
