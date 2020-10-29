package cz.caver.visualization.dataitem.interfaces;

import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The common interface that every data item that can represent a time should
 * implement.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface ITimeDataItem extends IDataItem_OLD {

    /**
     * Returns the keyframe represented by the data item.
     *
     * @return the keyframe
     */
    public int getKeyframe();
}
