package cz.caver.nma.properties;

import cz.caver.nma.NMADataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The NMA amplitude property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SphereIdProperty extends QuantitativeProperty_OLD<NMADataItem> {

    /**
     * Constructs a NMA amplitude property.
     */
    public SphereIdProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double computeValue(NMADataItem item) {
        return item.getSphereId(item.getMode().getStructure());
    }

}
