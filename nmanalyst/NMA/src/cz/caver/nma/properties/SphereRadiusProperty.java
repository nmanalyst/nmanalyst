package cz.caver.nma.properties;

import com.caversoft.color.Color;
import cz.caver.nma.INMADataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 *
 * @author pierreb
 */
public class SphereRadiusProperty extends QuantitativeProperty_OLD<INMADataItem> {

    public SphereRadiusProperty() throws IllegalArgumentException {
        super( new Color("#f7fcfd"), Color.WHITE, new Color("#00441b"));
    }

    @Override
    public double computeValue(INMADataItem dataItem) {
        return dataItem.getSphereRadius();
    }

}