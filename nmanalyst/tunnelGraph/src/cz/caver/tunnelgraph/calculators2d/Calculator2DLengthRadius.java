package cz.caver.tunnelgraph.calculators2d;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSet;
import com.caversoft.tunnel.util.TunnelUtils;
import java.util.Iterator;
import java.util.SortedSet;
import javax.vecmath.Vector4f;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

/**
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 */
public class Calculator2DLengthRadius extends Calculator2DSnapshot {

    public Calculator2DLengthRadius() {
        super(Param.LENGTH, Param.RADIUS);
    }

    @Override
    public TunnelDataSet getDataSet(SortedSet<Tunnel> tunnels, int snapshot) {
        XYSeriesCollection data = new XYSeriesCollection();

        XYSeries dataSeries;
        Iterator<Tunnel> iterator = tunnels.iterator();

        while (iterator.hasNext()) {
            TunnelSnapshot tunnelSnapshot = null;
            Tunnel tunnel = iterator.next();
            dataSeries = new XYSeries(tunnel.getInternalId());
            dataSeries.setDescription(tunnel.getName());

            for (TunnelSnapshot ch : tunnel.getTunnelSnapshots()) {
                if (ch.getSnapshotId() == snapshot) {
                    tunnelSnapshot = ch;
                }
            }

            if (tunnelSnapshot != null) {
                double length = 0;
                Vector4f a;
                Vector4f b = tunnelSnapshot.getSphere(0);

                for (int j = 0; j < tunnelSnapshot.getSphereCount(); j++) {
                    a = b;
                    b = tunnelSnapshot.getSphere(j);
                    length += TunnelUtils.distance(a, b);
                    dataSeries.add(length, b.w);
                }
            }

            data.addSeries(dataSeries);
        }
        String calcName = getFirstParam() + " - " + getSecondParam() + " (" + (snapshot + 1) + ")";
        return new TunnelDataSet(data, getFirstParam(), getSecondParam(), calcName);
    }

    @Override
    public String toString() {
        return getFirstParam() + " " + getSecondParam();
    }
}
