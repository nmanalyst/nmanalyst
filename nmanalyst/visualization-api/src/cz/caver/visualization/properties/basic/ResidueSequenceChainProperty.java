package cz.caver.visualization.properties.basic;

import com.caversoft.color.Color;
import cz.caver.visualization.dataitem.interfaces.IResidueDataItem;
import cz.caver.visualization.dataitem.interfaces.IResidueSequenceChainDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The definition of a residue sequence property for {@link IResidueDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ResidueSequenceChainProperty extends QuantitativeProperty_OLD<IResidueSequenceChainDataItem> {

    /**
     * Constructs a new residue ranking property with default values.
     */
    public ResidueSequenceChainProperty() {
        super(Color.randomBright(), Color.randomBright());
    }

    @Override
    public double computeValue(IResidueSequenceChainDataItem item) {
        return item.getSequenceChainNumber();
    }

}
