package cz.caver.visualization.tunnel.properties;

import com.caversoft.color.Color;
import cz.caver.visualization.dataitem.interfaces.IResidueDataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.tunnel.aam.data.TunnelLiningResidueDataItem;

/**
 * The definition of a residue ranking property for {@link IResidueDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ResidueInfluenceProperty extends QuantitativeProperty_OLD<TunnelLiningResidueDataItem> {

    /**
     * Constructs a new residue ranking property with default values.
     */
    public ResidueInfluenceProperty() {
        super(new Color(77, 77, 77), new Color(254, 178, 76));
    }

    /**
     * {@inheritDoc}
     * <p>
     * The priority is compute as a number of indices where the residue is
     * presented over the whole simulation time.
     *
     * @param dataItem {@inheritDoc}
     * @return {@inheritDoc}
     */
    @Override
    public double computeValue(TunnelLiningResidueDataItem dataItem) {
        float indluence = 0;
        for (int keyframe : dataItem.getLocationKeyframes()) {
            indluence += dataItem.getSphereIndices(keyframe).size();
        }
        return indluence;
    }
}
