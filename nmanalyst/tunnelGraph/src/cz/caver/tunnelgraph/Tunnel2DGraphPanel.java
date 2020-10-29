package cz.caver.tunnelgraph;

import com.caversoft.log.Log;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.chart.TunnelChart;
import cz.caver.tunnelgraph.chartpanel.TunnelChartCrosshairEvent;
import cz.caver.tunnelgraph.chartpanel.TunnelChartCrosshairListener;
import cz.caver.tunnelgraph.chartpanel.TunnelChartPanel;
import cz.caver.tunnelgraph.settings.TunnelGraphSettingsController;
import cz.caver.tunnelgraph.settings.TunnelGraphSettingsListener;
import cz.caver.tunnelgraph.template.Template;
import cz.caver.tunnelgraph.template.TemplateManager;
import cz.caver.tunnelgraph.template.TemplateManagerException;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSet;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSetCollection;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSetCollectionEvent;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSetCollectionListener;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSetEvent;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSetListener;
import cz.caver.tunnelgraph.tunnels.InteractionController;
import java.awt.Color;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.AxisLocation;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYItemRenderer;
import org.jfree.chart.renderer.xy.XYSplineRenderer;
import org.jfree.chart.title.LegendTitle;
import org.jfree.data.xy.XYDataset;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Lookup;

/**
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 *
 * @date $Id$
 */
