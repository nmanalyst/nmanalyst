package cz.caver.nma.properties;

import com.caversoft.color.Color;
import cz.caver.nma.INMADataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 *
 * @author pierreb
 */
public class SphereRadiusChangeProperty extends QuantitativeProperty_OLD<INMADataItem> {

    public SphereRadiusChangeProperty() throws IllegalArgumentException {
        super(new Color("#4d9221"), new Color("#f7f7f7"), new Color("#c51b7d"));
        // Set the neutral value to 0.0, as "no change" is the neutral point for this property.
        // This value is interpreted by the ColorScale relative to its current lower/upper bounds.
        // Or, more directly if ColorScale uses an absolute neutral value after bounds are set:
        this.setNeutralValue(0.0); // This tells the underlying baseColorScale its neutral point.
    }

    @Override
    public double computeValue(INMADataItem dataItem) {
        return dataItem.getSphereRadiusChange();
    }

}
