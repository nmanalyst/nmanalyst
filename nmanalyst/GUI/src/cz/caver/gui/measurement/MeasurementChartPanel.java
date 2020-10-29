package cz.caver.gui.measurement;

import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;

/**
 *
 * @author Adam Jurčík
 */
public class MeasurementChartPanel extends ChartPanel {
    
    public MeasurementChartPanel(JFreeChart chart) {
        super(chart, false, false, false, true, false);
    }
    
}
