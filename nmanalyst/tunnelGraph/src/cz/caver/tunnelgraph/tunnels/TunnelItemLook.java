package cz.caver.tunnelgraph.tunnels;

import java.awt.Paint;
import java.awt.Shape;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class TunnelItemLook {

    private final Shape shape;
    private Paint color;

    public TunnelItemLook(Paint color, Shape shape) {
        this.shape = shape;
        this.color = color;
    }

    public Paint getPaint() {
        return color;
    }

    public void setColor(Paint color) {
        this.color = color;
    }

    public Shape getShape() {
        return shape;
    }
}