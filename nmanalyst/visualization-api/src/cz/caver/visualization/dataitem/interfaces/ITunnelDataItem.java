package cz.caver.visualization.dataitem.interfaces;

import com.caversoft.tunnel.model.Tunnel;

/**
 * The common interface that every data item that represents a single
 * {@link Tunnel} should inherit.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface ITunnelDataItem extends IDataItem_OLD {

    /**
     * Returns the corresponding tunnel representation.
     *
     * @return the tunnel representation
     */
    public Tunnel getTunnel();
}
