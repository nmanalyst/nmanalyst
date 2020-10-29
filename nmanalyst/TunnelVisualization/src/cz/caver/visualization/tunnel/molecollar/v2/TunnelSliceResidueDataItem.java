package cz.caver.visualization.tunnel.molecollar.v2;

import cz.caver.visualization.newAPI.dataitem.ComposedDataItem;
import cz.caver.visualization.newAPI.dataitem.molecule.ResidueDataItem;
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
     * Constructs a new {@link TunnelSliceResidueDataItem} from 
     *
     */    
    public TunnelSliceResidueDataItem(ResidueDataItem residue, TunnelSliceDataItem slice, float angle) {
        compose(residue);
        compose(slice);
        setPropertyValue(AAMPropertyID.RESIDUE_ANGLE, angle);
    }

}
