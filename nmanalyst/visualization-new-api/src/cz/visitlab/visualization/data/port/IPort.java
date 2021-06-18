package cz.visitlab.visualization.data.port;

/**
 * The common interface for all ports. A port can be connected to other ports and is owned by an instance of
 * {@code IProcessor}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IPort {

//==============================================================================
// Methods
//==============================================================================
    public PortType getType();

    public void connectTo(IPort port);

}
