package cz.caver.visualization.properties.basic;

import com.caversoft.color.Color;
import cz.caver.visualization.dataitem.interfaces.IAreaDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The definition of an area property for any {@link IAreaDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AreaProperty extends QuantitativeProperty_OLD<IAreaDataItem> {

    /**
     * Constructs an area property with default colors (min = black, max = [255,
     * 100, 0]).
     */
    public AreaProperty() {
        super(new Color(0, 0, 0), new Color(255, 100, 0));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return "AREA [Å²]";
    }

    /**
     * {@inheritDoc}
     * <p>
     * The property value is simply obtained from the data item.
     */
    @Override
    public double computeValue(IAreaDataItem dataItem) {
        return dataItem.getArea();
    }
}
