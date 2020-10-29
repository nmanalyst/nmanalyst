package cz.caver.tunnelgraph.util;

import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.DecimalFormat;
import javax.imageio.ImageIO;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.data.xy.XYDataset;

/**
 * TODO move to a common package, comment
 * 
 * @author Ondrej Strnad
 * @author Adam Jurčík
 */
public class GraphUtils {
    
    private static final char DELIMITER = ';';
    
    private static final float IMAGE_DPI = 300.0f;
    
    private static final DecimalFormat realFormat = new DecimalFormat("0.000");
    
    /**
     * Exports dataset to a CSV file.
     * 
     * @param file
     * @param header
     * @param dataset
     * 
     * @throws IOException
     */
    public static void exportCSV(File file, String[] header, XYDataset dataset) throws IOException {
        CSVFormat fmt = CSVFormat.DEFAULT
                .withDelimiter(DELIMITER)
                .withHeader(header)
                .withRecordSeparator(System.lineSeparator());
        
        try (CSVPrinter p = new CSVPrinter(new BufferedWriter(new FileWriter(file)), fmt)) {
            int maxRows = 0;
            int maxRowsSerie = 0;

            for (int j = 0; j < dataset.getSeriesCount(); j++) {
                if (dataset.getItemCount(j) > maxRows) {
                    maxRows = dataset.getItemCount(j);
                    maxRowsSerie = j;
                }
            }

            for (int r = 0; r < maxRows; r++) {
                p.print(format(dataset.getX(maxRowsSerie, r)));

                for (int j = 0; j < dataset.getSeriesCount(); j++) {
                    if (r < dataset.getItemCount(j)) {
                        p.print(format(dataset.getY(j, r)));
                    }
                }

                p.println();
            }
        }
    }
    
    private static String format(Number number) {
        if (number instanceof Float || number instanceof Double) {
            return realFormat.format(number);
        }
        // integer number
        return number.toString();
    }
    
    public static void exportPNG(File file, ChartPanel panel) throws IOException {
        exportPNG(file, panel.getChart(), panel.getWidth(), panel.getHeight());
    }
    
    public static void exportPNG(File file, JFreeChart chart, int width, int height) throws IOException {
        int screenDpi = Toolkit.getDefaultToolkit().getScreenResolution();
        
        float ratio = IMAGE_DPI / screenDpi;
        
        int imageWidth = (int) (width * ratio);
        int imageHeight = (int) (height * ratio);

        BufferedImage image = chart.createBufferedImage(
                imageWidth, imageHeight, width, height, null);

        ImageIO.write(image, "png", file);
    }
    
}
