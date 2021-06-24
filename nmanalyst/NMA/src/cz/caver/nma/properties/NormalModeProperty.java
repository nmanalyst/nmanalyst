package cz.caver.nma.properties;

import cz.caver.nma.INMADataItem;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The NMA mode property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class NormalModeProperty extends QuantitativeProperty_OLD<INMADataItem> {

    /**
     * Constructs a NMA mode property.
     */
    public NormalModeProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double computeValue(INMADataItem dataItem) {
        return dataItem.getModeNumber();
    }

}
