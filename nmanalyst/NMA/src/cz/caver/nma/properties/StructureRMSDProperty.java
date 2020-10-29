package cz.caver.nma.properties;

import com.caversoft.color.Color;
import cz.caver.nma.INMADataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

public class StructureRMSDProperty extends QuantitativeProperty_OLD<INMADataItem> {

    public StructureRMSDProperty() throws IllegalArgumentException {
        super( Color.RED, Color.WHITE, Color.BLUE);
    }

    @Override
    public double computeValue(INMADataItem dataItem) {
        return dataItem.getStructRMSD();
    }

}
