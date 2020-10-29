package cz.caver.tunnelgraph.calculators3d;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.tunnelgraph.calculators.Param;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public abstract class Calculator3DTunnelDependend extends Calculator3D {

    private Tunnel tunnel;

    public Calculator3DTunnelDependend(Param p1, Param p2, Param p3) {
        super(p1, p2, p3);
    }

    public void setTunnel(Tunnel tunnel) {
        this.tunnel = tunnel;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }
}
