package cz.caver.tunnelgraph.chartpanel;

import cz.caver.tunnelgraph.chart.TunnelChart;
import cz.caver.tunnelgraph.editor.PreferencesPanel;
import cz.caver.tunnelgraph.save.SaveAsDialog;
import cz.caver.tunnelgraph.template.Template;
import cz.caver.tunnelgraph.template.TemplateEvent;
import cz.caver.tunnelgraph.template.TemplateListener;
import cz.caver.tunnelgraph.template.TemplateManager;
import cz.caver.tunnelgraph.template.TemplateManagerException;
import java.awt.BasicStroke;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.prefs.Preferences;
import javax.imageio.ImageIO;
import javax.imageio.stream.FileImageOutputStream;
import javax.swing.Action;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.MenuElement;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.event.ChartProgressEvent;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.title.TextTitle;
import org.openide.util.NbPreferences;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class TunnelChartPanel extends ChartPanel implements TemplateListener {

    public final static int TDEFAULT_WIDTH = 200;
    public final static int TDEFAULT_HEIGHT = 200;
    public final static int TDEFAULT_MINIMUM_DRAW_WIDTH = 200;
    public final static int TDEFAULT_MINIMUM_DRAW_HEIGHT = 200;
    private final static int SAVEAS_DEFAUL_WIDTH = 1024;
    private final static int SAVEAS_DEFAUL_HEIGHT = 768;
    private final static boolean SAVEAS_CONSTRAIN_PROPORTION = false;
    private double domainCrosshairValue = 0;
    private double rangeCrosshairValue = 0;
    private Template template;
    private boolean enabled = true;
    private Set<TunnelChartCrosshairListener> chartCrosshairListeners = new HashSet<>();
    private final boolean propertiesPopup;
    private final boolean copyPopup;
    private final boolean savePopup;
    private final boolean printPopup;
    private final boolean zoomPopup;

    public TunnelChartPanel(TunnelChart chart) {
        this(
                chart, TDEFAULT_WIDTH, TDEFAULT_HEIGHT, TDEFAULT_MINIMUM_DRAW_WIDTH,
                TDEFAULT_MINIMUM_DRAW_HEIGHT, DEFAULT_MAXIMUM_DRAW_WIDTH,
                DEFAULT_MAXIMUM_DRAW_HEIGHT, DEFAULT_BUFFER_USED,
                true, true, true, true, true, true);
    }

    public TunnelChartPanel(TunnelChart chart, boolean useBuffer) {
        this(
                chart, TDEFAULT_WIDTH, TDEFAULT_HEIGHT, TDEFAULT_MINIMUM_DRAW_WIDTH,
                TDEFAULT_MINIMUM_DRAW_HEIGHT, DEFAULT_MAXIMUM_DRAW_WIDTH,
                DEFAULT_MAXIMUM_DRAW_HEIGHT, useBuffer,
                true, true, true, true, true, true);
    }

    public TunnelChartPanel(TunnelChart chart, boolean properties, boolean save,
            boolean print, boolean zoom, boolean tooltips) {
        this(
                chart, TDEFAULT_WIDTH, TDEFAULT_HEIGHT, TDEFAULT_MINIMUM_DRAW_WIDTH,
                TDEFAULT_MINIMUM_DRAW_HEIGHT, DEFAULT_MAXIMUM_DRAW_WIDTH,
                DEFAULT_MAXIMUM_DRAW_HEIGHT, DEFAULT_BUFFER_USED,
                properties, true, save, print, zoom, tooltips);
    }

    public TunnelChartPanel(TunnelChart chart, int width, int height,
            int minimumDrawWidth, int minimumDrawHeight, int maximumDrawWidth,
            int maximumDrawHeight, boolean useBuffer, boolean properties,
            boolean save, boolean print, boolean zoom, boolean tooltips) {
        this(
                chart, width, height, minimumDrawWidth, minimumDrawHeight,
                maximumDrawWidth, maximumDrawHeight, useBuffer,
                properties, true, save, print, zoom, tooltips);
    }

    public TunnelChartPanel(TunnelChart chart, int width, int height,
            int minimumDrawWidth, int minimumDrawHeight, int maximumDrawWidth,
            int maximumDrawHeight, boolean useBuffer, boolean properties,
            boolean copy, boolean save, boolean print, boolean zoom, boolean tooltips) {

        super(chart, width, height, minimumDrawWidth, minimumDrawHeight,
                maximumDrawWidth, maximumDrawHeight, useBuffer, properties,
                copy, save, print, zoom, tooltips);

        this.propertiesPopup = properties;
        this.copyPopup = copy;
        this.savePopup = save;
        this.printPopup = print;
        this.zoomPopup = zoom;

        enablePanel(true);
    }

    public void addExportAction(Action a) {
        JPopupMenu menu = createPopupMenu(propertiesPopup, copyPopup, savePopup, false, false);

        menu.add(a);

        if (propertiesPopup || copyPopup || savePopup) {
            menu.addSeparator();
        }

        JPopupMenu secondPart = createPopupMenu(false, false, false, printPopup, zoomPopup);
        for (MenuElement e : secondPart.getSubElements()) {
            menu.add((JMenuItem) e);
        }

        setPopupMenu(menu);
    }

    @Override
    public void doSaveAs() throws IOException {
        try {
            final SaveAsDialog dialog = new SaveAsDialog((TunnelChart) this.getTunnelChart().clone(),
                    JOptionPane.getFrameForComponent(this), true);

            final Preferences nbPref = NbPreferences.forModule(SaveAsDialog.class);

            dialog.setSaveDirectoy(nbPref.get("TunnelChartSave.location",
                    System.getProperty("user.home")));
            dialog.setChartWidth(nbPref.getInt("SaveAsDialog.chart.width", SAVEAS_DEFAUL_WIDTH));
            dialog.setChartHeight(nbPref.getInt("SaveAsDialog.chart.height", SAVEAS_DEFAUL_HEIGHT));
            dialog.setConstrainProportion(nbPref.getBoolean("SaveAsDialog.chart.constrainProportion",
                    SAVEAS_CONSTRAIN_PROPORTION));
            try {
                dialog.setTemplates(TemplateManager.getInstance().getTemplates());
                String selectedTemplateName = nbPref.get("SaveAsDialog.chart.template", null);

                if (selectedTemplateName != null) {
                    Template selectedTemplate = TemplateManager.getInstance()
                            .getTemplateByName(selectedTemplateName);

                    if (selectedTemplate != null) {
                        dialog.setSelectedTemplate(selectedTemplate);
                    }
                }

                if (selectedTemplateName == null && template != null) {
                    dialog.setSelectedTemplate(template);
                }
            } catch (TemplateManagerException ex) {
                JOptionPane.showMessageDialog(this, "Error: Templates cannot be loaded.");
            }

            dialog.addWindowListener(new WindowAdapter() {
                @Override
                public void windowDeactivated(WindowEvent we) {
                    if (dialog.save()) {

                        nbPref.put("TunnelChartSave.location", dialog.GetSaveDirectory());
                        nbPref.putInt("SaveAsDialog.chart.width", dialog.getChartWidth());
                        nbPref.putInt("SaveAsDialog.chart.height", dialog.getChartHeight());
                        nbPref.putBoolean("SaveAsDialog.chart.constrainProportion", dialog.isConstrainProportion());
                        nbPref.put("SaveAsDialog.chart.template", dialog.getSelectedTemplate().getName());

                        BufferedImage image = dialog.getImage();

                        /*  LocalFileSystem localFileSystem = new LocalFileSystem();
                         FileObject root = localFileSystem.getRoot();
                         FileObject file = root.createData("test.png");*/
                        FileImageOutputStream outputStream = null;
                        try {
                            File file = dialog.getSaveFile();
                            outputStream = new FileImageOutputStream(file);
                            ImageIO.write(image, "png", outputStream);
                        } catch (IOException ex) {
                            JOptionPane.showMessageDialog(null, "Writing error.");
                        } finally {
                            if (outputStream != null) {
                                try {
                                    outputStream.close();
                                } catch (IOException ex) {
                                    JOptionPane.showMessageDialog(null, "Writing error.");
                                }
                            }
                        }
                    }
                }
            });

            dialog.setVisible(true);
        } catch (CloneNotSupportedException ex) {
            JOptionPane.showMessageDialog(this, "Unknown error.");
        }
    }

    @Override
    public void doEditChartProperties() {
        Template templateBefore = template;
        PreferencesPanel editor = new PreferencesPanel(this, template);
        int result = JOptionPane.showConfirmDialog(this, editor,
                "title",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result == JOptionPane.OK_OPTION) {
            setTemplate(editor.getSelectedTemplate());
            getChart().setTitle(editor.getTitle());
        } else {
            setTemplate(templateBefore);
        }
    }

    public void setTemplate(Template template) {
        if (this.template != null) {
            this.template.removeListener(this);
        }

        this.template = template;
        this.template.addListener(this);

        setTemplate();
    }

    @Override
    public void templateChanged(TemplateEvent evt) {
        setTemplate();
    }

    public void setTemplate() {
        if (!enabled || template == null) {
            return;
        }

        XYPlot plot = (XYPlot) getChart().getPlot();

        for (int i = 0; i < plot.getDomainAxisCount(); i++) {
            ValueAxis domainAxis = plot.getDomainAxis(i);
            domainAxis.setLabelFont(template.getAxisFont());
            domainAxis.setLabelPaint(template.getAxisColor().toColor());
            domainAxis.setTickLabelsVisible(template.isShowTickLabels());
            domainAxis.setTickLabelFont(template.getTickLabelsFont());
            domainAxis.setTickLabelPaint(template.getAxisColor().toColor());
            domainAxis.setTickMarksVisible(template.isShowTickMarks());
        }
        for (int i = 0; i < plot.getRangeAxisCount(); i++) {
            ValueAxis valueAxis = plot.getRangeAxis(i);
            valueAxis.setLabelFont(template.getAxisFont());
            valueAxis.setLabelPaint(template.getAxisColor().toColor());
            valueAxis.setTickLabelsVisible(template.isShowTickLabels());
            valueAxis.setTickLabelFont(template.getTickLabelsFont());
            valueAxis.setTickLabelPaint(template.getAxisColor().toColor());
            valueAxis.setTickMarksVisible(template.isShowTickMarks());
        }

        plot.setOutlineStroke(new BasicStroke(template.getOutlineStroke()));
        plot.setOutlinePaint(template.getOutlineColor().toColor());
        plot.setBackgroundPaint(template.getBackgroundColor().toColor());
        plot.setOrientation(template.getOrientation());

        TunnelChart chart = (TunnelChart) getChart();
        chart.setLegendVisible(template.isShowLegend());

        TextTitle title = chart.getTitle();
        title.setPaint(template.getTitleColor().toColor());
        title.setFont(template.getTitleFont());
        chart.setTitle(title);
        chart.setTitleVisible(template.isShowTitle());
    }

    @Override
    public void setChart(JFreeChart chart) {
        super.setChart(chart);
        setTemplate();
    }

    @Override
    public void chartProgress(ChartProgressEvent event) {
        super.chartProgress(event);

        XYPlot plot = getChart().getXYPlot();

        double newDomainCrosshairValue = plot.getDomainCrosshairValue();
        double newRangeCrosshairValue = plot.getRangeCrosshairValue();

        if (newDomainCrosshairValue != domainCrosshairValue
                || newRangeCrosshairValue != rangeCrosshairValue) {
            domainCrosshairValue = newDomainCrosshairValue;
            rangeCrosshairValue = newRangeCrosshairValue;

            fireChartCrosshairStateChanged();
        }
    }

    public void addChartCrosshairListener(TunnelChartCrosshairListener listener) {
        if (listener != null) {
            chartCrosshairListeners.add(listener);
        }
    }

    public void removeChartCrosshairListener(TunnelChartCrosshairListener listener) {
        if (listener != null) {
            chartCrosshairListeners.remove(listener);
        }
    }

    private void fireChartCrosshairStateChanged() {
        TunnelChartCrosshairEvent evt = new TunnelChartCrosshairEvent(this, domainCrosshairValue, rangeCrosshairValue);

        for (TunnelChartCrosshairListener listener : chartCrosshairListeners) {
            listener.crosshairPositionChanged(evt);
        }
    }

    public TunnelChart getTunnelChart() {
        return (TunnelChart) getChart();
    }

    public final void enablePanel(boolean flag) {
        if (flag == enabled) {
            return;
        }

        enabled = flag;
        setVisible(flag);

        if (flag) {
            //setTemplate();
        }
    }

    public boolean isPanelEnabled() {
        return enabled;
    }
}
