package cz.caver.visualization.dataitem.interfaces;

import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The common interface that every data item that can represent an area should
 * implement.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IAreaDataItem extends IDataItem_OLD {

    /**
     * Returns an area represented by the data item.
     *
     * @return the area
     */
    public double getArea();
}
