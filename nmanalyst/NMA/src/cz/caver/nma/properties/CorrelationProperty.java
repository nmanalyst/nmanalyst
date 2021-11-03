package cz.caver.nma.properties;

import com.caversoft.color.Color;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The NMA correlation property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CorrelationProperty extends QuantitativeProperty_OLD<CorrelationDataItem> {

    /**
     * Constructs a NMA correlation property.
     */
    public CorrelationProperty() {
        super(Color.BLUE, Color.WHITE, Color.RED);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double computeValue(CorrelationDataItem item) {
        return item.getCorrelation();
    }

}
