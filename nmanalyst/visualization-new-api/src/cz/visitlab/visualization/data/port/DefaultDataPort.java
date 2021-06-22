package cz.visitlab.visualization.data.port;

import cz.visitlab.visualization.data.IDataContainer;
import cz.visitlab.visualization.dataitem.IDataItem;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultDataPort<T extends IDataItem> extends AbstractPort {

//==============================================================================
// Variables
//==============================================================================
    private IDataContainer<T> data = null;

    public DefaultDataPort(PortType type) {
        super(type);
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    public IDataContainer<T> getData() {
        return data;
    }

    public void setData(IDataContainer<T> data) {
        this.data = data;
    }

}
