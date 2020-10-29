package cz.caver.tunnelgraph.calculators2d;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSet;
import java.util.SortedSet;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public abstract class Calculator2DSnapshot implements Calculator2D {

    private final Param firstParam;
    private final Param secondParam;

    public Calculator2DSnapshot(Param firstParam, Param secondParam) {
        this.firstParam = firstParam;
        this.secondParam = secondParam;
    }

    @Override
    public Param getFirstParam() {
        return firstParam;
    }

    @Override
    public Param getSecondParam() {
        return secondParam;
    }

    @Override
    public TunnelDataSet getDataSet(SortedSet<Tunnel> tunnels) {
        return getDataSet(tunnels, 0);
    }

    public abstract TunnelDataSet getDataSet(SortedSet<Tunnel> tunnels, int snapshot);
}
