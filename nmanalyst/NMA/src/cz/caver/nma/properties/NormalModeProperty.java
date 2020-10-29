package cz.caver.nma.properties;

import cz.caver.nma.NMADataItem;
import cz.caver.visualization.properties.CategoricalProperty_OLD;

/**
 * The NMA mode property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class NormalModeProperty extends CategoricalProperty_OLD<NMADataItem> {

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
    public String computeValue(NMADataItem item) {
        if (item.getMode() != null) {
            return item.getMode().toString();
        } else if (item.getModeCombination() != null && !item.getModeCombination().getNmalist().isEmpty()) {
            return item.getModeCombination().getNmalist().toString();
        }
        return null;
    }

}
