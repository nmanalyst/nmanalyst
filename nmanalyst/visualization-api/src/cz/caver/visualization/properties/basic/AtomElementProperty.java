package cz.caver.visualization.properties.basic;

import cz.caver.visualization.data.molecule.AtomDataItem;
import cz.caver.visualization.properties.CategoricalProperty_OLD;

/**
 * The definition of an element property for any {@link AtomDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AtomElementProperty extends CategoricalProperty_OLD<AtomDataItem> {

    /**
     * Constructs an atom element property with default values.
     */
    public AtomElementProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The element is obtained from the atom type.
     */
    @Override
    public String computeValue(AtomDataItem dataItem) {
        return dataItem.getAtom().getType().getName();
    }
}
