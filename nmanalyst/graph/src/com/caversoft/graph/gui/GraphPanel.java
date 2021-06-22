package com.caversoft.graph.gui;

import com.caversoft.color.Color;
import com.caversoft.core.utilities.strings.StringUtilities;
import com.caversoft.graph.Graph;
import com.caversoft.graph.GraphSnapshotMode;
import com.caversoft.graph.GraphType;
import com.caversoft.graph.axis.AxisParameter;
import com.caversoft.graph.axis.AxisType;
import com.caversoft.graph.axis.DataType;
import com.caversoft.graph.axis.ParameterType;
import com.caversoft.graph.chart.Chart;
import com.caversoft.graph.chart.ChartFactory;
import com.caversoft.graph.chart.ChartType;
import static com.caversoft.graph.chart.ChartType.BAR;
import static com.caversoft.graph.chart.ChartType.GANTT;
import static com.caversoft.graph.chart.ChartType.HEAT_PLOT;
import static com.caversoft.graph.chart.ChartType.LINE;
import com.caversoft.graph.chart.TunnelDefaultCategoryDataset;
import com.caversoft.graph.renderer.BarChartRenderer;
import com.caversoft.graph.renderer.SnapshotBarChartLabelGenerator;
import com.caversoft.graph.renderer.SnapshotBarChartRenderer;
import com.caversoft.graph.renderer.TunnelBarChartLabelGenerator;
import com.caversoft.graph.renderer.TunnelBarChartRenderer;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.SpinnerNumberModel;
import org.jfree.chart.ChartMouseEvent;
import org.jfree.chart.ChartMouseListener;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.entity.CategoryItemEntity;
import org.jfree.chart.event.ChartChangeEvent;
import org.jfree.chart.event.ChartChangeListener;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.openide.util.Lookup;

/**
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public final class GraphPanel extends javax.swing.JPanel implements ChartChangeListener {

    private final Icon openedPropertiesIcon = new ImageIcon(GraphTopComponent.class.getResource("/resources/icons/arrow_left.png"));
    private final Icon collapsedPropertiesIcon = new ImageIcon(GraphTopComponent.class.getResource("/resources/icons/arrow_right.png"));
    private boolean programmaticChange;
    /**
     * Graph = graph configuration & data.
     */
    private Graph graph;
    /**
     * Graph title label (for graph tab).
     */
    private JLabel graphLabel;
    /**
     * Chart = graph visualization.
     */
    private Chart chart;
    private ChartPanel panel;
    /**
     * Bar chart.
     */
    private CategoryAxis barXAxis;
    private NumberAxis barYAxis;
    private CategoryPlot barPlot;
    private BarChartRenderer barRenderer;
    /**
     * Line chart.
     */
    private NumberAxis lineXAxis, lineYAxis;
    private XYPlot linePlot;
    private XYLineAndShapeRenderer lineRenderer;

    public GraphPanel(Graph graph) {
        this.graph = graph;
        initComponents();
        init();
    }

    private void initGraphSplitPane() {
        tunnelGraphSplitPane.addPropertyChangeListener(new PropertyChangeListener() {
            @Override
            public void propertyChange(PropertyChangeEvent evt) {
                if (((GraphSplitPane) tunnelGraphSplitPane).isOpened()) {
                    propertiesOpened();
                } else {
                    propertiesCollapsed();
                }
                updateUI();
            }
        });
        tunnelGraphSplitPane.setBorder(BorderFactory.createEmptyBorder());
    }

    private void init() {
        propertiesOpened();
        initGraphSplitPane();
        graphLabel = new JLabel(graph.getTitle());

        programmaticChange = true;
        ComboBoxModel<ChartType> chartTypeModel = new DefaultComboBoxModel<>(ChartType.values());
        //ComboBoxModel<ChartType> model = new DefaultComboBoxModel<>(ChartType.getValues(graphController.isDynamic() ? ChartDimension.CHART_3D : ChartDimension.CHART_2D));
        chartTypeComboBox.setModel(chartTypeModel);
        ComboBoxModel<GraphType> graphTypeModel = new DefaultComboBoxModel<>(GraphType.values());
        graphTypeComboBox.setModel(graphTypeModel);
        programmaticChange = false;

        refreshGUI();
        initDynamics();
    }

    public void refreshData() {
        //if (graph.hasTunnels()) {
        if (chart == null) {
            refreshChart();
        }
        switch (graph.getChartType()) {
            case BAR:
                ChartFactory.refreshBarChartData(graph, barRenderer, barPlot);
                optimizeRange(barYAxis, barOptimizeRangeCheckBox.isSelected());
                break;
            case LINE:
                ChartFactory.refreshLineChartData(graph, barRenderer, barPlot);

                optimizeRange(lineYAxis, barOptimizeRangeCheckBox.isSelected());
                break;
            case HEAT_PLOT:
//                return createHeatPlot(graph);
                break;
            case GANTT:
//                return createGanttChart(graph);
                break;
        }
        //}
        //refreshGUI();
    }

    /**
     * Chart is refreshed.
     */
    private void refreshChart() {
        chartPanel.removeAll();
        switch (graph.getChartType()) {
            case BAR:
                if (graph.getXAxisParameter() == AxisParameter.SNAPSHOT_NUMBER) {
                    barRenderer = new SnapshotBarChartRenderer();
                    barRenderer.setBaseItemLabelGenerator(new SnapshotBarChartLabelGenerator(graph));
                } else {
                    barRenderer = new TunnelBarChartRenderer();
                    barRenderer.setBaseItemLabelGenerator(new TunnelBarChartLabelGenerator(graph));
                }
                break;
            case LINE:
                break;
            case HEAT_PLOT:
                break;
            case GANTT:
                break;
        }

        chart = ChartFactory.createChart(graph, this, barRenderer);
        chart.addChangeListener(this);
        panel = new ChartPanel(chart);
        panel.addChartMouseListener(new ChartMouseListener() {
            @Override
            public void chartMouseClicked(ChartMouseEvent cme) {
                if (!(cme.getEntity() instanceof CategoryItemEntity))
                    return;

                CategoryItemEntity entity = (CategoryItemEntity) cme.getEntity();
                TunnelDefaultCategoryDataset dataset = (TunnelDefaultCategoryDataset) entity.getDataset();

                Comparable<?> rowKey = entity.getRowKey();
                Comparable<?> colKey = entity.getColumnKey();

                Tunnel t = dataset.getTunnel(rowKey, colKey);
                TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
                tunnelController.addActiveTunnel(t);

                /*

                CategoryItemEntity = cme.getEntity();
                TunnelDefaultCategoryDataset = 
//                System.out.println("chartEvent: " + s);
                if (s.contains("tun")) {
                    int tunIndex = s.indexOf("tun");
                    s = s.substring(tunIndex);
                    int commaIndex = s.indexOf(",");
                    s = s.substring(0, commaIndex);
                    //System.out.println(s);

                    for (Tunnel t : graph.getTunnels()) {
                        if (t.getName().equals(s)) {
//                            System.out.println("hit");
                            TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
                            tunnelController.addActiveTunnel(t);
                        }
                    }
                }
                */
            }

            @Override
            public void chartMouseMoved(ChartMouseEvent cme) {
                //
            }
        });
        chartPanel.add(panel);
        chartPanel.updateUI();
    }

//    public void refresh() {
    //programmaticComboboxChange = true;
    //chartTypeComboBox.setSelectedItem(graph.getChartType());
    //programmaticComboboxChange = false;
