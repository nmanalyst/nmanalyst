package cz.caver.tunnelgraph;

import java.awt.event.ActionEvent;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintStream;
import java.util.Iterator;
import java.util.prefs.Preferences;
import javax.swing.AbstractAction;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import cz.caver.tunnelgraph.save.SaveAsDialog;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSet;
import cz.caver.tunnelgraph.tunneldata.TunnelDataSetCollection;
import org.jfree.data.xy.XYDataItem;
import org.jfree.data.xy.XYSeries;
import org.openide.util.NbPreferences;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class Export2DAction extends AbstractAction {

    private final Tunnel2DGraphPanel chartPanel;

    public Export2DAction(Tunnel2DGraphPanel chartPanel) {
        super("Export ");

        this.chartPanel = chartPanel;
    }

    // TODO: selection.size==0 => no file chooser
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

    private void save(File selectedFile) {
        TunnelDataSetCollection dataSetCollection = chartPanel.getDataSetCollection();

        String filePath = selectedFile.getAbsolutePath();

        String pathWithoutExtension;
        String extension;

        String fileName = filePath.substring(filePath.lastIndexOf(File.separator), filePath.length());
        if (fileName.contains(".")) {
            int lastDotPosition = filePath.lastIndexOf(".");
            extension = filePath.substring(lastDotPosition, filePath.length());
            pathWithoutExtension = filePath.substring(0, lastDotPosition);
        } else {
            extension = "";
            pathWithoutExtension = filePath;
        }

        File file;
        XYSeries series;
        for (int i = 0; i < dataSetCollection.size(); i++) {
            TunnelDataSet dataSet = dataSetCollection.getDataSet(i);
            for (int j = 0; j < dataSet.getSeriesCount(); j++) {
                series = dataSet.getSeriesCollection().getSeries(j);
                if (dataSet.isVisible(series.getKey())) {
                    file = new File(pathWithoutExtension + "[" + dataSet.toString() + "]["
                            + dataSet.getSeriesCollection().getSeries(j).getDescription() + "]" + extension);
                    save(file, dataSet, j);
                }
            }
        }
    }

    private boolean save(File file, TunnelDataSet dataSet, int seriesId) {
        PrintStream printStream = null;
        XYSeries series = dataSet.getSeriesCollection().getSeries(seriesId);

        try {
            printStream = new PrintStream(file);
            printStream.println(dataSet.getFirstParam() + " " + dataSet.getSecondParam());
            XYDataItem item;
            Iterator<?> it = series.getItems().iterator();
            while (it.hasNext()) {
                item = (XYDataItem) it.next();
                printStream.println(item.getXValue() + " " + item.getYValue());
            }
        } catch (FileNotFoundException ex) {
            JOptionPane.showMessageDialog(chartPanel, ex.getMessage());

            return false;
        } finally {
            if (printStream != null) {
                printStream.close();
            }
        }

        return true;
    }
}
