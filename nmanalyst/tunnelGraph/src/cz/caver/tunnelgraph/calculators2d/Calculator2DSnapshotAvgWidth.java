package cz.caver.tunnelgraph.calculators2d;

import com.caversoft.log.Log;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSet;
import com.caversoft.tunnel.util.TunnelUtils;
import java.util.Iterator;
import java.util.SortedSet;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class Calculator2DSnapshotAvgWidth extends Calculator2DDynamic {

    private static Log log = new Log(Calculator2DSnapshotAvgWidth.class.getName());

    public Calculator2DSnapshotAvgWidth() {
        super(Param.SNAPSHOT, Param.AVG_WIDTH);
    }

    @Override
    public TunnelDataSet getDataSet(SortedSet<Tunnel> tunnels) {
        XYSeriesCollection data = new XYSeriesCollection();

        XYSeries dataSeries;
        Iterator<Tunnel> iterator = tunnels.iterator();
        //log.info("Tunnels: " + tunnels.size());
        Tunnel tunnel;
        String name;

        while (iterator.hasNext()) {
            tunnel = iterator.next();
            name = tunnel.getName();

            dataSeries = new XYSeries(tunnel.getInternalId());
            dataSeries.setDescription(name);

            for (TunnelSnapshot ch : tunnel.getTunnelSnapshots()) {
                if (ch != null) {
                    // we have snapshots from 0 but show it to user from 1
                    dataSeries.add(ch.getSnapshotId() + 1, TunnelUtils.avgRadius(ch));
                    //log.info("dataseries added");
                }
            }
            data.addSeries(dataSeries);
        }

        return new TunnelDataSet(data, getFirstParam(), getSecondParam());
    }
}
