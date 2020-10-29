package cz.caver.visualization.dataitem.interfaces;

import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The common interface that every data item that can be represents as a string
 * should implement.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IStringDataItem extends IDataItem_OLD {

    /**
     * Returns the string representation of the data item.
     *
     * @return the string representation
     */
    public String getName();
}
