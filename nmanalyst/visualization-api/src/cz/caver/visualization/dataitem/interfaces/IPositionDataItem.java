package cz.caver.visualization.dataitem.interfaces;

import javax.vecmath.Vector3f;

/**
 * The common interface that every data item that can represent a position in
 * space should implement.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IPositionDataItem extends IDataItem_OLD {

    /**
     * Returns a corresponding position for this data item.
     *
     * @return the position
     */
    public Vector3f getPosition();
}
