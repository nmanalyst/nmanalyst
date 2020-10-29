package cz.caver.visualization.properties.basic;

import cz.caver.visualization.newAPI.DefaultColors;
import cz.caver.visualization.dataitem.interfaces.IHydrophobicityDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The definition of a hydrophobicity property for any
 * {@link IHydrophobicityDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class HydrophobicityProperty extends QuantitativeProperty_OLD<IHydrophobicityDataItem> {

    /**
     * Constructs a new hydrophobicity property with default values.
     */
    public HydrophobicityProperty() {
        super(DefaultColors.HYDROPHILIC, DefaultColors.HYDROPHOBICITY_NEUTRAL, DefaultColors.HYDROPHOBIC);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The hydrophobicity is simply obtained from the data item.
     */
    @Override
    public double computeValue(IHydrophobicityDataItem dataItem) {
        return dataItem.getHydrophobicity();
    }
}
