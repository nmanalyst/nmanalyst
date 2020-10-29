package cz.caver.tunnelgraph.calculators2d;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSet;
import java.util.Iterator;
import java.util.SortedSet;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class Calculator2DSnapshotMinWidth extends Calculator2DDynamic {

    public Calculator2DSnapshotMinWidth() {
        super(Param.SNAPSHOT, Param.MIN_WIDTH);
    }

    @Override
    public TunnelDataSet getDataSet(SortedSet<Tunnel> tunnels) {

        XYSeriesCollection data = new XYSeriesCollection();

        XYSeries dataSeries;
        Iterator<Tunnel> iterator = tunnels.iterator();
        Tunnel tunnel;

        while (iterator.hasNext()) {
            tunnel = iterator.next();

            dataSeries = new XYSeries(tunnel.getInternalId());
            dataSeries.setDescription(tunnel.getName());

            for (TunnelSnapshot ch : tunnel.getTunnelSnapshots()) {
                if (ch != null) {
                    //we have snapshots from 0 but show it to user from 1
                    dataSeries.add(ch.getSnapshotId() + 1, TunnelUtils.minRadius(ch));
                }
            }
            data.addSeries(dataSeries);
        }

        return new TunnelDataSet(data, getFirstParam(), getSecondParam());
    }
}
