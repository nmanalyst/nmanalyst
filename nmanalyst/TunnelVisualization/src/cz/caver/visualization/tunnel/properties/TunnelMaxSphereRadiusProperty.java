package cz.caver.visualization.tunnel.properties;

import com.caversoft.color.Color;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.tunnel.aam.data.AnimoAminoMinerDataItem;

/**
 * The definition of a maximum sphere radius property for
 * {@link AnimoAminoMinerDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelMaxSphereRadiusProperty extends QuantitativeProperty_OLD<AnimoAminoMinerDataItem> {

    /**
     * Constructs a new maximum tunnel radius property with default values.
     */
    public TunnelMaxSphereRadiusProperty() {
        super(new Color(77, 77, 77), new Color(254, 178, 76));
    }

    /**
     * {@inheritDoc}
     * <p>
     * The maximum sphere radius is simply obtained from the data item.
     *
     * @param dataItem {@inheritDoc}
     * @return {@inheritDoc}
     */
    @Override
    public double computeValue(AnimoAminoMinerDataItem dataItem) {
        return dataItem.getMaxSphereRadius();
    }
}