public class Tunnel2DGraphPanel extends JPanel implements TunnelDataSetCollectionListener,
        TunnelDataSetListener, TunnelChartCrosshairListener, TunnelGraphSettingsListener, GraphPanel {

    private TunnelChartPanel chartPanel;
    private XYPlot plot;
    private TunnelDataSetCollection dataSetCollection;
    private boolean showShapes;
    /// that is active set or frozen set if there is no active one (or null if colection is empty)
    private TunnelDataSet lastDataSet;
    private Map<Param, NumberAxis> xAxes = new EnumMap<>(Param.class);
    private Map<Param, NumberAxis> yAxes = new EnumMap<>(Param.class);
    private final static Log log = new Log(Tunnel2DGraphPanel.class.getName());
    TunnelGraphSettingsController settingsController = Lookup.getDefault().lookup(TunnelGraphSettingsController.class);

    /**
     * Create new Tunnel2DChartPanel instance with disabled chartPanel.
     */
    public Tunnel2DGraphPanel() {
        BoxLayout layout = new BoxLayout(this, BoxLayout.X_AXIS);
        setLayout(layout);

        try {
            TemplateManager templateManager = TemplateManager.getInstance();
            Template template = templateManager.getTemplates().iterator().next();

            this.chartPanel = new TunnelChartPanel(createJFreeChart(template));
            chartPanel.setTemplate(template);
            chartPanel.addExportAction(new Export2DAction(this));
            chartPanel.setMouseWheelEnabled(true);
            init();
            add(chartPanel);

        } catch (TemplateManagerException ex) {
            log.error(ex.getMessage());
        }
    }

    private void init() {
        chartPanel.addChartCrosshairListener(this);
    }

    /**
     *
     * @return new JFreeChart instance
     */
    private TunnelChart createJFreeChart(Template template) {
        plot = new XYPlot();
        plot.setDomainCrosshairVisible(true);
        plot.setRangeCrosshairVisible(true);
        plot.setDomainAxis(new NumberAxis());
        plot.setRangeAxis(new NumberAxis());

        String plotTitle = "";
        if (template != null && template.isShowTitle()) {
            plotTitle = "2D Chart";
        }
        TunnelChart chart = new TunnelChart(plotTitle, TunnelChart.DEFAULT_TITLE_FONT, plot, false);
        return chart;
    }

    public boolean setShowShapes(boolean showShapes) {
        this.showShapes = showShapes;
        if (plot != null) {
            for (int i = 0; i < plot.getRendererCount(); i++) {
                XYItemRenderer renderer = plot.getRenderer(i);
                if (renderer != null && renderer instanceof XYSplineRenderer) {
                    ((XYSplineRenderer) renderer).setBaseShapesVisible(showShapes);
                }
            }
        }

        return true;
    }

    /**
     *
     * @param selection Selection to be associated with this chart panel. Null
     * permitted, panel will be set disabled.
     */
    public void setDataSetCollection(TunnelDataSetCollection dataSetCollection) {
        if (this.dataSetCollection != null) {
            this.dataSetCollection.removeListener(this);
        } else {
            settingsController.addSettingsListener(this);
        }

        this.dataSetCollection = dataSetCollection;

        if (dataSetCollection != null) {
            dataSetCollection.addListener(this);

            if (dataSetCollection.size() != 0) {
                addCalculators();
            }
        } else {
            settingsController.removeSettingsListener(this);
            clearChartPanel();
        }
    }

    public TunnelDataSetCollection getDataSetCollection() {
        return dataSetCollection;
    }

    private void clearChartPanel() {
        xAxes = new EnumMap<>(Param.class);
        yAxes = new EnumMap<>(Param.class);
        chartPanel.enablePanel(false);
        chartPanel.setChart(createJFreeChart(null));
    }

    private void addCalculators() {
        for (int i = 0; i < dataSetCollection.size(); i++) {
            TunnelDataSet dataSet = dataSetCollection.getDataSet(i);
            addDataSet(i, dataSet);
        }
    }

    private void addDataSet(int calcId, TunnelDataSet dataSet) {
        XYDataset xyDataset = dataSet.getSeriesCollection();
        XYSplineRenderer renderer = new XYSplineRenderer(settingsController.getInterpolation());
        renderer.setBaseShapesVisible(showShapes);
        plot.setRenderer(calcId, renderer);
        plot.setDataset(calcId, xyDataset);
        addDomainAxis(calcId, dataSet.getFirstParam(), plot);
        addRangeAxis(calcId, dataSet.getSecondParam(), plot);

        for (int i = 0; i < xyDataset.getSeriesCount(); i++) {
            Comparable<?> seriesKey = xyDataset.getSeriesKey(i);
            renderer.setSeriesVisible(i, dataSet.isVisible(seriesKey));
        }

        setSeriesLook(dataSet, calcId);
    }

    private void setSeriesLook(TunnelDataSet dataSet, int id) {
        XYItemRenderer renderer = plot.getRenderer(id);
        for (int i = 0; i < dataSet.getSeriesCount(); i++) {
            Comparable<?> seriesKey = plot.getDataset(id).getSeriesKey(i);
            renderer.setSeriesVisible(i, dataSet.isVisible(seriesKey));
            renderer.setSeriesPaint(i, dataSet.getPaint(seriesKey));
            renderer.setSeriesShape(i, dataSet.getShape(seriesKey));
        }

    }

    @Override
    public void tunnelDataSetAdded(TunnelDataSetCollectionEvent evt) {
        lastDataSet = evt.getTunnelDataSet();
        int id = evt.getTunnelDataSetId();

        lastDataSet.addListener(this);
        addDataSet(id, lastDataSet);
        setLegends();
        setAxisPosition();

        //chart might be disabled if there were no calculators
        if (!chartPanel.isPanelEnabled()) {
            chartPanel.enablePanel(true);

        }

        chartPanel.setTemplate(); //there might be new axis (axes) which need(s) to be set
    }

    @Override
    public void tunnelDataSetRemoved(TunnelDataSetCollectionEvent evt) {
        evt.getTunnelDataSet().removeListener(this);

        if (evt.getTunnelDataSet().equals(lastDataSet)) {
            if (dataSetCollection.size() != 0) {
                lastDataSet = dataSetCollection.getDataSet(dataSetCollection.size() - 1);
            } else {
                lastDataSet = null;
            }
        }

        clearChartPanel();
        addCalculators();
        setLegends();
        if (dataSetCollection.size() != 0) {
            chartPanel.enablePanel(true);
        }
    }

    @Override
    public void tunnelDataSetChanged(TunnelDataSetCollectionEvent evt) {
        lastDataSet.removeListener(this);
        TunnelDataSet newDataSet = evt.getTunnelDataSet();

        //last data set doen't have the same params (that means he doesn't come from the came calc)
        if (!lastDataSet.getFirstParam().equals(newDataSet.getFirstParam())
                || !lastDataSet.getSecondParam().equals(newDataSet.getSecondParam())) {
            clearChartPanel(); //it's not posible to remove corectly one dataset so the new plot is created
            addCalculators();
            chartPanel.enablePanel(true);
            lastDataSet = newDataSet;
            lastDataSet.addListener(this);
            setLegends();
            return;
        }

        lastDataSet = newDataSet;
        lastDataSet.addListener(this);
        int id = evt.getTunnelDataSetId();

        XYDataset seriesCollection = lastDataSet.getSeriesCollection();

        plot.setDataset(id, seriesCollection);
        setLegends();
        setSeriesLook(lastDataSet, id);

        //axes might be hidden - for example when all series with some items in previous data were invisible,
        //and now occure new non-empy series
        if (lastDataSet.someDataVisible()) {
            NumberAxis domainAxis = xAxes.get(lastDataSet.getFirstParam());
            domainAxis.setVisible(true);
            NumberAxis rangeAxis = yAxes.get(lastDataSet.getSecondParam());
            rangeAxis.setVisible(true);
        }
    }

    @Override
    public void visibilityChanged(TunnelDataSetEvent evt) {
        TunnelDataSet dataSet = evt.getTunnelDataSet();
        int id = dataSetCollection.indexOf(dataSet);
        Comparable<?> key = evt.getKey();

        plot.getRenderer(id).setSeriesVisible(
                plot.getDataset(id).indexOf(key),
                dataSet.isVisible(key));

        // we don't hide active calculator axes
        if (dataSet.equals(lastDataSet)) {
            return;
        }

        boolean domainAxisVisibility = true;
        boolean rangeAxisVisibility = true;

        if (!dataSet.isVisible(key) && !dataSet.someDataVisible()) {
            boolean hideDomainAxis = true;
            boolean hideRangeAxis = true;

            TunnelDataSet data;
            //check if domain or range axis is used with another dataset
            for (int i = 0; i < dataSetCollection.size(); i++) {
                data = dataSetCollection.getDataSet(i);
                if (data.getFirstParam().equals(dataSet.getFirstParam())
                        && !data.equals(dataSet) && data.someDataVisible()) {
                    hideDomainAxis = false;
                }

                if (data.getSecondParam().equals(dataSet.getSecondParam())
                        && !data.equals(dataSet) && data.someDataVisible()) {
                    hideRangeAxis = false;
                }
            }

            if (hideDomainAxis && !dataSet.getFirstParam().equals(lastDataSet.getFirstParam())) {
                domainAxisVisibility = false;
            }
            if (hideRangeAxis && !dataSet.getSecondParam().equals(lastDataSet.getSecondParam())) {
                rangeAxisVisibility = false;
            }
        }

        plot.getDomainAxisForDataset(id).setVisible(domainAxisVisibility);
        plot.getRangeAxisForDataset(id).setVisible(rangeAxisVisibility);
    }

    private void addDomainAxis(int id, Param param, XYPlot plot) {
        //find out if there is axis for first parametr or create it otherwise

        NumberAxis xAxis = xAxes.get(param);
        int domainAxisId;
        if (xAxis == null) {
            domainAxisId = xAxes.size();
            xAxis = new NumberAxis(param.getTitle());
            xAxes.put(param, xAxis);
            plot.setDomainAxis(domainAxisId, xAxis);
        } else {
            domainAxisId = plot.getDomainAxisIndex(xAxis);
            xAxis.setVisible(true); //in case it was hide due to calc. visibility change
        }

        if (Param.SNAPSHOT == param) {
            xAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        }

        plot.mapDatasetToDomainAxis(id, domainAxisId);
    }

    private void addRangeAxis(int id, Param param, XYPlot plot) {
        //find out if there is axis for second parametr or create it otherwise

        NumberAxis yAxis = yAxes.get(param);
        int rangeAxisId;
        if (yAxis == null) {
            rangeAxisId = yAxes.size();
            yAxis = new NumberAxis(param.getTitle());
            yAxes.put(param, yAxis);
            plot.setRangeAxis(rangeAxisId, yAxis);
        } else {
            rangeAxisId = plot.getRangeAxisIndex(yAxis);
            yAxis.setVisible(true); //in case it was hide due to calc. visibility change
        }
        plot.mapDatasetToRangeAxis(id, rangeAxisId);
    }

    @Override
    public void crosshairPositionChanged(TunnelChartCrosshairEvent evt) {
        InteractionController.getInstance().pointSelected2D(evt.getX(), evt.getY());
    }

    public XYSplineRenderer getRenderer(int id) {
        XYSplineRenderer renderer = (XYSplineRenderer) plot.getRenderer(id);

        return renderer;
    }

    private void setLegends() {
        TunnelChart chart = (TunnelChart) chartPanel.getChart();

        chart.clearLegends();

        TunnelDataSet dataSet;
        for (int i = 0; i < dataSetCollection.size(); i++) {
            dataSet = dataSetCollection.getDataSet(i);
            chart.addLegend(createLegend(dataSet));
        }
    }

    private LegendTitle createLegend(TunnelDataSet dataSet) {
        LegendTitle legend = new LegendTitle(dataSet);
        legend.setPosition(RectangleEdge.BOTTOM);
        legend.setBackgroundPaint(Color.WHITE);
        legend.setBorder(1, 1, 1, 1);
        legend.setMargin(0, 0, 5, 0);

        return legend;
    }

    private void setAxisPosition() {
        NumberAxis mainDomainAxis = xAxes.get(lastDataSet.getFirstParam());
        int mainDomainAxisIndex = plot.getDomainAxisIndex(mainDomainAxis);
        plot.setDomainAxisLocation(mainDomainAxisIndex, AxisLocation.BOTTOM_OR_LEFT);
        for (int i = 0; i < plot.getDomainAxisCount(); i++) {
            if (i != mainDomainAxisIndex) {
                plot.setDomainAxisLocation(i, AxisLocation.TOP_OR_RIGHT);
            }
        }

        NumberAxis mainRangeAxis = yAxes.get(lastDataSet.getSecondParam());
        int mainRangeAxisIndex = plot.getRangeAxisIndex(mainRangeAxis);
        plot.setRangeAxisLocation(mainRangeAxisIndex, AxisLocation.BOTTOM_OR_LEFT);
        for (int i = 0; i < plot.getRangeAxisCount(); i++) {
            if (i != mainRangeAxisIndex) {
                plot.setRangeAxisLocation(i, AxisLocation.TOP_OR_RIGHT);
            }
        }
    }

    @Override
    public void tunnelGraphSettingsChanched(String command) {
        if (command.equals(TunnelGraphSettingsController.INTERPOLATION_COMMAND)) {
            for (int i = 0; i < plot.getRendererCount(); i++) {
                XYSplineRenderer renderer = getRenderer(i);
                if (renderer != null) {
                    renderer.setPrecision(settingsController.getInterpolation());
                }
            }
        }
    }

    public XYPlot getPlot() {
        return plot;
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