//    }
    public void refreshGUI() {
        setGUIEnabled(graph.hasTunnels());
        refreshAxes();
        initDynamics();
        refreshDynamics();
        refreshSettings();
    }

    private void refreshAxes() {
        for (AxisType axis : AxisType.values()) {
            if ((axis.getAxisType() & graph.getChartType().getAxisTypes()) == axis.getAxisType()) {
                setAxisVisible(axis, true);
                List<ParameterType> types = new ArrayList<>();
                DefaultComboBoxModel<AxisParameter> model;
                AxisParameter[] axisParameters;
                switch (axis) {
                    case DOMAIN:
                        if ((graph.getChartType() == ChartType.BAR)) {
                            types.add(ParameterType.SNAPSHOT_CATEGORY);
                            types.add(ParameterType.TUNNEL_CATEGORY);
                            //types = ParameterType.SNAPSHOT_CATEGORY | ParameterType.TUNNEL_CATEGORY;
                        } else {
                            types.add(ParameterType.SNAPSHOT_VALUE_SET);
                            //types = ParameterType.SNAPSHOT_VALUE_SET;
                        }
                        axisParameters = AxisParameter.getValues(types, axis.getAxisType(), (graph.isDynamic() || graph.hasMultipleSnapshotsInTunnels()) ? DataType.DYNAMIC : DataType.STATIC);
                        System.out.println(axisParameters);
                        model = new DefaultComboBoxModel<>(axisParameters);
                        xAxisComboBox.setModel(model);
                        if ((graph.getXAxisParameter() == null) || (!Arrays.asList(axisParameters).contains(graph.getXAxisParameter()))) {
                            graph.setXAxisParameter((AxisParameter) model.getSelectedItem());
                        } else {
                            xAxisComboBox.setSelectedItem(graph.getXAxisParameter());
                        }
                        break;
                    case RANGE:
                        if ((graph.getChartType() == ChartType.BAR)) {
                            types.add(ParameterType.SNAPSHOT_VALUE);
                            types.add(ParameterType.TUNNEL_VALUE);
                            //types = ParameterType.SNAPSHOT_VALUE | ParameterType.TUNNEL_VALUE;
                        } else {
                            types.add(ParameterType.SNAPSHOT_VALUE_SET);
                            //types = ParameterType.SNAPSHOT_VALUE_SET;
                        }
                        axisParameters = AxisParameter.getValues(types, axis.getAxisType(), graph.isDynamic() ? DataType.DYNAMIC : DataType.STATIC);
                        model = new DefaultComboBoxModel<>(axisParameters);
                        yAxisComboBox.setModel(model);
                        if ((graph.getYAxisParameter() == null) || (!Arrays.asList(axisParameters).contains(graph.getYAxisParameter()))) {
                            graph.setYAxisParameter((AxisParameter) model.getSelectedItem());
                        } else {
                            yAxisComboBox.setSelectedItem(graph.getYAxisParameter());
                        }
                        break;
                    case SCALE:
                        types.add(ParameterType.SNAPSHOT_VALUE_SET);
                        //types = ParameterType.SNAPSHOT_VALUE_SET;
                        axisParameters = AxisParameter.getValues(types, axis.getAxisType(), graph.isDynamic() ? DataType.DYNAMIC : DataType.STATIC);
                        model = new DefaultComboBoxModel<>(axisParameters);
                        zAxisComboBox.setModel(model);
                        if ((graph.getZAxisParameter() == null) || (!Arrays.asList(axisParameters).contains(graph.getZAxisParameter()))) {
                            graph.setZAxisParameter((AxisParameter) model.getSelectedItem());
                        } else {
                            zAxisComboBox.setSelectedItem(graph.getZAxisParameter());
                        }
                        break;
                }
            } else {
                setAxisVisible(axis, false);
            }
        }
        graphSetupPanel.updateUI();
    }

    private void refreshSettings() {
        refreshSettingsVisibility();
        graphTitleTextField.setText(graph.getTitle());
        titleCheckBox.setSelected(graph.isTitleVisible());
        axisLabelsCheckBox.setSelected(graph.isAxisLabelsVisible());
        axisValuesCheckBox.setSelected(graph.isAxisValuesVisible());
        switch (graph.getChartType()) {
            case BAR:
                barShowLegendCheckBox.setVisible(false);
                if (!graph.isDynamic() && !graph.hasMultipleSnapshotsInTunnels()) {
                    showSnapshotValueCheckBox.setVisible(false);
                }
                barValuesCheckBox.setSelected(graph.isValuesVisible());
                barOptimizeRangeCheckBox.setSelected(graph.isOptimizeRange());
                barShowLegendCheckBox.setSelected(graph.isLegendVisible());
                break;
            case LINE:
                break;
            case HEAT_PLOT:
                break;
            case GANTT:
                break;
        }
    }

    private void setDynamicsGUIVisible(boolean visible) {
        graphDynamicsPanel.setVisible(visible);
        allSnapshotsRadioButton.setVisible(visible);
        singleSnapshotRadioButton.setVisible(visible);
        snapshotSpinner.setVisible(visible);
        currentSnapshotCheckBox.setVisible(visible);
        snapshotRangeRadioButton.setVisible(visible);
        snapshotRangeFromSpinner.setVisible(visible);
        snapshotRangeToLabel.setVisible(visible);
        snapshotRangeToSpinner.setVisible(visible);
        snapshotListRadioButton.setVisible(visible);
        snapshotListTextField.setVisible(visible);
    }

    private void refreshSettingsVisibility() {
        setSettingsGUIVisible(false);
        switch (graph.getChartType()) {
            case BAR:
                setBarChartSettingsGUIVisible(true);
                break;
            case LINE:
                setLineChartSettingsGUIVisible(true);
                break;
            case HEAT_PLOT:
                setHeatPlotSettingsGUIVisible(true);
                break;
            case GANTT:
                setGanttChartSettingsGUIVisible(true);
                break;
        }
        propertiesPanel.updateUI();
    }

    private void setSettingsGUIVisible(boolean visible) {
        setBarChartSettingsGUIVisible(false);
        setLineChartSettingsGUIVisible(false);
        setHeatPlotSettingsGUIVisible(false);
        setGanttChartSettingsGUIVisible(false);
    }

    private void setBarChartSettingsGUIVisible(boolean visible) {
        barChartSettingsPanel.setVisible(visible);
        barShowLegendCheckBox.setVisible(visible);
        barValuesCheckBox.setVisible(visible);
        barOptimizeRangeCheckBox.setVisible(visible);
        showSnapshotValueCheckBox.setVisible(visible);
        barMaxWidthLabel.setVisible(visible);
        barMaxWidthPercentLabel.setVisible(visible);
        barMaxWidthSpinner.setVisible(visible);
    }

    private void setLineChartSettingsGUIVisible(boolean visible) {
        lineChartSettingsPanel.setVisible(visible);
        lineShowLegendCheckBox.setVisible(visible);
        lineGraphShowMarksCheckBox.setVisible(visible);
        lineGraphSmoothCurveCheckBox.setVisible(visible);
        lineValuesCheckBox.setVisible(visible);
        lineOptimizeRangeCheckBox.setVisible(visible);
    }

    private void setHeatPlotSettingsGUIVisible(boolean visible) {
        heatPlotSettingsPanel.setVisible(visible);
        heatShowLegendCheckBox.setVisible(visible);
        heatOptimizeRangeCheckBox.setVisible(visible);
    }

    private void setGanttChartSettingsGUIVisible(boolean visible) {
        ganttChartSettingsPanel.setVisible(visible);
        ganttShowLegendCheckBox.setVisible(visible);
        ganttOptimizeRangeCheckBox.setVisible(visible);
    }

    private void propertiesCollapsed() {
        collapseButton.setIcon(collapsedPropertiesIcon);
        collapseButton.setToolTipText("Open grap properties");
    }

    private void propertiesOpened() {
        collapseButton.setIcon(openedPropertiesIcon);
        collapseButton.setToolTipText("Collapse grap properties");
    }

    private void setAxesEnabled(AxisType axis, boolean enabled) {
        switch (axis) {
            case DOMAIN:
                xAxisLabel.setEnabled(enabled);
                xAxisComboBox.setEnabled(enabled);
                break;
            case RANGE:
                yAxisLabel.setEnabled(enabled);
                yAxisComboBox.setEnabled(enabled);
                break;
            case SCALE:
                zAxisLabel.setEnabled(enabled);
                zAxisComboBox.setEnabled(enabled);
                break;
        }
    }

    private void setAxisVisible(AxisType axis, boolean visible) {
        switch (axis) {
            case DOMAIN:
                xAxisLabel.setVisible(visible);
                xAxisComboBox.setVisible(visible);
                break;
            case RANGE:
                yAxisLabel.setVisible(visible);
                yAxisComboBox.setVisible(visible);
                break;
            case SCALE:
                zAxisLabel.setVisible(visible);
                zAxisComboBox.setVisible(visible);
                break;
        }
    }

