/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

/**
 *
 * @author Pierre
 */
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Residue;
import cz.caver.gui.functions.Functions;
import cz.visitlab.core.controller.AbstractController;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;

public class CorrelationLoader extends AbstractController {

    private static final Log LOG_NMA = new Log(Functions.class);

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);

// Add these maps to store the active tasks and completed results
    private final Map<Structure, Promise<LinkedHashSet<NMACorrelationResult>>> activeNMACorrelationResultStructPromiseSetMap = new ConcurrentHashMap<>();
    private final Map<Structure, NMACorrelationResult> latestCompletedNMACorrelationResultMap = new ConcurrentHashMap<>();

    /**
     * Asynchronously loads cross-correlation data for a structure.
     *
     * @param structure The protein structure.
     * @param file The cross-correlation data file.
     * @param callback Callback to handle the loaded result.
     */
    public Promise<LinkedHashSet<NMACorrelationResult>> loadCrossCorrelationAsync(Structure structure, File file, Consumer<NMACorrelationResult> callback) {
        // Check if there is already a computation in progress for this structure
        Promise<LinkedHashSet<NMACorrelationResult>> existingTask = activeNMACorrelationResultStructPromiseSetMap.get(structure);
        if (existingTask != null && !existingTask.isDone()) {
            // If a computation is already in progress, do nothing
            return null;
        }

        // Define the asynchronous computation as a Callable
        Callable<LinkedHashSet<NMACorrelationResult>> computation = () -> {
            NMACorrelationResult corrRes = loadCorrelationFile(structure, file);
            LinkedHashSet<NMACorrelationResult> set = new LinkedHashSet<>();
            if (corrRes != null) {
                set.add(corrRes);
            }
            return set; // Always return a set, even if it's empty
        };

        // Start a new computation task using the computeAsyncTask method from AbstractController
        Promise<LinkedHashSet<NMACorrelationResult>> task = computeAsyncTask("Loading Cross-Correlation Data", computation);

        task.thenAccept(corrResultSet -> {
            if (corrResultSet != null && !corrResultSet.isEmpty()) {
                
                //corrResultSet.forEach(this::updateState);
                
                NMACorrelationResult latestResult = corrResultSet.iterator().next(); // Assuming the latest result is the next one
                latestCompletedNMACorrelationResultMap.put(structure, latestResult);
                // Safely call the callback on the Event Dispatch Thread with the result
                SwingUtilities.invokeLater(() -> callback.accept(latestResult));
            } else {
                // If loading failed (set is empty or null), still call the callback to indicate failure
                // This ensures that the GUI is re-enabled even in case of failure
                SwingUtilities.invokeLater(() -> callback.accept(null));
            }
        });

        // Store the task in the tasks map
        activeNMACorrelationResultStructPromiseSetMap.put(structure, task);
        return task;
    }

    private void updateState(NMACorrelationResult result) {
        // Implement your state update logic here
        // Example: update UI or internal state based on the result
    }

    // Structure to File mapping
    private final Map<Structure, File> files = new ConcurrentHashMap<>();

    /**
     * Loads the cross-correlation data file for a structure.
     *
     * @param structure The protein structure.
     * @param file The cross-correlation data file.
     * @return The loaded NMACorrelationResult.
     * @throws InterruptedException If the thread is interrupted.
     */
    public NMACorrelationResult loadCorrelationFile(Structure structure, File file) throws InterruptedException {

        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Thread was interrupted, exiting gracefully...");
        }

        try {
            if (!checkInputCorrelationFileIntegrity(file)) {
                Dialogs.showMessageDialog("<html><body>No cross-correlation data found due to one of the following reasons:<br />   - selected file type is wrong<br />Please, try again.</body></html>",
                        "Cross-Correlation Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
                return null;
            }
        } catch (IOException ex) {
            LOG_NMA.error("Loading Cross-Correlation Data failed", ex);
            Dialogs.showMessageDialog("<html><body>No cross-correlation data found due to one of the following reasons:<br />   - selected file type is wrong<br />Please, try again.</body></html>",
                    "Cross-Correlation Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        System.err.println("\n\n ======= FILE LOADED ========");
        files.put(structure, file);

        structureController.lockStructureWrite(structure);

        NMACorrelationResult corrResult = new NMACorrelationResult(nmaController.generateNMACorrelationResultId(), structure);

        try {
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                double[][] matrix = readCrossCorrelationMatrix(reader);
                corrResult.setCorrMapByStruct(matrixToCorrelationMap(structure, matrix));
            } catch (IOException ex) {
                LOG_NMA.error("Loading Cross-Correlation Data failed", ex);
                Dialogs.showMessageDialog("<html><body>No cross-correlation data found due to one of the following reasons:<br />   - selected file type is wrong<br />Please, try again.</body></html>",
                        "Cross-Correlation Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
                return null;
            }
        } finally {
            structureController.unlockStructureWrite(structure);
        }

        return corrResult;
    }

    private boolean checkInputCorrelationFileIntegrity(File file) throws IOException {
        // Check if the file is a valid cross-correlation data file
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String firstLine = reader.readLine();
            return firstLine != null && firstLine.contains("Cross-correlation");
        }
    }

    private Map<Residue, Map<Residue, Double>> matrixToCorrelationMap(Structure structure, double[][] matrix) {
        // Convert the matrix to a nested map structure
        Map<Residue, Map<Residue, Double>> corrMap = new HashMap<>();
        List<Residue> residues = structure.getResidues();
        for (int i = 0; i < matrix.length; i++) {
            Residue res1 = residues.get(i);
            Map<Residue, Double> innerMap = new HashMap<>();
            for (int j = 0; j < matrix[i].length; j++) {
                Residue res2 = residues.get(j);
                innerMap.put(res2, matrix[i][j]);
            }
            corrMap.put(res1, innerMap);
        }
        return corrMap;
    }

    /**
     * Reads the cross-correlation matrix from a BufferedReader.
     *
     * @param reader The BufferedReader to read from.
     * @return The cross-correlation matrix as a 2D double array.
     * @throws IOException If an I/O error occurs.
     */
    public double[][] readCrossCorrelationMatrix(BufferedReader reader) throws IOException {
        String line;
        boolean isHeader = true;
        int matrixSize = 0;
        double[][] matrix = null;
        int row = 0;

        while ((line = reader.readLine()) != null) {
            if (isHeader) {
                if (line.startsWith("# Matrix size:")) {
                    matrixSize = Integer.parseInt(line.split(":")[1].trim().split(" ")[0]);
                    matrix = new double[matrixSize][matrixSize];
                }
                if (line.trim().isEmpty()) {
                    isHeader = false;
                }
            } else {
                String[] values = line.trim().split("\\s+");
                for (int col = 0; col < values.length; col++) {
                    matrix[row][col] = Double.parseDouble(values[col]);
                }
                row++;
            }
        }

        return matrix;
    }
}
