package com.caversoft.graph.chart;

import caver.api.io.ResidueEntry;
import com.caversoft.caverapi.caver3.api.parsers.StatisticsParser;
import com.caversoft.graph.Graph;
import com.caversoft.graph.axis.calculator.tunnel.SnapshotLengthCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelCategoryCalculator;
import com.caversoft.graph.axis.calculator.tunnel.TunnelValueCalculator;
import com.caversoft.graph.gui.GraphPanel;
import com.caversoft.graph.renderer.BarChartRenderer;
import com.caversoft.graph.renderer.ColorPaintScale;
import com.caversoft.graph.renderer.SnapshotBarChartRenderer;
import com.caversoft.graph.renderer.TunnelXYBlockRenderer;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.graph.series.XYZSeries;
import cz.caver.graph.series.XYZSeriesCollection;
import java.awt.BasicStroke;
import java.awt.Color;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import javax.swing.UIManager;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.StandardCategoryToolTipGenerator;
import org.jfree.chart.labels.StandardXYItemLabelGenerator;
import org.jfree.chart.labels.XYItemLabelGenerator;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.AbstractRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.renderer.xy.XYBlockRenderer;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.renderer.xy.XYSplineRenderer;
import org.jfree.chart.title.PaintScaleLegend;
import org.jfree.data.gantt.Task;
import org.jfree.data.gantt.TaskSeries;
import org.jfree.data.gantt.TaskSeriesCollection;
import org.jfree.data.time.SimpleTimePeriod;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import org.jfree.ui.RectangleEdge;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class ChartFactory {

    public static Chart createChart(Graph graph, GraphPanel panel, AbstractRenderer renderer) {
        switch (graph.getChartType()) {
            case BAR:
                return createBarChart(graph, panel, (BarChartRenderer) renderer);
            case LINE:
                return createLineChart(graph, panel);
            case HEAT_PLOT:
                return createHeatPlot(graph);
            case GANTT:
                return createGanttChart(graph);
        }
        return null;
    }

    public static void refreshBarChartData(Graph graph, BarChartRenderer renderer, CategoryPlot plot) {
        TunnelDefaultCategoryDataset dataset = new TunnelDefaultCategoryDataset();
        SortedSet<Tunnel> tunnels = graph.getTunnels();

        List<String> firstParamData = ((TunnelCategoryCalculator) graph.getXAxisDataCalculator()).getAxisData(tunnels);
        Map<Tunnel, List<Number>> secondParamData = ((TunnelValueCalculator) graph.getYAxisDataCalculator()).getAxisData(tunnels, graph.getCurrentSnapshots());

        double maxValue = 0d, minValue = 0d;

        List<Color> tunnelColors = new ArrayList<>();

        if (renderer instanceof SnapshotBarChartRenderer) {
            for (int i = 0; i < graph.getCurrentSnapshots().size(); i++) {
                for (Tunnel tunnel : tunnels) {
                    if (i < tunnel.getTunnelSnapshots().size()) {
                        double value = (double) secondParamData.get(tunnel).get(i);
                        String colKey = tunnel.getName();
                        String rowKey = String.valueOf(graph.getCurrentSnapshots().get(i) + 1);
                        dataset.addValue(value, rowKey, colKey);
                        dataset.addTunnel(rowKey, colKey, tunnel);
                        if (value < minValue || minValue == 0d) {
                            minValue = value;
                        }
                        if (value > maxValue || maxValue == 0d) {
                            maxValue = value;
                        }
                        tunnelColors.add(TunnelUtils.getColor(tunnel).toColor());
                    }
                }
            }
        } else {
            int i = 0;
            for (Tunnel tunnel : tunnels) {
                for (int j = 0; j < secondParamData.get(tunnel).size(); j++) {
                    double value = (double) secondParamData.get(tunnel).get(j);
                    String rowKey = "snapshot " + j;
                    String colKey = firstParamData.get(i);
                    dataset.addValue(value, rowKey, colKey);
                    dataset.addTunnel(rowKey, colKey, tunnel);
                    if (value < minValue || minValue == 0d) {
                        minValue = value;
                    }
                    if (value > maxValue || maxValue == 0d) {
                        maxValue = value;
                    }
                }
                tunnelColors.add(TunnelUtils.getColor(tunnel).toColor());
                i++;
            }
        }


        graph.setMinValue(minValue);
        graph.setMaxValue(maxValue);
        renderer.setColors(tunnelColors);
        plot.setDataset(dataset);
    }

    public static void refreshLineChartData(Graph graph, BarChartRenderer renderer, CategoryPlot plot) {
    }

    private static Chart createBarChart(Graph graph, GraphPanel panel, BarChartRenderer renderer) {
        // renderer
        renderer.setShadowVisible(false);
        renderer.setItemMargin(0.025d);
        renderer.setBarPainter(new StandardBarPainter());
        renderer.setMaximumBarWidth(graph.getMaxBarWidth() / 100d);

        renderer.setBaseToolTipGenerator(new StandardCategoryToolTipGenerator(renderer.getTooltip(), NumberFormat.getInstance()));

        panel.setBarChartRenderer(renderer);

        // plot
        CategoryPlot plot = new CategoryPlot();
        panel.setBarPlot(plot);
        plot.setRenderer(renderer);
        plot.setBackgroundPaint(Color.WHITE);
        plot.setDomainCrosshairVisible(true);
        plot.setRangeGridlinePaint(Color.LIGHT_GRAY);
        plot.setRangeGridlinesVisible(true);
        plot.setRangeCrosshairVisible(true);

        // axes
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        panel.setBarXAxis(xAxis);
        panel.setBarYAxis(yAxis);
        plot.setDomainAxis(xAxis);
        plot.setRangeAxis(yAxis);

//        // TODO future compute optimal size & enable graph scrolling...
//        Dimension d = new Dimension(1280, 1024);
//        chartPanel.setSize(d);
//        chartPanel.setPreferredSize(d);
//        chartPanel.setMaximumSize(d);
//        chartPanel.setMinimumSize(d);

        // chart
        Chart chart = new Chart(plot);
        chart.setAntiAlias(true);
        chart.removeLegend();

        renderer.setSnapshotLabelsVisible(graph.isBarSnapshotValuesVisible());
        renderer.setValueLabelsVisible(graph.isValuesVisible());
        renderer.setBaseItemLabelsVisible(graph.isBarSnapshotValuesVisible() || graph.isValuesVisible());
        return chart;
    }

    private static Chart createLineChart(Graph graph, GraphPanel panel) {
        // data
        XYSeriesCollection dataset = new XYSeriesCollection();
        SortedSet<Tunnel> tunnels = graph.getTunnels();


        XYLineAndShapeRenderer renderer;
        if (graph.isSmoothLines()) {
            renderer = new XYSplineRenderer(8);
        } else {
            renderer = new XYLineAndShapeRenderer(/*true, graph.isLineMarksVisible()*/);
        }
        renderer.setBaseStroke(new BasicStroke(0.2f));

        double maxValue = 0d, minValue = 0d;

        if (graph.isDynamic() && (graph.getCurrentSnapshots().isEmpty())) {
            for (int s = 0; s < graph.getSnapshotCount(); s++) {
                Map<Tunnel, List<Number>> firstParamData = ((TunnelValueCalculator) graph.getXAxisDataCalculator()).getAxisData(tunnels, graph.getCurrentSnapshots());
                Map<Tunnel, List<Number>> secondParamData = ((TunnelValueCalculator) graph.getYAxisDataCalculator()).getAxisData(tunnels, graph.getCurrentSnapshots());

                int i = 0;
                for (Tunnel tunnel : tunnels) {
                    XYSeries series = new XYSeries(tunnel.getName());
                    for (int j = 0; j < firstParamData.get(tunnel).size(); j++) {
                        double secondParamValue = (double) secondParamData.get(tunnel).get(j);
                        series.add(firstParamData.get(tunnel).get(j), secondParamValue);
                        if (secondParamValue < minValue || minValue == 0d) {
                            minValue = secondParamValue;
                        }
                        if (secondParamValue > maxValue || maxValue == 0d) {
                            maxValue = secondParamValue;
                        }
                    }
                    renderer.setSeriesPaint((s + 1) * i, TunnelUtils.getColor(tunnel).toColor());
                    renderer.setSeriesShapesVisible((s + 1) * i, graph.isLineMarksVisible());
                    dataset.addSeries(series);
                    i++;
                }
            }
        } else {
            Map<Tunnel, List<Number>> firstParamData = ((TunnelValueCalculator) graph.getXAxisDataCalculator()).getAxisData(tunnels, graph.getCurrentSnapshots());
            Map<Tunnel, List<Number>> secondParamData = ((TunnelValueCalculator) graph.getYAxisDataCalculator()).getAxisData(tunnels, graph.getCurrentSnapshots());

            int i = 0;
            for (Tunnel tunnel : tunnels) {
                XYSeries series = new XYSeries(tunnel.getName());
                for (int j = 0; j < firstParamData.get(tunnel).size(); j++) {
                    double secondParamValue = (double) secondParamData.get(tunnel).get(j);
                    series.add(firstParamData.get(tunnel).get(j), secondParamValue);
                    if (secondParamValue < minValue || minValue == 0d) {
                        minValue = secondParamValue;
                    }
                    if (secondParamValue > maxValue || maxValue == 0d) {
                        maxValue = secondParamValue;
                    }
                }
                renderer.setSeriesPaint(i, TunnelUtils.getColor(tunnel).toColor());
                renderer.setSeriesShapesVisible(i, graph.isLineMarksVisible());
                dataset.addSeries(series);
                i++;
            }
        }

        NumberAxis xAxis, yAxis;

        if (graph.isAxisLabelsVisible()) {
            xAxis = new NumberAxis(graph.getXAxisParameter().getTitle());
            yAxis = new NumberAxis(graph.getYAxisParameter().getTitle());
        } else {
            xAxis = new NumberAxis();
            yAxis = new NumberAxis();
        }

        if (graph.isValuesVisible()) {
            XYItemLabelGenerator generator = new StandardXYItemLabelGenerator();
            renderer.setBaseItemLabelGenerator(generator);
            renderer.setBaseItemLabelsVisible(true);
        }



// get a reference to the plot for further customisation...
        XYPlot plot = new XYPlot(dataset, xAxis, yAxis, renderer);
        //plot.setBackgroundPaint(Color.lightGray);
        //plot.setAxisOffset(new RectangleInsets(5.0, 5.0, 5.0, 5.0));
        plot.setDomainGridlinePaint(Color.lightGray);
        plot.setRangeGridlinePaint(Color.lightGray);
        //XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
        //renderer.setShapesVisible(true);
        //renderer.setShapesFilled(true);
// change the auto tick unit selection to integer units only...
        //NumberAxis rangeAxis = (NumberAxis) plot.getRangeAxis();
        //rangeAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits()); <<<<<<<<<<<<<<<<<<<<<<<<<<<<<< bude se hodit na snapshoty v dynamice!
// OPTIONAL CUSTOMISATION COMPLETED.
        Chart chart = new Chart(plot);
        chart.setAntiAlias(true);
        if (!graph.isLegendVisible()) {
            chart.removeLegend();
        }
        return chart;
    }

    private static Chart createHeatPlot(Graph graph) {

        XYZSeries serie = new XYZSeries("");
        XYZSeriesCollection dataset = new XYZSeriesCollection(serie);
        SortedSet<Tunnel> tunnels = graph.getTunnels();

        //List<String> firstParamData = ((TunnelCategoryCalculator) graph.getXAxisDataCalculator()).getAxisData(tunnels);
        Map<Tunnel, List<Number>> firstParamData = ((TunnelValueCalculator) graph.getXAxisDataCalculator()).getAxisData(tunnels, graph.getCurrentSnapshots());
        Map<Tunnel, List<Number>> secondParamData = ((TunnelValueCalculator) graph.getYAxisDataCalculator()).getAxisData(tunnels, graph.getCurrentSnapshots());
        Map<Tunnel, List<Number>> thirdParamData = ((TunnelValueCalculator) graph.getZAxisDataCalculator()).getAxisData(tunnels, graph.getCurrentSnapshots());

        XYBlockRenderer renderer = new TunnelXYBlockRenderer();
        renderer.setBlockWidth(1.0);
        renderer.setBlockHeight(1.0);

        int i = 0;
        for (Tunnel tunnel : tunnels) {
            //FIXME: Adapt to ParamData
            for (TunnelSnapshot ch : tunnel) {

                for (int j = 0; j < secondParamData.get(tunnel).size(); j++) {
                    if (ch != null) {
                        double secondParamValue = (double) secondParamData.get(tunnel).get(j);
                        //we have snapshots from 0 but show it to user from 1
                        //serie.add(tunnel.getId(), ch.getSnapshotId() + 1, TunnelUtilities.minRadius(ch));
                        serie.add(firstParamData.get(tunnel).get(j), ch.getSnapshotId() + 1, secondParamValue);
                    }
                }
            }
            i++;
        }

        //Set-up colored paint scale
        ColorPaintScale scale = new ColorPaintScale(serie.getMinZ(), serie.getMaxZ());
        renderer.setPaintScale(scale);

        NumberAxis xAxis, yAxis, zAxis;

        if (graph.isAxisLabelsVisible()) {
            xAxis = new NumberAxis(graph.getXAxisParameter().getTitle());
            yAxis = new NumberAxis(graph.getYAxisParameter().getTitle());
            zAxis = new NumberAxis(graph.getZAxisParameter().getTitle());
        } else {
            xAxis = new NumberAxis();
            yAxis = new NumberAxis();
            zAxis = new NumberAxis();
        }

        //Set axis units
        xAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        yAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());

        XYPlot plot = new XYPlot();
        plot.setDataset(0, dataset);
        plot.setRenderer(0, renderer);
        plot.setDomainAxis(0, xAxis);
        plot.setRangeAxis(0, yAxis);

        plot.setDomainGridlinePaint(Color.lightGray);
        plot.setRangeGridlinePaint(Color.lightGray);
        plot.mapDatasetToDomainAxis(0, 0);
        plot.mapDatasetToRangeAxis(0, 0);
        Chart chart = new Chart(plot);
        chart.setAntiAlias(true);

        //Set-up
        PaintScaleLegend legend = new PaintScaleLegend(scale, zAxis);
        legend.setPosition(RectangleEdge.RIGHT);
        legend.setBackgroundPaint(UIManager.getColor("Panel.background"));
        legend.setMargin(50, 0, 50, 20);

        if (chart.getSubtitleCount() != 0) {
            chart.removeSubtitle(chart.getSubtitle(0));
        }
        chart.addSubtitle(0, legend);

        return chart;
    }

    private static Chart createGanttChart(Graph graph) {
        SortedSet<Tunnel> tunnels = graph.getTunnels();
        Tunnel tunnel = tunnels.first();

        final TaskSeries s1 = new TaskSeries("Scheduled");
        SnapshotLengthCalculator tlc = new SnapshotLengthCalculator();
        Map<Tunnel, List<Number>> secondParamData = tlc.getAxisData(tunnels, graph.getCurrentSnapshots());

        List<ResidueEntry> entries = StatisticsParser.parseResidueEntries(tunnel.getTunnelResult().getComputationDirectory(), tunnel.getTunnelResult());
        int i = 0;
        for (ResidueEntry entry : entries) {
            if (entry.getAvailability(tunnel.getPriority(), 0, false) != ' ') {
                //System.out.println(++i + " " + entry);
                s1.add(new Task(entry.toString(), new SimpleTimePeriod(0, ++i)));
            }
        }


//        for (T residue : this.entries) {
//            for (Tunnel tunnel : this.result.getTunnels()) {
//                if (residue.getAvailability(tunnel.getPriority(), thresh, sideChainOnly) != ' ') {
//                    selectedResidues.add(residue);
//                    break;
//                }
//            }
//        }








//        s1.add(new Task("Write Proposal",
//                new SimpleTimePeriod(date(1, Calendar.APRIL, 2001),
//                date(5, Calendar.APRIL, 2001))));
//        s1.add(new Task("Obtain Approval",
//                new SimpleTimePeriod(date(9, Calendar.APRIL, 2001),
//                date(9, Calendar.APRIL, 2001))));
//        s1.add(new Task("Requirements Analysis",
//                new SimpleTimePeriod(date(10, Calendar.APRIL, 2001),
//                date(5, Calendar.MAY, 2001))));
//        s1.add(new Task("Design Phase",
//                new SimpleTimePeriod(date(6, Calendar.MAY, 2001),
//                date(30, Calendar.MAY, 2001))));
//        s1.add(new Task("Design Signoff",
//                new SimpleTimePeriod(date(2, Calendar.JUNE, 2001),
//                date(2, Calendar.JUNE, 2001))));
//        s1.add(new Task("Alpha Implementation",
//                new SimpleTimePeriod(date(3, Calendar.JUNE, 2001),
//                date(31, Calendar.JULY, 2001))));
//        s1.add(new Task("Design Review",
//                new SimpleTimePeriod(date(1, Calendar.AUGUST, 2001),
//                date(8, Calendar.AUGUST, 2001))));
//        s1.add(new Task("Revised Design Signoff",
//                new SimpleTimePeriod(date(10, Calendar.AUGUST, 2001),
//                date(10, Calendar.AUGUST, 2001))));
//        s1.add(new Task("Beta Implementation",
//                new SimpleTimePeriod(date(12, Calendar.AUGUST, 2001),
//                date(12, Calendar.SEPTEMBER, 2001))));
//        s1.add(new Task("Testing",
//                new SimpleTimePeriod(date(13, Calendar.SEPTEMBER, 2001),
//                date(31, Calendar.OCTOBER, 2001))));
//        s1.add(new Task("Final Implementation",
//                new SimpleTimePeriod(date(1, Calendar.NOVEMBER, 2001),
//                date(15, Calendar.NOVEMBER, 2001))));
//        s1.add(new Task("Signoff",
//                new SimpleTimePeriod(date(28, Calendar.NOVEMBER, 2001),
//                date(30, Calendar.NOVEMBER, 2001))));

//        final TaskSeries s2 = new TaskSeries("Actual");
//        s2.add(new Task("Write Proposal",
//                new SimpleTimePeriod(date(1, Calendar.APRIL, 2001),
//                date(5, Calendar.APRIL, 2001))));
//        s2.add(new Task("Obtain Approval",
//                new SimpleTimePeriod(date(9, Calendar.APRIL, 2001),
//                date(9, Calendar.APRIL, 2001))));
//        s2.add(new Task("Requirements Analysis",
//                new SimpleTimePeriod(date(10, Calendar.APRIL, 2001),
//                date(15, Calendar.MAY, 2001))));
//        s2.add(new Task("Design Phase",
//                new SimpleTimePeriod(date(15, Calendar.MAY, 2001),
//                date(17, Calendar.JUNE, 2001))));
//        s2.add(new Task("Design Signoff",
//                new SimpleTimePeriod(date(30, Calendar.JUNE, 2001),
//                date(30, Calendar.JUNE, 2001))));
//        s2.add(new Task("Alpha Implementation",
//                new SimpleTimePeriod(date(1, Calendar.JULY, 2001),
//                date(12, Calendar.SEPTEMBER, 2001))));
//        s2.add(new Task("Design Review",
//                new SimpleTimePeriod(date(12, Calendar.SEPTEMBER, 2001),
//                date(22, Calendar.SEPTEMBER, 2001))));
//        s2.add(new Task("Revised Design Signoff",
//                new SimpleTimePeriod(date(25, Calendar.SEPTEMBER, 2001),
//                date(27, Calendar.SEPTEMBER, 2001))));
//        s2.add(new Task("Beta Implementation",
//                new SimpleTimePeriod(date(27, Calendar.SEPTEMBER, 2001),
//                date(30, Calendar.OCTOBER, 2001))));
//        s2.add(new Task("Testing",
//                new SimpleTimePeriod(date(31, Calendar.OCTOBER, 2001),
//                date(17, Calendar.NOVEMBER, 2001))));
//        s2.add(new Task("Final Implementation",
//                new SimpleTimePeriod(date(18, Calendar.NOVEMBER, 2001),
//                date(5, Calendar.DECEMBER, 2001))));
//        s2.add(new Task("Signoff",
//                new SimpleTimePeriod(date(10, Calendar.DECEMBER, 2001),
//                date(11, Calendar.DECEMBER, 2001))));

        final TaskSeriesCollection collection = new TaskSeriesCollection();
        collection.add(s1);
//        collection.add(s2);


        JFreeChart chart = org.jfree.chart.ChartFactory.createGanttChart(
                "Lining residues", // chart title
                "Residue", // domain axis label
                "Length", // range axis label
                collection, // data
                true, // include legend
                true, // tooltips
                false // urls
                );


        CategoryPlot plot = (CategoryPlot) chart.getPlot();


        Chart ch = new Chart("Plot", plot);

        return ch;
    }

    private static Date date(final int day, final int month, final int year) {

        final Calendar calendar = Calendar.getInstance();
        calendar.set(year, month, day);
        final Date result = calendar.getTime();
        return result;

    }
}
