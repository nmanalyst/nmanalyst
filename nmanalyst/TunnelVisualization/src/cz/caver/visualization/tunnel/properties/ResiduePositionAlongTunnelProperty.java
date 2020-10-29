package cz.caver.visualization.tunnel.properties;

import com.caversoft.color.Color;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataItem;

/**
 * The definition of a residue position along the tunnel for any
 * {@link TunnelLiningResidueDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ResiduePositionAlongTunnelProperty extends QuantitativeProperty_OLD<TunnelLiningResidueDataItem> {

    /**
     * Constructs a new residue position along the tunnel property with default
     * values.
     */
    public ResiduePositionAlongTunnelProperty() {
        super(new Color(77, 77, 77), new Color(254, 178, 76));
    }

    /**
     * {@inheritDoc}
     * <p>
     * The residue position is computed as minimum distance over time.
     * <p>
     * TODO: change from sphere index to the real distance
     *
     * @param dataItem {@inheritDoc}
     * @return {@inheritDoc}
     */
    @Override
    public double computeValue(TunnelLiningResidueDataItem dataItem) {
        int minimum = Integer.MAX_VALUE;
        for (int keyframe : dataItem.getLocationKeyframes()) {
            for (int index : dataItem.getSphereIndices(keyframe)) {
                if (minimum > index) {
                    minimum = index;
                }
            }
        }
        return minimum;
    }
}
