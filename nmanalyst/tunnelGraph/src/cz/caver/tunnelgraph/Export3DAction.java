package cz.caver.tunnelgraph;

import cz.caver.tunnelgraph.calculators3d.Calculator3D;
import cz.caver.tunnelgraph.save.SaveAsDialog;
import cz.caver.tunnelgraph.series.XYZDataItem;
import cz.caver.tunnelgraph.series.XYZSeries;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintStream;
import java.util.prefs.Preferences;
import javax.swing.AbstractAction;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.openide.util.NbPreferences;

/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class Export3DAction extends AbstractAction {

    private final Tunnel3DGraphPanel chartPanel;

    public Export3DAction(Tunnel3DGraphPanel chartPanel) {
        super("Export ");

        this.chartPanel = chartPanel;
    }

    // TODO: calc==null => no file chooser
    @Override
    public void actionPerformed(ActionEvent e) {
        final Preferences nbPref = NbPreferences.forModule(SaveAsDialog.class);
        String path = nbPref.get("TunnelChartSave.location", null);
        JFileChooser fileChooser;
        if (path != null) {
            fileChooser = new JFileChooser(path);
        } else {
            fileChooser = new JFileChooser();
        }

        fileChooser.addChoosableFileFilter(new FileNameExtensionFilter("Text files (.txt)", "txt"));
        int result = fileChooser.showSaveDialog(chartPanel);
        if (result == JOptionPane.OK_OPTION) {
            nbPref.put("TunnelChartSave.location", fileChooser.getSelectedFile().getParent());
            save(fileChooser.getSelectedFile());
        }
    }

    private void save(File file) {
        PrintStream printStream = null;
        Calculator3D calc = chartPanel.getCalculator();

        try {
            printStream = new PrintStream(file);
            printStream.println(calc.getFirstParam() + " " + calc.getSecondParam() + " " + calc.getThirdParam());

            XYZSeries series = calc.getXYZSeriesOriginalData();
            for (XYZDataItem item : series.getItems()) {
                printStream.println(item.getXValue() + " " + item.getYValue()
                        + " " + item.getZValue());
            }

        } catch (FileNotFoundException ex) {
            JOptionPane.showMessageDialog(chartPanel, ex.getMessage());
        } finally {
            if (printStream != null) {
                printStream.close();
            }
        }
    }
}
