package cz.caver.visualization.properties.basic;

import com.caversoft.color.Color;
import cz.caver.visualization.dataitem.interfaces.IResidueDataItem;
import cz.caver.visualization.dataitem.interfaces.IResidueSequenceDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The definition of a residue sequence property for {@link IResidueDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ResidueSequenceProperty extends QuantitativeProperty_OLD<IResidueSequenceDataItem> {

    /**
     * Constructs a new residue ranking property with default values.
     */
    public ResidueSequenceProperty() {
        super(Color.randomBright(), Color.randomBright());
    }

    /**
     * {@inheritDoc}
     * <p>
     * The residue sequence number is simply obtained from the data item.
     */
    @Override
    public double computeValue(IResidueSequenceDataItem dataItem) {
        return dataItem.getSequenceNumber();
    }

}
