package cz.caver.visualization.properties.basic;

import cz.caver.visualization.dataitem.interfaces.IStringDataItem;
import cz.caver.visualization.properties.CategoricalProperty_OLD;

/**
 * The definition of an alphabetical property for any {@link IStringDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AlphabeticalProperty extends CategoricalProperty_OLD<IStringDataItem> {

    /**
     * Constructs an alphabetical property with random colors.
     */
    public AlphabeticalProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The property value is simply obtained from the data item.
     */
    @Override
    public String computeValue(IStringDataItem dataItem) {
        return dataItem.getName();
    }
}
