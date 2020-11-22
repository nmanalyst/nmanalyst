package cz.caver.visualization.tunnel.molecollar.v2;

import cz.caver.visualization.newAPI.dataitem.ComposedDataItem;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataitem.molecule.ResidueDataItem;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
import cz.caver.visualization.newAPI.properties.values.BindablePropertyValue;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import cz.caver.visualization.tunnel.properties.AAMPropertyID;

/**
 * A data item storing the information about a position of a particular residue along a tunnel slice.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelSliceResidueDataItem extends ComposedDataItem {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link TunnelSliceResidueDataItem} from a residue and slice while defining the angle.
     *
     * @param residue the corresponding residue data item
     * @param slice   the corresponding tunnel slice
     * @param angle   the angle
     */
    public TunnelSliceResidueDataItem(ResidueDataItem residue, TunnelSliceDataItem slice, float angle) {
        copy(residue); // 'copy' as we want the residue to take priority and replace the combined values defined in the tunnel slice
        expose(slice);
        setPropertyValue(AAMPropertyID.RESIDUE_ANGLE, angle);
    }
}
