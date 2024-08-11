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
import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Residue;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.visitlab.core.controller.AbstractController;
import cz.visitlab.visualization.properties.PropertyID;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;

public class CorrelationLoader extends AbstractController {

    private static final Log LOG_NMA = new Log(Functions.class);

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);

    private IdentityHashMap<Residue, ResidueDataItem> residueItems = new IdentityHashMap<>();

    // Add these maps to store the active tasks and completed results
    private final Map<Structure, Promise<CorrelationDataset>> activeNMACorrelationResultStructPromiseSetMap = new ConcurrentHashMap<>();
    private final Map<Structure, CorrelationDataset> latestCompletedNMACorrelationResultMap = new ConcurrentHashMap<>();

    /**
     * Asynchronously loads cross-correlation data for a structure.
     *
     * @param structure The protein structure.
     * @param file The cross-correlation data file.
     * @param callback Callback to handle the loaded result.
     */
    public Promise<CorrelationDataset> loadCrossCorrelationAsync(Structure structure, File file, Consumer<CorrelationDataset> callback) {
        // Check if there is already a computation in progress for this structure
        Promise<CorrelationDataset> existingTask = activeNMACorrelationResultStructPromiseSetMap.get(structure);
        if (existingTask != null && !existingTask.isDone()) {
            // If a computation is already in progress, do nothing
            return existingTask;
        }

        // Define the asynchronous computation as a Callable
        Callable<CorrelationDataset> computation = () -> loadCorrelationFile(structure, file);

        // Start a new computation task using the computeAsyncTask method from AbstractController
        Promise<CorrelationDataset> task = computeAsyncTask("Loading Cross-Correlation Data", computation);

        task.thenAccept(corrDataset -> {
            if (corrDataset != null) {
                latestCompletedNMACorrelationResultMap.put(structure, corrDataset);
                // Safely call the callback on the Event Dispatch Thread with the result
                SwingUtilities.invokeLater(() -> callback.accept(corrDataset));
            } else {
                // If loading failed (corrDataset is null), still call the callback to indicate failure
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
     * @return The loaded CorrelationDataset.
     * @throws InterruptedException If the thread is interrupted.
     */
    public CorrelationDataset loadCorrelationFile(Structure structure, File file) throws InterruptedException {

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

        CorrelationDataset mergedCorrelationDataset = new CorrelationDataset();

        try {

            HashSet<CorrelationDataItem> items = new HashSet<>();

            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
            NMAsCorrelationChartResult nmasCorrelationChartResult = nmaController.getNMAsCorrelationChartResult(nmaResult.get().getNMAs(), structure);

            // Handle Correlation Map by Structure
            if (nmaController.getCorrMap().get(nmasCorrelationChartResult) == null) {
                Map<Residue, Map<Residue, Double>> tempCorrMap = new HashMap<>();
                nmaController.getCorrMap().put(nmasCorrelationChartResult, tempCorrMap);
            }

            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {

                String line;
                boolean isHeader = true;
                List<Float> subListCorrValuesPos = new ArrayList<>();
                List<Float> subListCorrValuesNeg = new ArrayList<>();

                while ((line = reader.readLine()) != null) {
                    if (isHeader) {
                        if (line.trim().startsWith("# Format: Residue1 Residue2 CorrelationValue within8Angstroms")) {
                            isHeader = false;
                        }
                    } else {
                        String[] tokens = line.split("\\s+");
                        if (tokens.length == 4) {
                            int residueId1 = Integer.parseInt(tokens[0]);
                            int residueId2 = Integer.parseInt(tokens[1]);
                            double correlationValue = Double.parseDouble(tokens[2]);
                            boolean within8Angstroms = Boolean.parseBoolean(tokens[3]);

                            if (within8Angstroms) {
                                // TODO: Is getResidueByID slow??
                                Residue res1 = structure.getResiduesById(residueId1);
                                Residue res2 = structure.getResiduesById(residueId2);
                                if (res1 != null && res2 != null) {

                                    CodeUtils.putToMapOfHashMaps(nmaController.getCorrMap().get(nmasCorrelationChartResult), res1, res2, correlationValue);

                                    if (correlationValue > 0) {
                                        subListCorrValuesPos.add((float) correlationValue);
                                        nmaController.getCorrListPosMap().put(nmasCorrelationChartResult, subListCorrValuesPos);
                                    } else if (correlationValue < 0) {
                                        subListCorrValuesNeg.add((float) correlationValue);
                                        nmaController.getCorrListNegMap().put(nmasCorrelationChartResult, subListCorrValuesNeg);
                                    }

                                    CorrelationDataItem item = new CorrelationDataItem(getOrCreateResidueItem(res1), getOrCreateResidueItem(res2), (float) correlationValue);
                                    items.add(item);

                                }
                            }
                        }
                    }
                }

                nmaController.getCorrListPosMap().get(nmasCorrelationChartResult).sort(Comparator.comparingDouble(Math::abs));
                nmaController.getCorrListNegMap().get(nmasCorrelationChartResult).sort(Comparator.comparingDouble(Math::abs));

                // Define ExecutorService for asynchronous task execution
                ExecutorService executor = Executors.newSingleThreadExecutor();
                Future<?> addDataItemsFuture = null; // Future to manage the asynchronous operation

                try {
                    if (!nmaController.getCorrListPosMap().isEmpty()) {
                        //nmaController.setIsCorrelationStickEnabledStructMap(structure, true);
                        Boolean CorrelationStickBoolean = nmaController.getCorrelationStickBooleanStructMap().get(structure);
                        if (CorrelationStickBoolean != null && CorrelationStickBoolean){
                            nmaController.setIsCorrelationStickEnabledStructMap(structure, true);
                        }

                        // Prepare the asynchronous task for adding data items
                        Callable<Void> addDataItemsTask = () -> {
                            mergedCorrelationDataset.addDataItems(items);
                            return null; // Callable must return a value; return null for Void
                        };

                        // Execute the task asynchronously
                        addDataItemsFuture = executor.submit(addDataItemsTask);

                        // Periodically check for interruption while the asynchronous task is running
                        while (!addDataItemsFuture.isDone()) {
                            if (Thread.currentThread().isInterrupted()) {
                                // Cancel the asynchronous operation
                                addDataItemsFuture.cancel(true);
                                // Perform cleanup
                                nmaController.cleanupCorrelationData(nmasCorrelationChartResult);
                                mergedCorrelationDataset.removeDataItems();
                                throw new InterruptedException("Operation was cancelled during addDataItems execution.");
                            }
                            // Optional: Sleep a bit to reduce busy waiting
                            try {
                                if (Thread.currentThread().isInterrupted()) {
                                    // Cancel the asynchronous operation
                                    addDataItemsFuture.cancel(true);
                                    // Perform cleanup
                                    nmaController.cleanupCorrelationData(nmasCorrelationChartResult);
                                    mergedCorrelationDataset.removeDataItems();
                                    throw new InterruptedException("Operation was cancelled during addDataItems execution.");
                                }

                                Thread.sleep(50); // Adjust the sleep duration as needed

                                if (Thread.currentThread().isInterrupted()) {
                                    // Cancel the asynchronous operation
                                    addDataItemsFuture.cancel(true);
                                    // Perform cleanup
                                    nmaController.cleanupCorrelationData(nmasCorrelationChartResult);
                                    mergedCorrelationDataset.removeDataItems();
                                    throw new InterruptedException("Operation was cancelled during addDataItems execution.");
                                }
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt(); // Re-interrupt the thread
                                // Cleanup due to interruption during sleep
                                nmaController.cleanupCorrelationData(nmasCorrelationChartResult);
                                mergedCorrelationDataset.removeDataItems();
                                throw e; // Rethrow to handle the interruption properly
                            }
                        }

                        // Post-execution steps remain unchanged
                        nmaController.getPrecomputedCorrelationDatasetMap().put(nmasCorrelationChartResult, mergedCorrelationDataset);
                        nmaController.notifyListeners(nmasCorrelationChartResult, structure); // Assuming this is refactored into a method
                    }
                    // Final interruption check before method returns
                    if (Thread.currentThread().isInterrupted()) {
                        nmaController.cleanupCorrelationData(nmasCorrelationChartResult);
                        mergedCorrelationDataset.removeDataItems();
                        throw new InterruptedException("Thread was interrupted after addDataItems completion.");
                    }

                    return mergedCorrelationDataset;
                } finally {
                    executor.shutdownNow(); // Ensure executor service is properly shutdown
                }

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
    }

    private ResidueDataItem getOrCreateResidueItem(Residue residue) {
        if (!residueItems.containsKey(residue)) {
            residueItems.put(residue, new ResidueDataItem(residue, PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER));
        }
        return residueItems.get(residue);
    }

    private boolean checkInputCorrelationFileIntegrity(File file) throws IOException {
        // Check if the file is a valid cross-correlation data file
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String firstLine = reader.readLine();
            return firstLine != null && firstLine.contains("Cross-correlation matrix of normal modes from");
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
                if (line.trim().startsWith("# Rows and columns correspond to residue")) {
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
