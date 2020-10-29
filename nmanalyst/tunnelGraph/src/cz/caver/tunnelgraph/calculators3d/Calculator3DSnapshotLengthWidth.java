package cz.caver.tunnelgraph.calculators3d;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.series.XYZSeries;
import java.util.Iterator;
import javax.vecmath.Vector4f;

/**
 *
 * @author Koc
 */
public class Calculator3DSnapshotLengthWidth extends Calculator3DTunnelDependend {

    public Calculator3DSnapshotLengthWidth() {
        super(Param.SNAPSHOT, Param.LENGTH, Param.RADIUS);
    }

    @Override
    public XYZSeries getXYZSeries() {
        Tunnel tunnel = getTunnel();
        if (tunnel == null) {
            return new XYZSeries("null");
        }
        XYZSeries series = new XYZSeries(tunnel.getInternalId());

        Iterator<TunnelSnapshot> tunnelIterator = tunnel.iterator();

        while (tunnelIterator.hasNext()) {
            TunnelSnapshot dt = tunnelIterator.next();
            if (dt != null) {
                Vector4f a;
                double aLength;
                Vector4f b = dt.getSphere(0);
                double bLength = 0;

                double width;
                double before;
                double after;
                double ratioBefore;
                for (int i = 0; i < dt.getSphereCount(); i++) {
                    a = b;
                    aLength = bLength;
                    b = dt.getSphere(i);
                    bLength += TunnelUtils.distance(a, b);

                    for (int j = ((int) aLength + 1); j <= (int) bLength; j++) {
                        before = j - aLength;
                        after = bLength - j;
                        ratioBefore = before / (before + after);
                        width = ratioBefore * a.w + (1 - ratioBefore) * b.w;

                        series.add(dt.getSnapshotId() + 1, j, width);
                    }
                }
            }
        }

        return series;
    }

    @Override
    public XYZSeries getXYZSeriesOriginalData() {
        Tunnel tunnel = getTunnel();
        if (tunnel == null) {
            return new XYZSeries("null");
        }
        XYZSeries series = new XYZSeries(tunnel.getInternalId());

        for (TunnelSnapshot ch : tunnel.getTunnelSnapshots()) {
            if (ch != null) {
                Vector4f a;
                Vector4f b = ch.getSphere(ch.getSphereCount() - 1);
                double length = 0;
                for (int i = ch.getSphereCount() - 1; i >= 0; i--) {
                    a = b;
                    b = ch.getSphere(i);
                    length += TunnelUtils.distance(a, b);
                    series.add(length, ch.getSnapshotId() + 1, b.w);
                }
            }
        }

        return series;
    }
}
