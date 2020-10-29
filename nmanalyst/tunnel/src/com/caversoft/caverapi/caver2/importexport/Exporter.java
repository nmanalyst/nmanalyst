package com.caversoft.caverapi.caver2.importexport;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.List;
import javax.swing.table.TableModel;
import lombok.NonNull;

/**
 * A base class for all exporters allowing to export some data (mostly tunnels).
 *
 * @author <a href="author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Exporter {

//==============================================================================
// Variables
//==============================================================================
    /**
     * Declares a file output object.
     */
    protected FileOutputStream out;
    /**
     * Declares a print stream object.
     */
    protected PrintStream stream;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link Exporter} that will export the data into a file specified by its name.
     *
     * @param filename the name of a file where to export the tunnel
     *
     * @throws FileNotFoundException if the filename is {@code null} or empty
     */
    public Exporter(String filename) throws FileNotFoundException {
        if (filename == null || filename.isEmpty()) {
            throw new FileNotFoundException("'filename' cannot be empty or null!");
        }
        this.init(filename);
    }

    /**
     * Constructs a new {@link Exporter} that will export the data into a specified file.
     *
     * @param file the file where to export the tunnel
     *
     * @throws FileNotFoundException if the file is {@code null}
     */
    public Exporter(File file) throws FileNotFoundException {
        if (file == null) {
            throw new FileNotFoundException("'file' cannot be null!");
        }
        this.init(file.getAbsolutePath());
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Initialization of the exporter using the file name.
     *
     * @param filename the file where the exported tunnels will be placed
     *
     * @throws FileNotFoundException if the file exists but is a directory rather than a regular file, does not exist
     *                               but cannot be created, or cannot be opened for any other reason
     */
    protected void init(String filename) throws FileNotFoundException {
        this.out = new FileOutputStream(filename);
        this.stream = new PrintStream(out);
    }

    /**
     * Writes a specified list of strings into the file.
     *
     * @param lines the list of strings to write
     */
    public void writeLines(List<String> lines) {
        if (lines == null || this.stream == null) {
            return;
        }

        for (String line : lines) {
            this.stream.println(line);
        }
    }

    /**
     * Close the file.
     */
    public void close() {
        try {
            this.out.flush();
            this.out.close();

            this.stream.flush();
            this.stream.close();
        } catch (Exception e) {
            System.out.println("exception: " + e.toString());
        }
    }

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Gets header from given model.
     *
     * @param model
     *
     * @return
     */
    public static String[] getModelHeader(TableModel model) {
        String[] header = new String[model.getColumnCount()];

        for (int i = 0; i < model.getColumnCount(); i++) {
            header[i] = model.getColumnName(i);
        }

        return header;
    }

    /**
     * Gets all data from given model.
     *
     * @param model
     *
     * @return
     */
    public static Object[][] getModelData(TableModel model) {
        Object[][] data = new Object[model.getRowCount()][];

        for (int i = 0; i < model.getRowCount(); i++) {
            data[i] = new Object[model.getColumnCount()];
            for (int j = 0; j < model.getColumnCount(); j++) {
                String value = model.getValueAt(i, j).toString();
                data[i][j] = value;
            }
        }

        return data;
    }
}
