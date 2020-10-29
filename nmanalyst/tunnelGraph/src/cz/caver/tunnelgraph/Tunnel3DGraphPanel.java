package cz.caver.tunnelgraph;

import cz.caver.tunnelgraph.calculators3d.Calculator3D;
import cz.caver.tunnelgraph.chartpanel.TunnelChartCrosshairEvent;
import cz.caver.tunnelgraph.chartpanel.TunnelChartCrosshairListener;
import cz.caver.tunnelgraph.chartpanel.TunnelChartPanel;
import cz.caver.tunnelgraph.jfreechart.ColorPaintScale;
import cz.caver.tunnelgraph.chart.TunnelChart;
import cz.caver.tunnelgraph.renderer.TunnelXYBlockRenderer;
import cz.caver.tunnelgraph.series.XYZSeries;
import cz.caver.tunnelgraph.series.XYZSeriesCollection;
import cz.caver.tunnelgraph.template.Template;
import cz.caver.tunnelgraph.template.TemplateManager;
import cz.caver.tunnelgraph.template.TemplateManagerException;
import cz.caver.tunnelgraph.tunnels.InteractionController;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYBlockRenderer;
import org.jfree.chart.title.PaintScaleLegend;
import org.jfree.chart.title.Title;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Exceptions;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class Tunnel3DGraphPanel extends JPanel implements GraphPanel, TunnelChartCrosshairListener {

    private TunnelChartPanel chartPanel;
    private ColorPaintScale globalColorPaintScale = new ColorPaintScale(0, 1);
    private boolean useGlobalPaintScale;
    private boolean filterData, markData, ligandPath;
    private double ligandSize;
    private Calculator3D calc;

    public Tunnel3DGraphPanel() {
        BoxLayout layout = new BoxLayout(this, BoxLayout.X_AXIS);
        setLayout(layout);

        try {
            TemplateManager templateManager = TemplateManager.getInstance();
            Template template = templateManager.getTemplates().iterator().next();

            final XYPlot plot = new XYPlot();
            plot.setDomainCrosshairLockedOnData(true);
            plot.setDomainAxis(new NumberAxis()); //FIXME: TG Added
            plot.setRangeAxis(new NumberAxis()); //FIXME: TG Added      

            String plotTitle = "";
            if (template != null && template.isShowTitle()) {
                plotTitle = "3D Chart";
            }
            TunnelChart chart = new TunnelChart(plotTitle, plot);
            chart.removeLegend();
            this.chartPanel = new TunnelChartPanel(chart);
            chartPanel.setTemplate(template);
            chartPanel.addExportAction(new Export3DAction(this));
            chartPanel.setMouseWheelEnabled(true);
            add(chartPanel);
            chartPanel.addChartCrosshairListener(this);

        } catch (TemplateManagerException ex) {
            Exceptions.printStackTrace(ex); //TODO
        }
    }

    public void clear() {
        chartPanel.enablePanel(false);
        final XYPlot plot = new XYPlot();
        TunnelChart chart = new TunnelChart("", plot);
        chart.removeLegend();
        //ChartTunnelManager.getInstance().removeListener(this);
        chartPanel.setChart(chart);
    }

    public void setCalculator(Calculator3D newCalc) {
        if (newCalc == null) {
            throw new IllegalArgumentException("Calculator cannot be null.");
        }

        this.calc = newCalc;

        NumberAxis axisX = new NumberAxis(calc.getFirstParam().getTitle());
        axisX.setStandardTickUnits(NumberAxis.createIntegerTickUnits());

        NumberAxis axisY = new NumberAxis(calc.getSecondParam().getTitle());
        axisY.setStandardTickUnits(NumberAxis.createIntegerTickUnits());

        NumberAxis axisZ = new NumberAxis(calc.getThirdParam().getTitle());

        XYZSeries serie = calc.getXYZSeries();

        XYBlockRenderer renderer = new TunnelXYBlockRenderer();
        renderer.setBlockWidth(1.0);
        renderer.setBlockHeight(1.0);

        ColorPaintScale scale = getPaintScale(serie.getMinZ(), serie.getMaxZ());
        renderer.setPaintScale(scale);

        XYPlot plot = (XYPlot) chartPanel.getChart().getPlot();
        plot.setRenderer(0, renderer);
        plot.setDomainAxis(0, axisX);
        plot.setRangeAxis(0, axisY);

        plot.mapDatasetToDomainAxis(0, 0);
        plot.mapDatasetToRangeAxis(0, 0);

        plot.setDomainCrosshairVisible(true);
        plot.setRangeCrosshairVisible(true);

        XYZSeriesCollection seriesCollection = new XYZSeriesCollection(serie);
        plot.setDataset(0, seriesCollection);

        JFreeChart chart = chartPanel.getChart();
        chart.setTitle(calc.toString());

        PaintScaleLegend legend = new PaintScaleLegend(scale, axisZ);
        legend.setPosition(RectangleEdge.RIGHT);
        legend.setBackgroundPaint(getBackground());
        legend.setMargin(50, 0, 50, 0);

        if (chart.getSubtitleCount() != 0) {
            chart.removeSubtitle(chart.getSubtitle(0));
        }
        chart.addSubtitle(0, legend);

        chartPanel.enablePanel(true);
    }

    public Calculator3D getCalculator() {
        return calc;
    }

    @Override
    public void crosshairPositionChanged(TunnelChartCrosshairEvent evt) {
        InteractionController.getInstance().pointSelected3D(evt.getX(), evt.getY());
    }

    private ColorPaintScale getPaintScale(double lowerBound, double upperBound) {
        return (useGlobalPaintScale && globalColorPaintScale != null) ? globalColorPaintScale : new ColorPaintScale(lowerBound, upperBound);
    }

    public void updateData() {
        double min, max;
        XYZSeries data, filtered;
        PathCalculator calculator = new PathCalculator();
        if (filterData) {
            data = calculator.filterData(ligandSize, calc.getXYZSeries());
        } else {
            data = calc.getXYZSeries();
        }
        XYZSeriesCollection seriesCollection = new XYZSeriesCollection(data);

        JFreeChart chart = chartPanel.getChart();
        XYPlot plot = (XYPlot) chart.getPlot();
        plot.setDataset(0, seriesCollection);

        if(markData){
            filtered = calculator.filterData(ligandSize, calc.getXYZSeries());
            min = filtered.getMinZ();
            max = filtered.getMaxZ();
        }else{
            min = data.getMinZ();
            max = data.getMaxZ();
        }
        
        XYBlockRenderer renderer = (XYBlockRenderer) plot.getRenderer(0);
        ColorPaintScale scale = getPaintScale(min, max);
        renderer.setPaintScale(scale);

        PaintScaleLegend legend = new PaintScaleLegend(scale, new NumberAxis(calc.getThirdParam().getTitle()));
        legend.setPosition(RectangleEdge.RIGHT);
        legend.setBackgroundPaint(getBackground());
        legend.setMargin(50, 0, 50, 0);

        if (chart.getSubtitleCount() > 0) {
            Title title = chart.getSubtitle(0);
            if (title != null) {
                chart.removeSubtitle(title);
            }
        }
        chart.addSubtitle(0, legend);

//        if (ligandPath) {
//            calculator.drawLigandPath(plot, ligandSize, data);
//        } else {
//            calculator.drawLigandPath(plot, ligandSize, new XYZSeries(1));
//        }
        if (markData) {
            calculator.markData(chart, plot, ligandSize, data);
        } else {
            calculator.markData(chart, plot, ligandSize, new XYZSeries(100));
        }
    }

    public ColorPaintScale getGlobalColorPaintScale() {
        return globalColorPaintScale;
    }

    public void setGlobalColorPaintScale(ColorPaintScale globalColorPaintScale) {
        this.globalColorPaintScale = globalColorPaintScale;
    }

    public void setUseGlobalPaintScale(boolean useGlobalPaintScale) {
        this.useGlobalPaintScale = useGlobalPaintScale;
    }

    public void setFilterData(boolean filterData) {
        this.filterData = filterData;
    }

    void setLigandPath(boolean ligandPath) {
        this.ligandPath = ligandPath;
    }

    public void setMarkData(boolean markData) {
        this.markData = markData;
    }

    public void setLigandSize(double ligandSize) {
        this.ligandSize = ligandSize;
    }

    public boolean isUseGlobalPaintScale() {
        return useGlobalPaintScale;
    }

    @Override
    public JFreeChart getChart() {
        return chartPanel.getChart();
    }

    @Override
    public int getChartWidth() {
        return chartPanel.getWidth();
    }

    @Override
    public int getChartHeight() {
        return chartPanel.getHeight();
    }

}
