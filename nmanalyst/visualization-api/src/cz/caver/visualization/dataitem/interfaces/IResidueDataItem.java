package cz.caver.visualization.dataitem.interfaces;

import com.caversoft.structure.primary.Residue;

/**
 * The common interface that every data item that represents a single
 * {@link Residue} should implement.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IResidueDataItem extends IDataItem_OLD {

    /**
     * Returns a residue represented by this data item.
     *
     * @return the residue
     */
    public Residue getResidue();
}
