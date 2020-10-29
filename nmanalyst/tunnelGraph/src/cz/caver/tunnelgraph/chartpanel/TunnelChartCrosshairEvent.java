package cz.caver.tunnelgraph.chartpanel;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class TunnelChartCrosshairEvent {

    private TunnelChartPanel chartPannel;
    private double x;
    private double y;

    public TunnelChartCrosshairEvent(TunnelChartPanel chartPannel, double x, double y) {
        this.chartPannel = chartPannel;
        this.x = x;
        this.y = y;
    }

    public TunnelChartPanel getChartPannel() {
        return chartPannel;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }
}
