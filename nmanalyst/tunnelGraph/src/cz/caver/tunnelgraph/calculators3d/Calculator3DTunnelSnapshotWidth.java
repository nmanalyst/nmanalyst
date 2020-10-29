package cz.caver.tunnelgraph.calculators3d;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.util.TunnelPriorityComparator;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.series.XYZSeries;
import cz.caver.tunnelgraph.tunnels.TunnelGraphController;
import java.util.Iterator;
import java.util.SortedSet;
import java.util.TreeSet;
import org.openide.util.Lookup;

/**
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 *
 * @date $Id$
 */
public class Calculator3DTunnelSnapshotWidth extends Calculator3D {

    private final TunnelGraphController graphTunnelController = Lookup.getDefault().lookup(TunnelGraphController.class);

    public Calculator3DTunnelSnapshotWidth() {
        super(Param.TUNNEL, Param.SNAPSHOT, Param.MIN_WIDTH);
    }

    @Override
    public XYZSeries getXYZSeries() {
        SortedSet<Tunnel> tunnels = new TreeSet<>(new TunnelPriorityComparator());
        tunnels.addAll(graphTunnelController.getTunnels());
        XYZSeries series = new XYZSeries(toString());

        Iterator<Tunnel> it = tunnels.iterator();

        int i = 1;
        while (it.hasNext()) {
            Tunnel cluster = it.next();

            for (TunnelSnapshot ch : cluster) {
                if (ch != null) {
                    //we have snapshots from 0 but show it to user from 1
                    series.add(i, ch.getSnapshotId() + 1, TunnelUtils.minRadius(ch));
                }
            }
            i++;
        }
        return series;
    }

    @Override
    public XYZSeries getXYZSeriesOriginalData() {
        return getXYZSeries();
    }
}
