package com.caversoft.graph;

import com.caversoft.graph.axis.AxisParameter;
import com.caversoft.graph.axis.calculator.AxisDataCalculator;
import com.caversoft.graph.chart.ChartType;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.util.TunnelPriorityComparator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import org.openide.util.Lookup;

/**
 * Containts settings and data for single graph (one panel).
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class Graph /*implements LegendItemSource*/ {

    private GraphController graphController = Lookup.getDefault().lookup(GraphController.class);
    /**
     * Graph editable title.
     */
    private String title;
    /**
     * Type of chart (bar, line...)
     */
    private ChartType chartType;
    /**
     * All graphs' tunnels.
     */
    private SortedSet<Tunnel> tunnels;
    /**
     * Selected snapshots.
     */
    private List<Integer> currentSnapshots;
    /**
     * AxisParameters;
     */
    private AxisParameter xAxisParameter, yAxisParameter, zAxisParameter;
    /**
     * Graph settings - dynamics.
     */
    private GraphSnapshotMode snapshotMode;
    /**
     * Graph settings - universal.
     */
    private boolean titleVisible;
    private boolean axisLabelsVisible;
    private boolean axisValuesVisible;
    private boolean valuesVisible;
    private boolean optimizeRange;
    private boolean legendVisible;
    /**
     * Graph settings - bar chart.
     */
    private boolean barSnapshotValuesVisible;
    private int barMaximumWidth;
    /**
     * Graph settings - line chart.
     */
    private boolean smoothLines, lineMarksVisible;
    private double maxValue = 0d, minValue = 0d;

    public Graph(String title) {
        this.title = title;
        chartType = ChartType.BAR;
        tunnels = new TreeSet<>(new TunnelPriorityComparator());
        currentSnapshots = new ArrayList<>();
        setCurrentSnapshot(0);

        titleVisible = false;
        axisLabelsVisible = false;
        axisValuesVisible = true;
        valuesVisible = false;
        barSnapshotValuesVisible = false;
        barMaximumWidth = 10;

        lineMarksVisible = false;
        smoothLines = false;
        snapshotMode = GraphSnapshotMode.ALL;
        optimizeRange = true;
        legendVisible = true;
    }

    public Graph(Graph graph, String title) {
        this.title = title;
        this.chartType = graph.chartType;
        this.tunnels = graph.tunnels;
        this.currentSnapshots = graph.currentSnapshots;

        this.titleVisible = graph.titleVisible;
        this.axisLabelsVisible = graph.axisLabelsVisible;
        this.axisValuesVisible = graph.axisValuesVisible;
        this.valuesVisible = graph.valuesVisible;
        this.barSnapshotValuesVisible = graph.barSnapshotValuesVisible;
        this.barMaximumWidth = graph.barMaximumWidth;

        this.lineMarksVisible = graph.lineMarksVisible;
        this.smoothLines = graph.smoothLines;
        this.snapshotMode = graph.snapshotMode;
        this.optimizeRange = graph.optimizeRange;
        this.legendVisible = graph.legendVisible;
    }

    public double getMaxValue() {
        return maxValue;
    }

    public void setMaxValue(double maxValue) {
        this.maxValue = maxValue;
    }

    public double getMinValue() {
        return minValue;
    }

    public void setMinValue(double minValue) {
        this.minValue = minValue;
    }

    public Graph(String title, ChartType chartType) {
        this(title);
        this.chartType = chartType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public boolean isTitleVisible() {
        return titleVisible;
    }

    public void setTitleVisible(boolean titleVisible) {
        this.titleVisible = titleVisible;
    }

    public ChartType getChartType() {
        return chartType;
    }

    public void setChartType(ChartType chartType) {
        this.chartType = chartType;
    }

    public SortedSet<Tunnel> getTunnels() {
        return Collections.unmodifiableSortedSet(tunnels);
    }

    public void setTunnels(SortedSet<Tunnel> tunnels) {
        this.tunnels = tunnels;
    }

    public void addTunnel(Tunnel tunnel) {
        tunnels.add(tunnel);
    }

    public void addTunnels(List<Tunnel> tunnels) {
        this.tunnels.addAll(tunnels);
    }

    public void removeTunnel(Tunnel tunnel) {
        tunnels.remove(tunnel);
    }

    void removeTunnels(List<Tunnel> tunnels) {
        this.tunnels.removeAll(tunnels);
    }

    public boolean hasTunnels() {
        return !tunnels.isEmpty();
    }

    public boolean isDynamic() {
        for (Tunnel tunnel : tunnels) {
            if (tunnel.getStructure().isDynamic()) {
                return true;
            }
        }
        return false;
    }

    public boolean hasMultipleSnapshotsInTunnels() {
        for (Tunnel tunnel : tunnels) {
            if (tunnel.getTunnelSnapshots().size() > 1) {
                return true;
            }
        }
        return false;
    }

    public int getSnapshotCount() {
        int snapshotCount = 0;
        if (isDynamic()) {
            for (Tunnel tunnel : tunnels) {
                if (tunnel.getStructure().getSnapshotCount() > snapshotCount) {
                    snapshotCount = tunnel.getStructure().getSnapshotCount();
                }
            }
        } else if (hasMultipleSnapshotsInTunnels()) {
            for (Tunnel tunnel : tunnels) {
                if (tunnel.getTunnelSnapshots().size() > snapshotCount) {
                    snapshotCount = tunnel.getTunnelSnapshots().size();
                }
            }
        }
        return snapshotCount;
    }

    public final void setCurrentSnapshot(int snapshot) {
        currentSnapshots.clear();
        currentSnapshots.add(snapshot);
    }

    public List<Integer> getCurrentSnapshots() {
        return currentSnapshots;
    }

    public void setCurrentSnapshots(List<Integer> snapshots) {
        currentSnapshots.clear();
        currentSnapshots.addAll(snapshots);
        Collections.sort(currentSnapshots);
    }

    public AxisParameter getXAxisParameter() {
        return xAxisParameter;
    }

    public void setXAxisParameter(AxisParameter xAxisParameter) {
        this.xAxisParameter = xAxisParameter;
    }

    public AxisParameter getYAxisParameter() {
        return yAxisParameter;
    }

    public void setYAxisParameter(AxisParameter yAxisParameter) {
        this.yAxisParameter = yAxisParameter;
    }

    public AxisParameter getZAxisParameter() {
        return zAxisParameter;
    }

    public void setZAxisParameter(AxisParameter zAxisParameter) {
        this.zAxisParameter = zAxisParameter;
    }

    public AxisDataCalculator getXAxisDataCalculator() {
        return graphController.getDataCalculator(xAxisParameter);
    }

    public AxisDataCalculator getYAxisDataCalculator() {
        return graphController.getDataCalculator(yAxisParameter);
    }

    public AxisDataCalculator getZAxisDataCalculator() {
        return graphController.getDataCalculator(zAxisParameter);
    }

    public boolean isAxisLabelsVisible() {
        return axisLabelsVisible;
    }

    public void setAxisLabelsVisible(boolean axisLabelsVisible) {
        this.axisLabelsVisible = axisLabelsVisible;
    }

    public boolean isAxisValuesVisible() {
        return axisValuesVisible;
    }

    public void setAxisValuesVisible(boolean axisValuesVisible) {
        this.axisValuesVisible = axisValuesVisible;
    }

    public boolean isValuesVisible() {
        return valuesVisible;
    }

    public void setValuesVisible(boolean valuesVisible) {
        this.valuesVisible = valuesVisible;
    }

    public boolean isBarSnapshotValuesVisible() {
        return barSnapshotValuesVisible;
    }

    public void setBarSnapshotValuesVisible(boolean barSnapshotValuesVisible) {
        this.barSnapshotValuesVisible = barSnapshotValuesVisible;
    }

    public int getMaxBarWidth() {
        return barMaximumWidth;
    }

    public void setMaxBarWidth(int maxWidth) {
        this.barMaximumWidth = maxWidth;
    }

    public boolean isSmoothLines() {
        return smoothLines;
    }

    public void setSmoothLines(boolean smoothLines) {
        this.smoothLines = smoothLines;
    }

    public boolean isLineMarksVisible() {
        return lineMarksVisible;
    }

    public void setLineMarksVisible(boolean lineMarksVisible) {
        this.lineMarksVisible = lineMarksVisible;
    }

    public GraphSnapshotMode getSnapshotMode() {
        return snapshotMode;
    }

    public void setSnapshotMode(GraphSnapshotMode snapshotMode) {
        this.snapshotMode = snapshotMode;
    }

    public boolean isOptimizeRange() {
        return optimizeRange;
    }

    public void setOptimizeRange(boolean optimizeRange) {
        this.optimizeRange = optimizeRange;
    }

    public boolean isLegendVisible() {
        return legendVisible;
    }

    public void setLegendVisible(boolean legendVisible) {
        this.legendVisible = legendVisible;
    }

    @Override
    public String toString() {
        return title;
    }
}
