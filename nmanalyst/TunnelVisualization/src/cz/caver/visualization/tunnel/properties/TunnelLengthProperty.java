package cz.caver.visualization.tunnel.properties;

import com.caversoft.color.Color;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.tunnel.aam.data.AnimoAminoMinerDataItem;

/**
 * The definition of a tunnel length property for
 * {@link AnimoAminoMinerDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelLengthProperty extends QuantitativeProperty_OLD<AnimoAminoMinerDataItem> {

    /**
     * Constructs a new residue ranking property with default values.
     */
    public TunnelLengthProperty() {
        super(new Color(77, 77, 77), new Color(254, 178, 76));
    }

    /**
     * {@inheritDoc}
     * <p>
     * The tunnel length is simply obtained from the data item.
     *
     * @param dataItem {@inheritDoc}
     * @return {@inheritDoc}
     */
    @Override
    public double computeValue(AnimoAminoMinerDataItem dataItem) {
        return dataItem.getTunnelLength();
    }
}
