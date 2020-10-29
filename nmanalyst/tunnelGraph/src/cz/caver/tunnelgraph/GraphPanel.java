package cz.caver.tunnelgraph;

import org.jfree.chart.JFreeChart;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public interface GraphPanel {

    JFreeChart getChart();
    
    int getChartWidth();
    
    int getChartHeight();
    
}
