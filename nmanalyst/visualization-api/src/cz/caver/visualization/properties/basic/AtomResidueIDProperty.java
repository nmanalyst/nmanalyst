package cz.caver.visualization.properties.basic;

import cz.caver.visualization.data.molecule.AtomDataItem;
import cz.caver.visualization.properties.CategoricalProperty_OLD;

/**
 * The definition of a residue ID property for any {@link AtomDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AtomResidueIDProperty extends CategoricalProperty_OLD<AtomDataItem> {

    /**
     * Constructs an atom residue ID property with default values.
     */
    public AtomResidueIDProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     * <p>
     * The residue ID is obtained from the corresponding primary residue object.
     */
    @Override
    public String computeValue(AtomDataItem dataItem) {
        return dataItem.getAtom().getResidue().getSequenceIdef();
    }
}
