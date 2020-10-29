/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.caverapi.caver2.importexport;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.OutputStreamWriter;
import javax.swing.table.TableModel;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CSVExporter extends Exporter {

    /**
     *
     * @param filename
     * @throws FileNotFoundException
     */
    public CSVExporter(String filename) throws FileNotFoundException {
        super(filename);
    }

    /**
     *
     * @param file
     * @throws FileNotFoundException
     */
    public CSVExporter(File file) throws FileNotFoundException {
        super(file);
    }

    /**
     *
     * @param model
     */
    public void exportRawData(TableModel model) {
        String[] header = Exporter.getModelHeader(model);
        Object[][] data = Exporter.getModelData(model);

        this.exportRawData(header, data);
    }

    /**
     * Exports separated row data into CSV file.
     *
     * @param header
     * @param data
     * @param separator
     */
    public void exportRawData(String[] header, Object[][] data) {
        try {
            BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(stream, "UTF-8"));

            char separator = ',';

            if (header != null) {
                for (int c = 0; c < header.length; c++) {
                    if (c > 0) {
                        bw.write(separator);
                    }

                    bw.write(String.format("\"%s\"", header[c]));
                }
                bw.write("\n");
            }

            for (int r = 0; r < data.length; r++) {
                for (int c = 0; c < data[r].length; c++) {
                    if (c > 0) {
                        //p.print(separator);
                        bw.write(separator);
                    }

                    //p.print(String.format("\"%s\"", data[r][c]));
                    String str = data[r][c].toString();

                    str = str.replace("$", "*");
                    
                    bw.write(String.format("\"%s\"", str));
                }
                //p.println();
                bw.write("\n");
            }

            bw.flush();
        } catch (Exception ex) {
            System.err.println("CSVExporter: " + ex.toString());
        }
    }
}
