package cz.visitlab.visualization.data.port;

import java.util.HashSet;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AbstractPort implements IPort {

//==============================================================================
// Variables
//==============================================================================
    protected final PortType type;
    HashSet<IPort> connections = new HashSet<>();

//==============================================================================
// Constructors
//==============================================================================
    public AbstractPort(PortType type) {
        this.type = type;
    }

//==============================================================================
// Methods
//==============================================================================
    @Override
    public PortType getType() {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public void connectTo(IPort port) {
        connections.add(port);
    }

}
