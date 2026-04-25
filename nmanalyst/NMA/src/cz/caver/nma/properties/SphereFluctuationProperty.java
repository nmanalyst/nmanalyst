package cz.caver.nma.properties;

import com.caversoft.color.Color;
import cz.caver.nma.INMADataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 *
 * @author pierreb
 */
public class SphereFluctuationProperty extends QuantitativeProperty_OLD<INMADataItem> {

    public SphereFluctuationProperty() throws IllegalArgumentException {
        super(new Color("#FFFFFF"), new Color("#FFFFFF"), new Color("#A50F15"));
    }

    @Override
    public double computeValue(INMADataItem dataItem) {
        return dataItem.getSphereFluctuation();
    }

}
