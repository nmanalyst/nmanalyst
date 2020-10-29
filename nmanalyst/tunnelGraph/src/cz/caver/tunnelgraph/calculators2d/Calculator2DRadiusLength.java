package cz.caver.tunnelgraph.calculators2d;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSet;
import java.util.Iterator;
import java.util.SortedSet;
import javax.vecmath.Vector4f;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

/**
 *
 * @author Koc
 */
public class Calculator2DRadiusLength extends Calculator2DSnapshot {

    public Calculator2DRadiusLength() {
        super(Param.RADIUS, Param.LENGTH);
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

                for (int j = 1; j < tunnelSnapshot.getSphereCount(); j++) {
                    a = b;
                    b = tunnelSnapshot.getSphere(j);
                    length += TunnelUtils.distance(a, b);
                    dataSeries.add(b.w, length);
                }
            }

            /*XYSeries superSampledData = new XYSeries(tunnel.getInternalId());
            superSampledData.setDescription(tunnel.getName());
            for (int i = 0; i < dataSeries.getItemCount() - 1; i++) {
                float x1 = dataSeries.getX(i).floatValue();
                float y1 = dataSeries.getY(i).floatValue();
                float x2 = dataSeries.getX(i + 1).floatValue();
                float y2 = dataSeries.getY(i + 1).floatValue();
                int steps = 50;
                float dX = (x2 - x1) / steps;
                float dY = (y2 - y1) / steps;
                for (int j = 0; j < steps; j++) {
                    superSampledData.add(x1 + j * dX, y1 + j * dY);
                }

            }*/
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
