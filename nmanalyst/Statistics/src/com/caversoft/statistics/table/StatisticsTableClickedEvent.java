package com.caversoft.statistics.table;

import com.caversoft.statistics.gui.TunnelStatisticsPanel;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class StatisticsTableClickedEvent {
    
    private TunnelStatisticsPanel panel;
    private TunnelStatisticsPanel.Mode mode;
    private Object value;
    
    public StatisticsTableClickedEvent(TunnelStatisticsPanel panel, TunnelStatisticsPanel.Mode mode, Object value) {
        this.panel = panel;
        this.mode = mode;
        this.value = value;
    }
    
    public TunnelStatisticsPanel getStatisticsPanel() {
        return this.panel;
    }
    
    public TunnelStatisticsPanel.Mode getPanelMode() {
        return this.mode;
    }
    
    public Object getValue() {
        return this.value;
    }
    
}
