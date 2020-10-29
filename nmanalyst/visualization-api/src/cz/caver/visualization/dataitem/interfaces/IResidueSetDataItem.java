package cz.caver.visualization.dataitem.interfaces;

import cz.caver.visualization.data.molecule.ResidueDataItem;
import java.util.Set;

/**
 * The common interface that every data item which is influenced by a set of
 * amino acid should implement.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IResidueSetDataItem extends IDataItem_OLD {

    /**
     * Returns a set of residues related to this data item.
     *
     * @return the set of residues
     */
    public Set<ResidueDataItem> getResidueDataItems();
}