//    private void setAxisModel(Axis axis, ComboBoxModel<AxisParameter> model) {
//        switch (axis) {
//            case DOMAIN:
//                xAxisComboBox.setModel(model);
//                graph.setXAxisParameter((AxisParameter) model.getSelectedItem());
//                break;
//            case RANGE:
//                yAxisComboBox.setModel(model);
//                graph.setYAxisParameter((AxisParameter) model.getSelectedItem());
//                break;
//            case SCALE:
//                zAxisComboBox.setModel(model);
//                graph.setZAxisParameter((AxisParameter) model.getSelectedItem());
//                break;
//        }
//    }
    private void initDynamics() {
        if (graph.isDynamic() || graph.hasMultipleSnapshotsInTunnels()) {
            switch (graph.getSnapshotMode()) {
                case ALL:
                    allSnapshotsRadioButton.setSelected(true);
                    break;
                case SINGLE:
                    setSnapshotGUIEnabled(true);
                    if (!graph.isDynamic()) {
                        currentSnapshotCheckBox.setEnabled(false);
                    }
                    singleSnapshotRadioButton.setSelected(true);
                    break;
                case SINGLE_SYNC:
                    setSnapshotGUIEnabled(true);
                    snapshotSpinner.setEnabled(false);
                    currentSnapshotCheckBox.setSelected(true);
                    break;
                case RANGE:
                    setSnapshotRangeGUIEnabled(true);
                    snapshotRangeRadioButton.setSelected(true);
                    break;
                case LIST:
                    setSnapshotListGUIEnabled(true);
                    snapshotListRadioButton.setSelected(true);
                    break;
            }
        }
    }

    public void refreshDynamics() {
        setDynamicsGUIVisible(graph.isDynamic() || graph.hasMultipleSnapshotsInTunnels());
        if (graph.isDynamic() || graph.hasMultipleSnapshotsInTunnels()) {
            setSnapshotGUIEnabled(false);
            setSnapshotRangeGUIEnabled(false);
            setSnapshotListGUIEnabled(false);

            switch (graph.getSnapshotMode()) {
                case ALL:
                    graph.setCurrentSnapshots(createSnapshotRange(1, graph.getSnapshotCount()));
                    break;
                case SINGLE:
                    setSnapshotGUIEnabled(true);
                    if (!graph.isDynamic()) {
                        currentSnapshotCheckBox.setEnabled(false);
                    }
                    graph.setCurrentSnapshot((Integer) snapshotSpinner.getValue());
                    ((SpinnerNumberModel) snapshotSpinner.getModel()).setMaximum(graph.getSnapshotCount());
                    break;
                case SINGLE_SYNC:
                    setSnapshotGUIEnabled(true);
                    ((SpinnerNumberModel) snapshotSpinner.getModel()).setMaximum(graph.getSnapshotCount());
                    if (!graph.getCurrentSnapshots().isEmpty()) {
                        snapshotSpinner.setValue(graph.getCurrentSnapshots().get(0));
                    }
                    snapshotSpinner.setEnabled(false);
                    break;
                case RANGE:
                    setSnapshotRangeGUIEnabled(true);
                    ((SpinnerNumberModel) snapshotRangeFromSpinner.getModel()).setMaximum(graph.getSnapshotCount());
                    ((SpinnerNumberModel) snapshotRangeToSpinner.getModel()).setMaximum(graph.getSnapshotCount());
                    graph.setCurrentSnapshots(createSnapshotRange((int) snapshotRangeFromSpinner.getValue(), (int) snapshotRangeToSpinner.getValue()));
                    break;
                case LIST:
                    setSnapshotListGUIEnabled(true);
                    graph.setCurrentSnapshots(StringUtilities.parseCSVToInt(snapshotListTextField.getText()));
                    break;
            }
        } else {
            showSnapshotValueCheckBox.setSelected(false);
        }
    }

    private void setGUIEnabled(boolean enabled) {
        setGraphTypeGUIEnabled(enabled);
        setGraphSetupGUIEnabled(enabled);
        setGraphDynamicsGUIEnabled(enabled);
        setChartSettingsGUIEnabled(enabled);
    }

    private void setGraphSetupGUIEnabled(boolean enabled) {
        graphSetupPanel.setEnabled(enabled);
        chartTypeLabel.setEnabled(enabled);
        chartTypeComboBox.setEnabled(enabled);
        for (AxisType axis : AxisType.values()) {
            setAxesEnabled(axis, enabled);
        }
        graphTitleLabel.setEnabled(enabled);
        graphTitleTextField.setEnabled(enabled);
    }

    private void setGraphDynamicsGUIEnabled(boolean enabled) {
        graphDynamicsPanel.setEnabled(enabled);
        allSnapshotsRadioButton.setEnabled(enabled);
        singleSnapshotRadioButton.setEnabled(enabled);
        setSnapshotGUIEnabled(enabled);
        setSnapshotRangeGUIEnabled(enabled);
        setSnapshotListGUIEnabled(enabled);
    }

    private void setSnapshotGUIEnabled(boolean enabled) {
        snapshotSpinner.setEnabled(enabled);
        currentSnapshotCheckBox.setEnabled(enabled);
    }

    private void setSnapshotRangeGUIEnabled(boolean enabled) {
        snapshotRangeFromSpinner.setEnabled(enabled);
        snapshotRangeToLabel.setEnabled(enabled);
        snapshotRangeToSpinner.setEnabled(enabled);
    }

    private void setSnapshotListGUIEnabled(boolean enabled) {
        snapshotListTextField.setEnabled(enabled);
    }

    private void setGraphTypeGUIEnabled(boolean enabled) {
        graphTypeLabel.setEnabled(enabled);
        graphTypeComboBox.setEnabled(enabled);
    }

    private void setChartSettingsGUIEnabled(boolean enabled) {
        settingsPanel.setEnabled(enabled);
        titleCheckBox.setEnabled(enabled);
        axisLabelsCheckBox.setEnabled(enabled);
        axisValuesCheckBox.setEnabled(enabled);
        setLineChartSettingsGUIEnabled(enabled);
        setBarChartSettingsGUIEnabled(enabled);
        setHeatPlotSettingsGUIEnabled(enabled);
        setGanttChartSettingsGUIEnabled(enabled);
    }

    private void setBarChartSettingsGUIEnabled(boolean enabled) {
        barChartSettingsPanel.setEnabled(enabled);
        barShowLegendCheckBox.setEnabled(enabled);
        barValuesCheckBox.setEnabled(enabled);
        barOptimizeRangeCheckBox.setEnabled(enabled);
        showSnapshotValueCheckBox.setEnabled(enabled);
        barMaxWidthLabel.setEnabled(enabled);
        barMaxWidthPercentLabel.setEnabled(enabled);
        barMaxWidthSpinner.setEnabled(enabled);
    }

    private void setLineChartSettingsGUIEnabled(boolean enabled) {
        lineChartSettingsPanel.setEnabled(enabled);
        lineShowLegendCheckBox.setEnabled(enabled);
        lineGraphShowMarksCheckBox.setEnabled(enabled);
        lineGraphSmoothCurveCheckBox.setEnabled(enabled);
        lineValuesCheckBox.setEnabled(enabled);
        lineOptimizeRangeCheckBox.setEnabled(enabled);
    }

    private void setHeatPlotSettingsGUIEnabled(boolean enabled) {
        heatPlotSettingsPanel.setEnabled(enabled);
        heatShowLegendCheckBox.setEnabled(enabled);
        heatOptimizeRangeCheckBox.setEnabled(enabled);
    }

    private void setGanttChartSettingsGUIEnabled(boolean enabled) {
        ganttChartSettingsPanel.setEnabled(enabled);
        ganttShowLegendCheckBox.setEnabled(enabled);
        ganttOptimizeRangeCheckBox.setEnabled(enabled);
    }

    public Graph getGraph() {
        return graph;
    }

    public JLabel getLabel() {
        return graphLabel;
    }

    public void setBarPlot(CategoryPlot barPlot) {
        this.barPlot = barPlot;
    }

    public void setBarChartRenderer(BarChartRenderer renderer) {
        this.barRenderer = renderer;
    }

    public void setBarXAxis(CategoryAxis barXAxis) {
        this.barXAxis = barXAxis;
    }

    public void setBarYAxis(NumberAxis barYAxis) {
        this.barYAxis = barYAxis;
    }

    public void setLineXAxis(NumberAxis lineXAxis) {
        this.lineXAxis = lineXAxis;
    }

    public void setLineYAxis(NumberAxis lineYAxis) {
        this.lineYAxis = lineYAxis;
    }

    public void setLinePlot(XYPlot linePlot) {
        this.linePlot = linePlot;
    }

    public void setLineRenderer(XYLineAndShapeRenderer lineRenderer) {
        this.lineRenderer = lineRenderer;
    }

    public void optimizeRange(NumberAxis axis, boolean optimize) {
        if (optimize) {
            barXAxis.setCategoryMargin(0.09d);
            if ((graph.getMaxValue() - graph.getMinValue()) != 0) {
                double reserve = (graph.getMaxValue() - graph.getMinValue()) / 10d;
                axis.setRange((graph.getMinValue() - reserve), (graph.getMaxValue() + reserve));
            }
        } else {
            panel.restoreAutoBounds();
        }
    }

    private List<Integer> createSnapshotRange(int from, int to) {
        List<Integer> range = new ArrayList<>();
        if (from > to) {
            for (int i = to - 1; i < from; i++) {
                range.add(i);
            }
        } else if (from == to) {
            range.add(from - 1);
        } else {
            for (int i = from - 1; i < to; i++) {
                range.add(i);
            }
        }
        return range;
    }

    @Override
    public void chartChanged(ChartChangeEvent cce) {
        titleCheckBox.setSelected(chart.getTitle() != null);
        axisLabelsCheckBox.setSelected((barXAxis.getLabel() != null) && (barYAxis.getLabel() != null));
        axisValuesCheckBox.setSelected((barXAxis.isTickLabelsVisible()) && (barYAxis.isTickLabelsVisible()));
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        dynamicsButtonGroup = new javax.swing.ButtonGroup();
        tunnelGraphSplitPane = new com.caversoft.graph.gui.GraphSplitPane();
        propertiesPanel = new javax.swing.JPanel();
        propertiesScrollPane = new javax.swing.JScrollPane();
        propertiesWrapperPanel = new javax.swing.JPanel();
        graphTypeComboBox = new javax.swing.JComboBox<>();
        heatPlotSettingsPanel = new javax.swing.JPanel();
        heatShowLegendCheckBox = new javax.swing.JCheckBox();
        heatOptimizeRangeCheckBox = new javax.swing.JCheckBox();
        graphDynamicsPanel = new javax.swing.JPanel();
        snapshotSpinner = new javax.swing.JSpinner();
        allSnapshotsRadioButton = new javax.swing.JRadioButton();
        singleSnapshotRadioButton = new javax.swing.JRadioButton();
        currentSnapshotCheckBox = new javax.swing.JCheckBox();
        snapshotRangeRadioButton = new javax.swing.JRadioButton();
        snapshotRangeFromSpinner = new javax.swing.JSpinner();
        snapshotRangeToLabel = new javax.swing.JLabel();
        snapshotRangeToSpinner = new javax.swing.JSpinner();
        snapshotListRadioButton = new javax.swing.JRadioButton();
        snapshotListTextField = new javax.swing.JTextField();
        ganttChartSettingsPanel = new javax.swing.JPanel();
        ganttShowLegendCheckBox = new javax.swing.JCheckBox();
        ganttOptimizeRangeCheckBox = new javax.swing.JCheckBox();
        lineChartSettingsPanel = new javax.swing.JPanel();
        lineGraphShowMarksCheckBox = new javax.swing.JCheckBox();
        lineGraphSmoothCurveCheckBox = new javax.swing.JCheckBox();
        lineValuesCheckBox = new javax.swing.JCheckBox();
        lineOptimizeRangeCheckBox = new javax.swing.JCheckBox();
        lineShowLegendCheckBox = new javax.swing.JCheckBox();
        graphSetupPanel = new javax.swing.JPanel();
        chartTypeLabel = new javax.swing.JLabel();
        chartTypeComboBox = new javax.swing.JComboBox<>();
        xAxisLabel = new javax.swing.JLabel();
        yAxisLabel = new javax.swing.JLabel();
        zAxisLabel = new javax.swing.JLabel();
        xAxisComboBox = new javax.swing.JComboBox<>();
        yAxisComboBox = new javax.swing.JComboBox<>();
        zAxisComboBox = new javax.swing.JComboBox<>();
        graphTitleLabel = new javax.swing.JLabel();
        graphTitleTextField = new javax.swing.JTextField();
        graphTypeLabel = new javax.swing.JLabel();
        collapseButton = new javax.swing.JButton();
        settingsPanel = new javax.swing.JPanel();
        axisLabelsCheckBox = new javax.swing.JCheckBox();
        axisValuesCheckBox = new javax.swing.JCheckBox();
        titleCheckBox = new javax.swing.JCheckBox();
        barChartSettingsPanel = new javax.swing.JPanel();
        barMaxWidthLabel = new javax.swing.JLabel();
        barValuesCheckBox = new javax.swing.JCheckBox();
        barMaxWidthPercentLabel = new javax.swing.JLabel();
        barMaxWidthSpinner = new javax.swing.JSpinner();
        barOptimizeRangeCheckBox = new javax.swing.JCheckBox();
        showSnapshotValueCheckBox = new javax.swing.JCheckBox();
        barShowLegendCheckBox = new javax.swing.JCheckBox();
        chartScrollPane = new javax.swing.JScrollPane();
        chartPanel = new javax.swing.JPanel();

        tunnelGraphSplitPane.setDividerLocation(250);

        propertiesPanel.setMinimumSize(new java.awt.Dimension(30, 0));

        propertiesWrapperPanel.setPreferredSize(new java.awt.Dimension(245, 707));

        org.openide.awt.Mnemonics.setLocalizedText(heatShowLegendCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.heatShowLegendCheckBox.text")); // NOI18N
        heatShowLegendCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                heatShowLegendCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(heatOptimizeRangeCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.heatOptimizeRangeCheckBox.text")); // NOI18N
        heatOptimizeRangeCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                heatOptimizeRangeCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout heatPlotSettingsPanelLayout = new javax.swing.GroupLayout(heatPlotSettingsPanel);
        heatPlotSettingsPanel.setLayout(heatPlotSettingsPanelLayout);
        heatPlotSettingsPanelLayout.setHorizontalGroup(
            heatPlotSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(heatPlotSettingsPanelLayout.createSequentialGroup()
                .addGap(3, 3, 3)
                .addGroup(heatPlotSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(heatOptimizeRangeCheckBox)
                    .addComponent(heatShowLegendCheckBox))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        heatPlotSettingsPanelLayout.setVerticalGroup(
            heatPlotSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(heatPlotSettingsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addComponent(heatShowLegendCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(heatOptimizeRangeCheckBox)
                .addContainerGap())
        );

        graphDynamicsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.graphDynamicsPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        snapshotSpinner.setModel(new javax.swing.SpinnerNumberModel(Integer.valueOf(1), Integer.valueOf(1), null, Integer.valueOf(1)));
        snapshotSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                snapshotSpinnerStateChanged(evt);
            }
        });

        dynamicsButtonGroup.add(allSnapshotsRadioButton);
        org.openide.awt.Mnemonics.setLocalizedText(allSnapshotsRadioButton, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.allSnapshotsRadioButton.text")); // NOI18N
        allSnapshotsRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                allSnapshotsRadioButtonActionPerformed(evt);
            }
        });

        dynamicsButtonGroup.add(singleSnapshotRadioButton);
        org.openide.awt.Mnemonics.setLocalizedText(singleSnapshotRadioButton, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.singleSnapshotRadioButton.text")); // NOI18N
        singleSnapshotRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                singleSnapshotRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(currentSnapshotCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.currentSnapshotCheckBox.text")); // NOI18N
        currentSnapshotCheckBox.setToolTipText(org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.currentSnapshotCheckBox.toolTipText")); // NOI18N
        currentSnapshotCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                currentSnapshotCheckBoxActionPerformed(evt);
            }
        });

        dynamicsButtonGroup.add(snapshotRangeRadioButton);
        org.openide.awt.Mnemonics.setLocalizedText(snapshotRangeRadioButton, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.snapshotRangeRadioButton.text")); // NOI18N
        snapshotRangeRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                snapshotRangeRadioButtonActionPerformed(evt);
            }
        });

        snapshotRangeFromSpinner.setModel(new javax.swing.SpinnerNumberModel(Integer.valueOf(1), Integer.valueOf(1), null, Integer.valueOf(1)));
        snapshotRangeFromSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                snapshotRangeFromSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(snapshotRangeToLabel, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.snapshotRangeToLabel.text")); // NOI18N

        snapshotRangeToSpinner.setModel(new javax.swing.SpinnerNumberModel(Integer.valueOf(1), Integer.valueOf(1), null, Integer.valueOf(1)));
        snapshotRangeToSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                snapshotRangeToSpinnerStateChanged(evt);
            }
        });

        dynamicsButtonGroup.add(snapshotListRadioButton);
        org.openide.awt.Mnemonics.setLocalizedText(snapshotListRadioButton, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.snapshotListRadioButton.text")); // NOI18N
        snapshotListRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                snapshotListRadioButtonActionPerformed(evt);
            }
        });

        snapshotListTextField.setText(org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.snapshotListTextField.text")); // NOI18N
        snapshotListTextField.setFocusable(false);
        snapshotListTextField.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                snapshotListTextFieldKeyReleased(evt);
            }
            public void keyTyped(java.awt.event.KeyEvent evt) {
                snapshotListTextFieldKeyTyped(evt);
            }
        });

        javax.swing.GroupLayout graphDynamicsPanelLayout = new javax.swing.GroupLayout(graphDynamicsPanel);
        graphDynamicsPanel.setLayout(graphDynamicsPanelLayout);
        graphDynamicsPanelLayout.setHorizontalGroup(
            graphDynamicsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(graphDynamicsPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(graphDynamicsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(graphDynamicsPanelLayout.createSequentialGroup()
                        .addComponent(snapshotListRadioButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(snapshotListTextField))
                    .addGroup(graphDynamicsPanelLayout.createSequentialGroup()
                        .addGroup(graphDynamicsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(graphDynamicsPanelLayout.createSequentialGroup()
                                .addComponent(singleSnapshotRadioButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(snapshotSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 45, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(currentSnapshotCheckBox))
                            .addComponent(allSnapshotsRadioButton)
                            .addGroup(graphDynamicsPanelLayout.createSequentialGroup()
                                .addComponent(snapshotRangeRadioButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(snapshotRangeFromSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 45, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(snapshotRangeToLabel)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(snapshotRangeToSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 45, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        graphDynamicsPanelLayout.setVerticalGroup(
            graphDynamicsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, graphDynamicsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addComponent(allSnapshotsRadioButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(graphDynamicsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(singleSnapshotRadioButton)
                    .addComponent(snapshotSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(currentSnapshotCheckBox))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(graphDynamicsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(snapshotRangeRadioButton)
                    .addComponent(snapshotRangeFromSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(snapshotRangeToLabel)
                    .addComponent(snapshotRangeToSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(graphDynamicsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(snapshotListRadioButton)
                    .addComponent(snapshotListTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );

        org.openide.awt.Mnemonics.setLocalizedText(ganttShowLegendCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.ganttShowLegendCheckBox.text")); // NOI18N
        ganttShowLegendCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ganttShowLegendCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(ganttOptimizeRangeCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.ganttOptimizeRangeCheckBox.text")); // NOI18N
        ganttOptimizeRangeCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ganttOptimizeRangeCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout ganttChartSettingsPanelLayout = new javax.swing.GroupLayout(ganttChartSettingsPanel);
        ganttChartSettingsPanel.setLayout(ganttChartSettingsPanelLayout);
        ganttChartSettingsPanelLayout.setHorizontalGroup(
            ganttChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(ganttChartSettingsPanelLayout.createSequentialGroup()
                .addGap(3, 3, 3)
                .addGroup(ganttChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(ganttOptimizeRangeCheckBox)
                    .addComponent(ganttShowLegendCheckBox))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        ganttChartSettingsPanelLayout.setVerticalGroup(
            ganttChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(ganttChartSettingsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addComponent(ganttShowLegendCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(ganttOptimizeRangeCheckBox)
                .addContainerGap())
        );

        org.openide.awt.Mnemonics.setLocalizedText(lineGraphShowMarksCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.lineGraphShowMarksCheckBox.text")); // NOI18N
        lineGraphShowMarksCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                lineGraphShowMarksCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(lineGraphSmoothCurveCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.lineGraphSmoothCurveCheckBox.text")); // NOI18N
        lineGraphSmoothCurveCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                lineGraphSmoothCurveCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(lineValuesCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.lineValuesCheckBox.text")); // NOI18N
        lineValuesCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                lineValuesCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(lineOptimizeRangeCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.lineOptimizeRangeCheckBox.text")); // NOI18N
        lineOptimizeRangeCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                lineOptimizeRangeCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(lineShowLegendCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.lineShowLegendCheckBox.text")); // NOI18N
        lineShowLegendCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                lineShowLegendCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout lineChartSettingsPanelLayout = new javax.swing.GroupLayout(lineChartSettingsPanel);
        lineChartSettingsPanel.setLayout(lineChartSettingsPanelLayout);
        lineChartSettingsPanelLayout.setHorizontalGroup(
            lineChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(lineChartSettingsPanelLayout.createSequentialGroup()
                .addGap(3, 3, 3)
                .addGroup(lineChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lineGraphSmoothCurveCheckBox)
                    .addComponent(lineValuesCheckBox)
                    .addComponent(lineOptimizeRangeCheckBox)
                    .addComponent(lineGraphShowMarksCheckBox)
                    .addComponent(lineShowLegendCheckBox))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        lineChartSettingsPanelLayout.setVerticalGroup(
            lineChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(lineChartSettingsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addComponent(lineGraphShowMarksCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lineShowLegendCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lineGraphSmoothCurveCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lineValuesCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lineOptimizeRangeCheckBox)
                .addGap(0, 0, 0))
        );

        graphSetupPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.graphSetupPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(chartTypeLabel, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.chartTypeLabel.text")); // NOI18N

        chartTypeComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chartTypeComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(xAxisLabel, com.caversoft.graph.axis.AxisType.DOMAIN.toString() + ":");
        xAxisLabel.setToolTipText(org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.xAxisLabel.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(yAxisLabel, com.caversoft.graph.axis.AxisType.RANGE.toString() + ":");

        org.openide.awt.Mnemonics.setLocalizedText(zAxisLabel, com.caversoft.graph.axis.AxisType.SCALE.toString() + ":");

        xAxisComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                xAxisComboBoxActionPerformed(evt);
            }
        });

        yAxisComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                yAxisComboBoxActionPerformed(evt);
            }
        });

        zAxisComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                zAxisComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(graphTitleLabel, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.graphTitleLabel.text")); // NOI18N

        graphTitleTextField.setText(org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.graphTitleTextField.text")); // NOI18N
        graphTitleTextField.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                graphTitleTextFieldKeyReleased(evt);
            }
        });

        javax.swing.GroupLayout graphSetupPanelLayout = new javax.swing.GroupLayout(graphSetupPanel);
        graphSetupPanel.setLayout(graphSetupPanelLayout);
        graphSetupPanelLayout.setHorizontalGroup(
            graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, graphSetupPanelLayout.createSequentialGroup()
                .addGap(3, 3, 3)
                .addGroup(graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(yAxisLabel)
                        .addComponent(zAxisLabel)
                        .addComponent(chartTypeLabel)
                        .addComponent(xAxisLabel, javax.swing.GroupLayout.Alignment.TRAILING))
                    .addComponent(graphTitleLabel))
                .addGap(5, 5, 5)
                .addGroup(graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(graphTitleTextField)
                    .addComponent(zAxisComboBox, javax.swing.GroupLayout.Alignment.LEADING, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(yAxisComboBox, javax.swing.GroupLayout.Alignment.LEADING, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(xAxisComboBox, javax.swing.GroupLayout.Alignment.LEADING, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(chartTypeComboBox, javax.swing.GroupLayout.Alignment.LEADING, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(5, 5, 5))
        );
        graphSetupPanelLayout.setVerticalGroup(
            graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(graphSetupPanelLayout.createSequentialGroup()
                .addGap(3, 3, 3)
                .addGroup(graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(xAxisLabel)
                    .addComponent(xAxisComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(5, 5, 5)
                .addGroup(graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(yAxisLabel)
                    .addComponent(yAxisComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(5, 5, 5)
                .addGroup(graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(zAxisLabel)
                    .addComponent(zAxisComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(chartTypeLabel)
                    .addComponent(chartTypeComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(graphSetupPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(graphTitleLabel)
                    .addComponent(graphTitleTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );

        org.openide.awt.Mnemonics.setLocalizedText(graphTypeLabel, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.graphTypeLabel.text")); // NOI18N

        collapseButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/icons/arrow_left.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(collapseButton, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.collapseButton.text")); // NOI18N
        collapseButton.setToolTipText(org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.collapseButton.toolTipText")); // NOI18N
        collapseButton.setMargin(new java.awt.Insets(3, 2, 1, 2));
        collapseButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                collapseButtonActionPerformed(evt);
            }
        });

        settingsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.settingsPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(axisLabelsCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.axisLabelsCheckBox.text")); // NOI18N
        axisLabelsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                axisLabelsCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(axisValuesCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.axisValuesCheckBox.text")); // NOI18N
        axisValuesCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                axisValuesCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(titleCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.titleCheckBox.text")); // NOI18N
        titleCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                titleCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(barMaxWidthLabel, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.barMaxWidthLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(barValuesCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.barValuesCheckBox.text")); // NOI18N
        barValuesCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                barValuesCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(barMaxWidthPercentLabel, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.barMaxWidthPercentLabel.text")); // NOI18N

        barMaxWidthSpinner.setModel(new javax.swing.SpinnerNumberModel(graph.getMaxBarWidth(), 1, 100, 3));
        barMaxWidthSpinner.addPropertyChangeListener(new java.beans.PropertyChangeListener() {
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                barMaxWidthSpinnerPropertyChange(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(barOptimizeRangeCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.barOptimizeRangeCheckBox.text")); // NOI18N
        barOptimizeRangeCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                barOptimizeRangeCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(showSnapshotValueCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.showSnapshotValueCheckBox.text")); // NOI18N
        showSnapshotValueCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showSnapshotValueCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(barShowLegendCheckBox, org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.barShowLegendCheckBox.text")); // NOI18N
        barShowLegendCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                barShowLegendCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout barChartSettingsPanelLayout = new javax.swing.GroupLayout(barChartSettingsPanel);
        barChartSettingsPanel.setLayout(barChartSettingsPanelLayout);
        barChartSettingsPanelLayout.setHorizontalGroup(
            barChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(barChartSettingsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addGroup(barChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(barOptimizeRangeCheckBox)
                    .addComponent(barShowLegendCheckBox)
                    .addComponent(barValuesCheckBox)
                    .addGroup(barChartSettingsPanelLayout.createSequentialGroup()
                        .addGap(5, 5, 5)
                        .addComponent(barMaxWidthLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(barMaxWidthSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(barMaxWidthPercentLabel))
                    .addComponent(showSnapshotValueCheckBox))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        barChartSettingsPanelLayout.setVerticalGroup(
            barChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(barChartSettingsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addComponent(barShowLegendCheckBox)
                .addGap(0, 0, 0)
                .addComponent(barValuesCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(barOptimizeRangeCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(showSnapshotValueCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(barChartSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(barMaxWidthSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(barMaxWidthLabel)
                    .addComponent(barMaxWidthPercentLabel))
                .addContainerGap())
        );

        javax.swing.GroupLayout settingsPanelLayout = new javax.swing.GroupLayout(settingsPanel);
        settingsPanel.setLayout(settingsPanelLayout);
        settingsPanelLayout.setHorizontalGroup(
            settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(settingsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(barChartSettingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(settingsPanelLayout.createSequentialGroup()
                        .addGroup(settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(axisLabelsCheckBox)
                            .addComponent(titleCheckBox)
                            .addComponent(axisValuesCheckBox))
                        .addContainerGap())))
        );
        settingsPanelLayout.setVerticalGroup(
            settingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(settingsPanelLayout.createSequentialGroup()
                .addComponent(titleCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(axisLabelsCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(axisValuesCheckBox)
                .addGap(0, 0, 0)
                .addComponent(barChartSettingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0))
        );

        javax.swing.GroupLayout propertiesWrapperPanelLayout = new javax.swing.GroupLayout(propertiesWrapperPanel);
        propertiesWrapperPanel.setLayout(propertiesWrapperPanelLayout);
        propertiesWrapperPanelLayout.setHorizontalGroup(
            propertiesWrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(propertiesWrapperPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addGroup(propertiesWrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(propertiesWrapperPanelLayout.createSequentialGroup()
                        .addGap(5, 5, 5)
                        .addComponent(collapseButton, javax.swing.GroupLayout.PREFERRED_SIZE, 19, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(graphTypeLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(graphTypeComboBox, 0, 150, Short.MAX_VALUE)
                        .addGap(10, 10, 10))
                    .addComponent(graphSetupPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(graphDynamicsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(ganttChartSettingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(heatPlotSettingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(settingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(lineChartSettingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(1, 1, 1))
        );
        propertiesWrapperPanelLayout.setVerticalGroup(
            propertiesWrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(propertiesWrapperPanelLayout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(propertiesWrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(collapseButton)
                    .addComponent(graphTypeLabel)
                    .addComponent(graphTypeComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(graphSetupPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(graphDynamicsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(settingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lineChartSettingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(heatPlotSettingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(ganttChartSettingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        settingsPanel.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(GraphPanel.class, "GraphPanel.settingsPanel.AccessibleContext.accessibleName")); // NOI18N

        propertiesScrollPane.setViewportView(propertiesWrapperPanel);

        javax.swing.GroupLayout propertiesPanelLayout = new javax.swing.GroupLayout(propertiesPanel);
        propertiesPanel.setLayout(propertiesPanelLayout);
        propertiesPanelLayout.setHorizontalGroup(
            propertiesPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(propertiesScrollPane, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 249, Short.MAX_VALUE)
        );
        propertiesPanelLayout.setVerticalGroup(
            propertiesPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(propertiesScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 843, Short.MAX_VALUE)
        );

        tunnelGraphSplitPane.setLeftComponent(propertiesPanel);

        chartScrollPane.setBorder(null);

        chartPanel.setBackground(new java.awt.Color(255, 255, 255));
        chartPanel.setLayout(new javax.swing.BoxLayout(chartPanel, javax.swing.BoxLayout.X_AXIS));
        chartScrollPane.setViewportView(chartPanel);

        tunnelGraphSplitPane.setRightComponent(chartScrollPane);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(tunnelGraphSplitPane, javax.swing.GroupLayout.DEFAULT_SIZE, 667, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(tunnelGraphSplitPane)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void collapseButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_collapseButtonActionPerformed
        if (((GraphSplitPane) tunnelGraphSplitPane).isOpened()) {
            ((GraphSplitPane) tunnelGraphSplitPane).collapse();
            propertiesCollapsed();
        } else {
            ((GraphSplitPane) tunnelGraphSplitPane).open();
            propertiesOpened();
        }
    }//GEN-LAST:event_collapseButtonActionPerformed

    private void lineGraphSmoothCurveCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_lineGraphSmoothCurveCheckBoxActionPerformed
//        graph.setSmoothLines(lineGraphSmoothCurveCheckBox.isSelected());
//        if (!programmaticComboboxChange) {
//            refreshChart();
//        }
    }//GEN-LAST:event_lineGraphSmoothCurveCheckBoxActionPerformed

    private void chartTypeComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chartTypeComboBoxActionPerformed
        graph.setChartType((ChartType) chartTypeComboBox.getSelectedItem());
        if (!programmaticChange) {
            refreshAxes();
            refreshSettings();

        }
    }//GEN-LAST:event_chartTypeComboBoxActionPerformed

    private void xAxisComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_xAxisComboBoxActionPerformed
        graph.setXAxisParameter((AxisParameter) xAxisComboBox.getSelectedItem());
        if (!programmaticChange) {
            refreshChart();
            refreshData();
        }
    }//GEN-LAST:event_xAxisComboBoxActionPerformed

    private void yAxisComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_yAxisComboBoxActionPerformed
        graph.setYAxisParameter((AxisParameter) yAxisComboBox.getSelectedItem());
        if (!programmaticChange) {
            refreshData();
        }
    }//GEN-LAST:event_yAxisComboBoxActionPerformed

    private void zAxisComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_zAxisComboBoxActionPerformed
        graph.setZAxisParameter((AxisParameter) zAxisComboBox.getSelectedItem());
        if (!programmaticChange) {
            refreshData();
        }
    }//GEN-LAST:event_zAxisComboBoxActionPerformed

    private void lineValuesCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_lineValuesCheckBoxActionPerformed
//        graph.setValuesVisible(lineValuesCheckBox.isSelected());
//        if (!programmaticComboboxChange) {
//            refreshChart();
//        }
    }//GEN-LAST:event_lineValuesCheckBoxActionPerformed

    private void lineGraphShowMarksCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_lineGraphShowMarksCheckBoxActionPerformed
//        graph.setLineMarksVisible(lineGraphShowMarksCheckBox.isSelected());
//        if (!programmaticComboboxChange) {
//            refreshChart();
//        }
    }//GEN-LAST:event_lineGraphShowMarksCheckBoxActionPerformed

    private void allSnapshotsRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_allSnapshotsRadioButtonActionPerformed
        graph.setSnapshotMode(GraphSnapshotMode.ALL);
        if (!programmaticChange) {
            refreshDynamics();
            refreshData();
        }
    }//GEN-LAST:event_allSnapshotsRadioButtonActionPerformed

    private void singleSnapshotRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_singleSnapshotRadioButtonActionPerformed
        graph.setSnapshotMode(GraphSnapshotMode.SINGLE);
        currentSnapshotCheckBox.setSelected(false);
        if (!programmaticChange) {
            refreshDynamics();
            refreshData();
        }
    }//GEN-LAST:event_singleSnapshotRadioButtonActionPerformed

    private void snapshotSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_snapshotSpinnerStateChanged
        graph.setCurrentSnapshot((Integer) snapshotSpinner.getValue() - 1);
        if (!programmaticChange) {
            refreshData();
        }
    }//GEN-LAST:event_snapshotSpinnerStateChanged

    private void currentSnapshotCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_currentSnapshotCheckBoxActionPerformed
        if (currentSnapshotCheckBox.isSelected()) {
            graph.setSnapshotMode(GraphSnapshotMode.SINGLE_SYNC);
        } else {
            graph.setSnapshotMode(GraphSnapshotMode.SINGLE);
        }
        if (!programmaticChange) {
            refreshDynamics();
            refreshData();
        }
    }//GEN-LAST:event_currentSnapshotCheckBoxActionPerformed

    private void lineOptimizeRangeCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_lineOptimizeRangeCheckBoxActionPerformed
//        graph.setOptimizeRange(lineOptimizeRangeCheckBox.isSelected());
//        if (!programmaticComboboxChange) {
//            refreshChart();
//        }
    }//GEN-LAST:event_lineOptimizeRangeCheckBoxActionPerformed

    private void lineShowLegendCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_lineShowLegendCheckBoxActionPerformed
//        graph.setLegendVisible(lineShowLegendCheckBox.isSelected());
//        if (!programmaticComboboxChange) {
//            refreshChart();
//        }
    }//GEN-LAST:event_lineShowLegendCheckBoxActionPerformed

    private void snapshotRangeRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_snapshotRangeRadioButtonActionPerformed
        graph.setSnapshotMode(GraphSnapshotMode.RANGE);
        if (!programmaticChange) {
            refreshDynamics();
            refreshData();
        }
    }//GEN-LAST:event_snapshotRangeRadioButtonActionPerformed

    private void axisLabelsCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_axisLabelsCheckBoxActionPerformed
        graph.setAxisLabelsVisible(axisLabelsCheckBox.isSelected());
        if (!programmaticChange) {
            if (axisLabelsCheckBox.isSelected()) {
                barXAxis.setLabel(graph.getXAxisParameter().getTitle());
                barYAxis.setLabel(graph.getYAxisParameter().getTitle());
            } else {
                barXAxis.setLabel(null);
                barYAxis.setLabel(null);
            }
        }
    }//GEN-LAST:event_axisLabelsCheckBoxActionPerformed

    private void barValuesCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_barValuesCheckBoxActionPerformed
        graph.setValuesVisible(barValuesCheckBox.isSelected());
        barRenderer.setBaseItemLabelsVisible(showSnapshotValueCheckBox.isSelected() || barValuesCheckBox.isSelected());
        barRenderer.setValueLabelsVisible(barValuesCheckBox.isSelected());
    }//GEN-LAST:event_barValuesCheckBoxActionPerformed

    private void barOptimizeRangeCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_barOptimizeRangeCheckBoxActionPerformed
        graph.setOptimizeRange(barOptimizeRangeCheckBox.isSelected());
        optimizeRange(barYAxis, barOptimizeRangeCheckBox.isSelected());
    }//GEN-LAST:event_barOptimizeRangeCheckBoxActionPerformed

    private void barShowLegendCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_barShowLegendCheckBoxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_barShowLegendCheckBoxActionPerformed

    private void ganttShowLegendCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ganttShowLegendCheckBoxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_ganttShowLegendCheckBoxActionPerformed

    private void ganttOptimizeRangeCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ganttOptimizeRangeCheckBoxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_ganttOptimizeRangeCheckBoxActionPerformed

    private void heatShowLegendCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_heatShowLegendCheckBoxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_heatShowLegendCheckBoxActionPerformed

    private void heatOptimizeRangeCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_heatOptimizeRangeCheckBoxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_heatOptimizeRangeCheckBoxActionPerformed

    private void snapshotListRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_snapshotListRadioButtonActionPerformed
        graph.setSnapshotMode(GraphSnapshotMode.LIST);
        if (!programmaticChange) {
            refreshDynamics();
            refreshData();
        }
    }//GEN-LAST:event_snapshotListRadioButtonActionPerformed

    private void axisValuesCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_axisValuesCheckBoxActionPerformed
        graph.setAxisValuesVisible(axisValuesCheckBox.isSelected());
        if (!programmaticChange) {
            barXAxis.setTickLabelsVisible(axisValuesCheckBox.isSelected());
            barYAxis.setTickLabelsVisible(axisValuesCheckBox.isSelected());
        }
    }//GEN-LAST:event_axisValuesCheckBoxActionPerformed

    private void barMaxWidthSpinnerPropertyChange(java.beans.PropertyChangeEvent evt) {//GEN-FIRST:event_barMaxWidthSpinnerPropertyChange
        graph.setMaxBarWidth((int) barMaxWidthSpinner.getModel().getValue());
        if ((!programmaticChange) && (chart != null)) {
            barRenderer.setMaximumBarWidth(graph.getMaxBarWidth() / 100d);
        }
    }//GEN-LAST:event_barMaxWidthSpinnerPropertyChange

    private void titleCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_titleCheckBoxActionPerformed
        graph.setTitleVisible(titleCheckBox.isSelected());
        if (!programmaticChange) {
            chart.setTitle(graphTitleTextField.getText(), titleCheckBox.isSelected());
        }
    }//GEN-LAST:event_titleCheckBoxActionPerformed

    private void graphTitleTextFieldKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_graphTitleTextFieldKeyReleased
        graph.setTitle(graphTitleTextField.getText());
        graphLabel.setText(graphTitleTextField.getText());
        if (!programmaticChange) {
            chart.setTitle(graphTitleTextField.getText(), titleCheckBox.isSelected());
        }
    }//GEN-LAST:event_graphTitleTextFieldKeyReleased

    private void showSnapshotValueCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showSnapshotValueCheckBoxActionPerformed
        graph.setBarSnapshotValuesVisible(showSnapshotValueCheckBox.isSelected());
        barRenderer.setBaseItemLabelsVisible(showSnapshotValueCheckBox.isSelected() || barValuesCheckBox.isSelected());
        barRenderer.setSnapshotLabelsVisible(showSnapshotValueCheckBox.isSelected());
    }//GEN-LAST:event_showSnapshotValueCheckBoxActionPerformed

    private void snapshotRangeFromSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_snapshotRangeFromSpinnerStateChanged
        if (!programmaticChange) {
            refreshDynamics();
            refreshData();
        }
    }//GEN-LAST:event_snapshotRangeFromSpinnerStateChanged

    private void snapshotRangeToSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_snapshotRangeToSpinnerStateChanged
        if (!programmaticChange) {
            refreshDynamics();
            refreshData();
        }
    }//GEN-LAST:event_snapshotRangeToSpinnerStateChanged

    private void snapshotListTextFieldKeyTyped(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_snapshotListTextFieldKeyTyped
    }//GEN-LAST:event_snapshotListTextFieldKeyTyped

    private void snapshotListTextFieldKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_snapshotListTextFieldKeyReleased
        if (!programmaticChange) {
            refreshDynamics();
            refreshData();
        }
    }//GEN-LAST:event_snapshotListTextFieldKeyReleased
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JRadioButton allSnapshotsRadioButton;
    private javax.swing.JCheckBox axisLabelsCheckBox;
    private javax.swing.JCheckBox axisValuesCheckBox;
    private javax.swing.JPanel barChartSettingsPanel;
    private javax.swing.JLabel barMaxWidthLabel;
    private javax.swing.JLabel barMaxWidthPercentLabel;
    private javax.swing.JSpinner barMaxWidthSpinner;
    private javax.swing.JCheckBox barOptimizeRangeCheckBox;
    private javax.swing.JCheckBox barShowLegendCheckBox;
    private javax.swing.JCheckBox barValuesCheckBox;
    private javax.swing.JPanel chartPanel;
    private javax.swing.JScrollPane chartScrollPane;
    private javax.swing.JComboBox<ChartType> chartTypeComboBox;
    private javax.swing.JLabel chartTypeLabel;
    private javax.swing.JButton collapseButton;
    private javax.swing.JCheckBox currentSnapshotCheckBox;
    private javax.swing.ButtonGroup dynamicsButtonGroup;
    private javax.swing.JPanel ganttChartSettingsPanel;
    private javax.swing.JCheckBox ganttOptimizeRangeCheckBox;
    private javax.swing.JCheckBox ganttShowLegendCheckBox;
    private javax.swing.JPanel graphDynamicsPanel;
    private javax.swing.JPanel graphSetupPanel;
    private javax.swing.JLabel graphTitleLabel;
    private javax.swing.JTextField graphTitleTextField;
    private javax.swing.JComboBox<GraphType> graphTypeComboBox;
    private javax.swing.JLabel graphTypeLabel;
    private javax.swing.JCheckBox heatOptimizeRangeCheckBox;
    private javax.swing.JPanel heatPlotSettingsPanel;
    private javax.swing.JCheckBox heatShowLegendCheckBox;
    private javax.swing.JPanel lineChartSettingsPanel;
    private javax.swing.JCheckBox lineGraphShowMarksCheckBox;
    private javax.swing.JCheckBox lineGraphSmoothCurveCheckBox;
    private javax.swing.JCheckBox lineOptimizeRangeCheckBox;
    private javax.swing.JCheckBox lineShowLegendCheckBox;
    private javax.swing.JCheckBox lineValuesCheckBox;
    private javax.swing.JPanel propertiesPanel;
    private javax.swing.JScrollPane propertiesScrollPane;
    private javax.swing.JPanel propertiesWrapperPanel;
    private javax.swing.JPanel settingsPanel;
    private javax.swing.JCheckBox showSnapshotValueCheckBox;
    private javax.swing.JRadioButton singleSnapshotRadioButton;
    private javax.swing.JRadioButton snapshotListRadioButton;
    private javax.swing.JTextField snapshotListTextField;
    private javax.swing.JSpinner snapshotRangeFromSpinner;
    private javax.swing.JRadioButton snapshotRangeRadioButton;
    private javax.swing.JLabel snapshotRangeToLabel;
    private javax.swing.JSpinner snapshotRangeToSpinner;
    private javax.swing.JSpinner snapshotSpinner;
    private javax.swing.JCheckBox titleCheckBox;
    private javax.swing.JSplitPane tunnelGraphSplitPane;
    private javax.swing.JComboBox<AxisParameter> xAxisComboBox;
    private javax.swing.JLabel xAxisLabel;
    private javax.swing.JComboBox<AxisParameter> yAxisComboBox;
    private javax.swing.JLabel yAxisLabel;
    private javax.swing.JComboBox<AxisParameter> zAxisComboBox;
    private javax.swing.JLabel zAxisLabel;
    // End of variables declaration//GEN-END:variables
}
