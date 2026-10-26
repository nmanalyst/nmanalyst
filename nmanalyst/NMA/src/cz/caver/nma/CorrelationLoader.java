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
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import cz.caver.nma.util.PromiseConfig;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.visitlab.core.collections.NestedHashMap;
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
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;

import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;

public class CorrelationLoader extends AbstractController {

    private static final Log LOG_NMA = new Log(CorrelationLoader.class);

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);

    private final Map<Structure, Map<Residue, ResidueDataItem>> structureResidueItemsMap = new HashMap<>();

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

        // Since loadCorrelationFile now directly returns a Promise, we can use it directly
        Promise<CorrelationDataset> task = loadCorrelationFile(structure, file);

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
    /**
     * Modified loadCorrelationFile method with improved error handling and
     * progress bar management
     */
    public Promise<CorrelationDataset> loadCorrelationFile(Structure structure, File file) {
        // Create progress handle
        final ProgressHandle progress = ProgressHandleFactory.createHandle(
                "Loading correlation file for " + structure.getName(),
                () -> true);
        progress.start();
        progress.progress("Checking file integrity");

        // CRITICAL: Reset caches for this structure before loading
        resetCaches(structure);
        // CRITICAL: Keep track of whether progress has been finished
        final AtomicBoolean progressFinished = new AtomicBoolean(false);

        // Helper method to safely finish progress
        Runnable finishProgress = () -> {
            if (!progressFinished.getAndSet(true)) {
                try {
                    progress.finish();
                    LOG_NMA.debug("Finished progress handle for: " + structure.getName());
                } catch (Exception ex) {
                    LOG_NMA.warn("Error finishing progress handle: " + ex.getMessage());
                }
            }
        };

        // Prepare a mapping from residue ID to Residue
        Map<Integer, Residue> idToResidue = new HashMap<>();
        for (Residue residue : structure.getResidues()) {
            idToResidue.put(residue.getId(), residue);

            // Debug: print some sample mappings
            if (residue.getId() < 10 || (residue.getId() % 50) == 0) {
                LOG_NMA.debug(String.format("Residue ID mapping: ID=%d, SeqNum=%d, PDB=%s",
                        residue.getId(), residue.getSequenceNumber(), residue.getIdentifier()));
            }
        }

        // Pre-create ResidueDataItems for efficiency
        Map<Integer, ResidueDataItem> residueDataItems = new HashMap<>();

        return computeAsyncTask("Loading correlation file for " + structure.getName(), () -> {
            try {
                // First validate the file
                if (!checkInputCorrelationFileIntegrity(file)) {
                    finishProgress.run();
                    SwingUtilities.invokeLater(() -> {
                        Dialogs.showMessageDialog("<html><body>No cross-correlation data found due to one of the following reasons:<br />"
                                + "   - selected file type is wrong<br />Please, try again.</body></html>",
                                "Cross-Correlation Computation",
                                NotifyDescriptor.ERROR_MESSAGE);
                    });
                    return null;
                }

                LOG_NMA.info("File passed integrity check: " + file.getAbsolutePath());
                files.put(structure, file);

                // Create container for parsing results
                ParseResult result = new ParseResult();
                result.structure = structure;

                // Lock structure for thread safety
                structureController.lockStructureWrite(structure);

                try {
                    // Setup correlation structures
                    Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                    if (!nmaResult.isPresent()) {
                        LOG_NMA.error("No NMA result available for structure: " + structure.getName());
                        finishProgress.run();
                        return null;
                    }

                    // The chart result the load then processes the dataset under (NMAController
                    // loadCorrelationFileFromWs, processComputationResult): one per structure and chains
                    List<String> chains = nmaResult.get().getNMAs().getComputedForChainList();
                    if (chains == null || chains.isEmpty()) {
                        chains = nmaController.getComputedChainsForStructure(structure);
                    }
                    NMAsCorrelationChartResult nmasCorrelationChartResult
                            = nmaController.getNMAsCorrelationChartResult(nmaResult.get().getNMAs(), structure, chains);

                    // Initialize data structures
                    Map<Residue, Map<Residue, Double>> tempCorrMap = nmaController.getCorrMap()
                            .computeIfAbsent(nmasCorrelationChartResult, key -> new ConcurrentHashMap<>());
                    nmaController.getCorrMap().put(nmasCorrelationChartResult, tempCorrMap);

                    List<Float> subListCorrValuesPos = new ArrayList<>();
                    List<Float> subListCorrValuesNeg = new ArrayList<>();

                    // The sticks' thresholds are taken over the pairs a computation takes them over (compCorrs):
                    // C-alpha atoms more than 8 A apart at the structure's reference snapshot. The file's
                    // within8Angstroms flag is true for every pair.
                    int snapshotId = nmaController.getActiveInitialStructureSnapshotIdByStruct(structure);
                    boolean measurable = snapshotId < structure.getSnapshotCount();
                    if (!measurable) {
                        LOG_NMA.warn("Snapshot " + snapshotId + " of " + structure.getName() + " is not loaded:"
                                + " the correlation sticks' thresholds are taken over every pair of " + file.getName());
                    }

                    progress.progress("Parsing correlation file");

                    // Create dataset and collection for items
                    CorrelationDataset mergedCorrelationDataset = new CorrelationDataset();
                    Set<CorrelationDataItem> allItems = new HashSet<>();

                    // Parse file and collect all items
                    try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                        String line;
                        boolean isHeader = true;
                        int lineCount = 0;
                        int validItems = 0;

                        // Process file in smaller chunks with progress updates
                        while ((line = reader.readLine()) != null) {
                            if (Thread.currentThread().isInterrupted()) {
                                throw new InterruptedException("Thread was interrupted during file parsing");
                            }

                            lineCount++;
                            if (lineCount % 10000 == 0) {
                                progress.progress("Parsing correlation file: " + lineCount + " lines");
                            }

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

                                    if (!within8Angstroms) {
                                        continue;
                                    }

                                    // Get the residues by ID
                                    Residue res1 = idToResidue.get(residueId1);
                                    Residue res2 = idToResidue.get(residueId2);

                                    if (res1 == null || res2 == null) {
                                        continue;
                                    }

                                    // Debug logging to verify correct mappings
                                    if (lineCount % 10000 == 0) {
                                        LOG_NMA.debug(String.format("Mapping residues %d-%d with value %.6f for structure %s",
                                                res1.resolveResidueSequenceChainNumber(),
                                                res2.resolveResidueSequenceChainNumber(),
                                                correlationValue,
                                                structure.getName()));
                                    }

                                    // Update correlation maps
                                    CodeUtils.putToMapOfConcurrentHashMaps(
                                            nmaController.getCorrMap().get(nmasCorrelationChartResult),
                                            res1, res2, correlationValue);

                                    boolean listed = !measurable || countsForStickThresholds(res1, res2, snapshotId);
                                    if (listed && correlationValue > 0) {
                                        subListCorrValuesPos.add((float) correlationValue);
                                        nmaController.getCorrListPosMap().put(nmasCorrelationChartResult, subListCorrValuesPos);
                                    } else if (listed && correlationValue < 0) {
                                        subListCorrValuesNeg.add((float) correlationValue);
                                        nmaController.getCorrListNegMap().put(nmasCorrelationChartResult, subListCorrValuesNeg);
                                    }

                                    // Get or create ResidueDataItems
                                    ResidueDataItem rdi1 = residueDataItems.computeIfAbsent(residueId1,
                                            id -> new ResidueDataItem(res1, PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER));
                                    ResidueDataItem rdi2 = residueDataItems.computeIfAbsent(residueId2,
                                            id -> new ResidueDataItem(res2, PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER));

                                    // Create item and add to collection
                                    CorrelationDataItem item = new CorrelationDataItem(
                                            rdi1,
                                            rdi2,
                                            (float) correlationValue);

                                    allItems.add(item);
                                    validItems++;
                                }
                            }
                        }

                        LOG.log(Level.INFO, "Completed file parsing: {0} lines, {1} valid items", new Object[]{lineCount, validItems});

                        // Sort correlation lists
                        if (!nmaController.getCorrListPosMap().isEmpty() && nmaController.getCorrListPosMap().get(nmasCorrelationChartResult) != null) {
                            nmaController.getCorrListPosMap().get(nmasCorrelationChartResult)
                                    .sort(Comparator.comparingDouble(Math::abs));
                        }

                        if (!nmaController.getCorrListNegMap().isEmpty() && nmaController.getCorrListNegMap().get(nmasCorrelationChartResult) != null) {
                            nmaController.getCorrListNegMap().get(nmasCorrelationChartResult)
                                    .sort(Comparator.comparingDouble(Math::abs));
                        }

                        // Ensure we have valid items before returning
                        LOG_NMA.info("File parsing complete, found " + allItems.size() + " items for " + structure.getName());

                        // Create the ParseResult object to pass to the next stage
                        result.structure = structure;
                        result.nmasCorrelationChartResult = nmasCorrelationChartResult;
                        result.dataset = mergedCorrelationDataset;
                        result.allItems = allItems;
                        result.progress = progress;
                        return result;

                    } catch (IOException ex) {
                        LOG_NMA.error("Error reading correlation file: " + ex.getMessage(), ex);
                        return null;
                    }
                } finally {
                    structureController.unlockStructureWrite(structure);
                }
            } catch (Exception e) {
                LOG_NMA.error("Error processing correlation file: " + e.getMessage(), e);
                return null;
            } finally {
                // Ensure progress is finished in all cases
                finishProgress.run();
            }
        }).thenCompose(parseResult -> {
            // Second step: process the items in chunks
            if (parseResult == null || parseResult.allItems.isEmpty()) {
                LOG_NMA.warn("No correlation items found to process or parsing failed");
                finishProgress.run();
                return Promises.success(null);
            }

            LOG_NMA.info("Starting chunked processing of " + parseResult.allItems.size() + " correlation items");
            return processItemsInChunks(
                    parseResult.structure,
                    parseResult.dataset,
                    parseResult.allItems,
                    parseResult.nmasCorrelationChartResult);
        }).handle((result, ex) -> {
            // Ensure progress is finished in case of exceptions
            if (ex != null) {
                LOG_NMA.error("Error in correlation processing: " + ex.getMessage(), ex);
                finishProgress.run();
                return null;
            }

            return result;
        });
    }

    /**
     * Whether a pair counts for the correlation sticks' thresholds: both residues have a C-alpha atom, more than 8 A
     * apart at the given snapshot, measured as NMAController.compCorrs measures them.
     */
    static boolean countsForStickThresholds(Residue res1, Residue res2, int snapshotId) {
        Atom alphaCarbon1 = res1.getAlphaCarbon();
        Atom alphaCarbon2 = res2.getAlphaCarbon();
        return alphaCarbon1 != null && alphaCarbon2 != null
                && VecmathUtils.distance(alphaCarbon1.getPosition(snapshotId), alphaCarbon2.getPosition(snapshotId)) > 8;
    }

    // Helper class to pass data between promises
    private static class ParseResult {

        Structure structure;
        NMAsCorrelationChartResult nmasCorrelationChartResult;
        CorrelationDataset dataset;
        Set<CorrelationDataItem> allItems;
        ProgressHandle progress;
    }

    /**
     * Modified processItemsInChunks with proper lookup table initialization
     */
    private Promise<CorrelationDataset> processItemsInChunks(
            Structure structure,
            CorrelationDataset dataset,
            Set<CorrelationDataItem> allItems,
            NMAsCorrelationChartResult nmasCorrelationChartResult) {

        // Create a completion future to be returned
        CompletableFuture<CorrelationDataset> resultFuture = new CompletableFuture<>();

        // Calculate chunk size based on total item count
        final int totalItems = allItems.size();
        final int CHUNK_SIZE = Math.min(2000, Math.max(500, totalItems / 10));

        // Create progress handler for chunk processing
        ProgressHandle progress = ProgressHandleFactory.createHandle(
                "Processing correlation data for " + structure.getName(),
                () -> {
                    resultFuture.cancel(true);
                    return true;
                });

        progress.start(totalItems);
        progress.progress("Starting correlation processing", 0);

        // Setup for chunked processing
        List<CorrelationDataItem> itemsList = new ArrayList<>(allItems);
        final int[] processedCount = {0};

        // CRITICAL: Initialize the lookup table if it's null
        if (dataset.getLookupTable() == null) {
            LOG_NMA.info("Initializing lookup table for dataset: " + structure.getName());
            dataset.setLookupTable(new NestedHashMap<>());
        }

        // Create a worker to process chunks
        Runnable processNextChunk = new Runnable() {
            @Override
            public void run() {
                try {
                    // Check if we're done or cancelled
                    if (processedCount[0] >= totalItems || Thread.currentThread().isInterrupted()) {
                        finishProcessing();
                        return;
                    }

                    // Calculate chunk bounds
                    int start = processedCount[0];
                    int end = Math.min(start + CHUNK_SIZE, totalItems);
                    int chunkSize = end - start;

                    // Process this chunk
                    List<CorrelationDataItem> chunk = itemsList.subList(start, end);

                    // Pre-cache properties
                    for (CorrelationDataItem item : chunk) {
                        if (item instanceof DefaultDataItem_OLD) {
                            ((DefaultDataItem_OLD) item).precacheAllProperties();
                        }
                    }

                    // Add to dataset 
                    dataset.addDataItems(chunk);

                    // CRITICAL: Manually update lookup table if necessary
                    // We do this explicitly because the lookupTable might not be properly
                    // updated in the addDataItems method of some implementations
                    if (dataset.getLookupTable() != null) {
                        for (CorrelationDataItem item : chunk) {
                            PropertyValue_OLD rowKey = dataset.getRowKey(item);
                            PropertyValue_OLD columnKey = dataset.getColumnKey(item);
                            if (rowKey != null && columnKey != null) {
                                dataset.getLookupTable().put(rowKey, columnKey, item);
                            }
                        }
                    }

                    // Update counters
                    processedCount[0] += chunkSize;

                    // Update progress
                    progress.progress("Processed " + processedCount[0] + " of " + totalItems + " items", processedCount[0]);

                    // Schedule next chunk with UI update in between
                    SwingUtilities.invokeLater(() -> {
                        // Allow UI to update, then schedule next chunk on worker thread
                        if (!resultFuture.isCancelled()) {
                            PromiseConfig.getIoExecutor().execute(this);
                        }
                    });
                } catch (Exception e) {
                    LOG_NMA.error("Error processing correlation chunk", e);
                    finishProcessing();
                }
            }

            private void finishProcessing() {
                // Complete the dataset
                if (dataset != null && !dataset.isEmpty()) {
                    // Apply optimized property update ONCE at the end
                    try {
                        LOG_NMA.info("Starting property update for " + structure.getName());

                        // Call updateDatasetPropertiesInBatches directly
                        dataset.updateDatasetPropertiesInBatches();
                        LOG_NMA.info("Completed property update for " + structure.getName());
                    } catch (Exception e) {
                        LOG_NMA.error("Error updating dataset properties: " + e.getMessage(), e);
                    }

                    // CRITICAL: Validate lookup table before completing
                    if (dataset.getLookupTable() == null || dataset.getLookupTable().isEmpty()) {
                        LOG_NMA.warn("Lookup table is null or empty for dataset: " + structure.getName());
                        // Fix the lookup table directly here
                        rebuildLookupTable(dataset);
                    }

                    // Finalize dataset
                    SwingUtilities.invokeLater(() -> {
                        try {
                            // Store dataset and notify
                            nmaController.getPrecomputedCorrelationDatasetMap().put(nmasCorrelationChartResult, dataset);
                            nmaController.notifyListeners(nmasCorrelationChartResult, structure);
                            LOG_NMA.info("Completed processing " + processedCount[0] + " correlation items");

                            // Complete the future
                            resultFuture.complete(dataset);
                        } catch (Exception e) {
                            LOG_NMA.error("Error finalizing correlation dataset", e);
                            resultFuture.completeExceptionally(e);
                        } finally {
                            // CRITICAL: Always finish progress in finally block
                            progress.finish();
                        }
                    });
                } else {
                    // CRITICAL: Always finish progress in finally block
                    progress.finish();
                    resultFuture.complete(null);
                }
            }
        };

        // Start processing first chunk
        PromiseConfig.getIoExecutor().execute(processNextChunk);

        // REPLACE the old timeout code with this more efficient completion guarantee:
        final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
        final ScheduledFuture<?> timeoutTask = scheduler.schedule(() -> {
            if (!resultFuture.isDone()) {
                LOG_NMA.warn("Timeout reached for processing correlation items for " + structure.getName());
                progress.finish();
                resultFuture.complete(dataset);
            }
            scheduler.shutdown();
        }, 30, TimeUnit.SECONDS);

        // Add this immediately after creating the timeout task to ensure cleanup:
        resultFuture.whenComplete((result, ex) -> {
            timeoutTask.cancel(false);
            scheduler.shutdown();
        });

        // Return promise linked to the completion future
        return Promises.from(resultFuture);
    }

    /**
     * Public method to ensure the dataset has a valid lookup table
     */
    public void ensureLookupTableValid(CorrelationDataset dataset) {
        if (dataset == null || dataset.isEmpty()) {
            LOG_NMA.warn("Cannot rebuild lookup table for empty dataset");
            return;
        }

        try {
            // Get a sample item to identify the structure
            CorrelationDataItem sampleItem = dataset.getDataItems().get(0);
            Structure structure = sampleItem.getRowResidue().getElement().getStructure();

            LOG_NMA.info("Validating lookup table for structure: " + structure.getName() + " with " + dataset.size() + " items");

            // Check if lookup table needs rebuilding
            if (dataset.getLookupTable() == null || dataset.getLookupTable().isEmpty()) {
                rebuildLookupTable(dataset);
            } else {
                LOG_NMA.info("Lookup table for " + structure.getName() + " appears valid with "
                        + dataset.getLookupTable().size() + " entries");

                // Verify the lookup table has entries for key pairs.
                //
                // One call each: getRowKeys/getColumnKeys build a fresh list from
                // the dataset's live visible-item set every time, so calling twice
                // took two snapshots and applied the SECOND one's size as the bound
                // on the FIRST one's list. A concurrent write between them that
                // grew the set made that bound too large for the list being cut,
                // and subList threw IndexOutOfBoundsException.
                int missingEntries = 0;
                List<PropertyValue_OLD> rowKeys = dataset.getRowKeys();
                List<PropertyValue_OLD> columnKeys = dataset.getColumnKeys();
                List<PropertyValue_OLD> sampleRowKeys = rowKeys.subList(0, Math.min(3, rowKeys.size()));
                List<PropertyValue_OLD> sampleColKeys = columnKeys.subList(0, Math.min(3, columnKeys.size()));

                for (PropertyValue_OLD rowKey : sampleRowKeys) {
                    for (PropertyValue_OLD colKey : sampleColKeys) {
                        if (dataset.getPair(rowKey, colKey) == null) {
                            missingEntries++;
                        }
                    }
                }

                if (missingEntries > 0) {
                    LOG_NMA.warn("Lookup table contains " + missingEntries + " missing entries in sample check. Rebuilding...");
                    rebuildLookupTable(dataset);
                }
            }
        } catch (Exception e) {
            LOG_NMA.error("Error validating lookup table: " + e.getMessage(), e);
            // Try to rebuild anyway
            rebuildLookupTable(dataset);
        }

        // Add this validation to ensure structure-specific consistency:
        try {
            if (!dataset.isEmpty()) {
                CorrelationDataItem firstItem = dataset.getDataItems().get(0);
                Structure itemStructure = firstItem.getRowResidue().getElement().getStructure();

                // Sample additional items to verify structure consistency
                for (int i = 1; i < Math.min(dataset.size(), 100); i += 20) {
                    CorrelationDataItem item = dataset.getDataItems().get(i);
                    Structure s1 = item.getRowResidue().getElement().getStructure();
                    Structure s2 = item.getColumnResidue().getElement().getStructure();

                    if (s1 != itemStructure || s2 != itemStructure) {
                        LOG_NMA.warn("Structure mismatch detected in correlation dataset! "
                                + "Expected: " + itemStructure.getName()
                                + ", Found: " + s1.getName() + "/" + s2.getName());

                        // Reset caches and rebuild lookup table
                        resetCaches(itemStructure);
                        rebuildLookupTable(dataset);
                        break;
                    }
                }
            }
        } catch (Exception e) {
            LOG_NMA.warn("Error during structure consistency validation: " + e.getMessage());
        }
    }

    /**
     * Add to CorrelationLoader to help diagnose residue mapping issues
     */
    protected void debugResidueMapping(Structure structure) {
        LOG_NMA.info("===== RESIDUE MAPPING DEBUG FOR " + structure.getName() + " =====");

        // Sample first 10 residues
        List<Residue> residues = structure.getResidues().subList(0,
                Math.min(10, structure.getResidues().size()));

        for (Residue res : residues) {
            LOG_NMA.info(String.format("Residue: ID=%d, SequenceNumber=%d, PDB=%s, Insertion=%c",
                    res.getId(),
                    res.getSequenceNumber(),
                    res.getIdentifier(),
                    res.getInsertionCode()));
        }

        // Test residue lookup by ID
        for (int i = 1; i <= 5; i++) {
            Residue res = structure.getResiduesById(i);
            if (res != null) {
                LOG_NMA.info(String.format("Lookup by ID %d -> Found: ID=%d, SequenceNumber=%d, PDB=%s",
                        i, res.getId(), res.getSequenceNumber(), res.getIdentifier()));
            } else {
                LOG_NMA.info("Lookup by ID " + i + " -> Not found");
            }
        }

        LOG_NMA.info("=================================================");
    }

    /**
     * Internal method to rebuild the lookup table
     */
    protected void rebuildLookupTable(CorrelationDataset dataset) {
        if (dataset == null || dataset.isEmpty()) {
            LOG_NMA.warn("Cannot rebuild lookup table for empty dataset");
            return;
        }

        // Get a sample item to identify the structure
        CorrelationDataItem sampleItem = dataset.getDataItems().get(0);
        Structure structure = sampleItem.getRowResidue().getElement().getStructure();

        LOG_NMA.info("Rebuilding lookup table for structure: " + structure.getName() + " with " + dataset.size() + " items");

        // Create a new lookup table if needed
        NestedHashMap<PropertyValue_OLD, PropertyValue_OLD, CorrelationDataItem> lookupTable
                = dataset.getLookupTable() != null ? dataset.getLookupTable() : new NestedHashMap<>();

        // Clear existing entries if any
        lookupTable.clear();

        // Process in batches to avoid memory issues
        List<CorrelationDataItem> items = dataset.getDataItems();
        int batchSize = Math.min(2000, items.size() / 10);
        int processed = 0;

        for (int i = 0; i < items.size(); i += batchSize) {
            int end = Math.min(i + batchSize, items.size());
            for (int j = i; j < end; j++) {
                CorrelationDataItem item = items.get(j);

                int rowSeq = item.getRowResidue().getSequenceChainNumber();
                int colSeq = item.getColumnResidue().getSequenceChainNumber();

                // Create keys using sequence numbers
                PropertyValue_OLD rowKey = new PropertyValue_OLD(rowSeq);
                PropertyValue_OLD columnKey = new PropertyValue_OLD(colSeq);
                //PropertyValue_OLD rowKey = dataset.getRowKey(item);
                //PropertyValue_OLD columnKey = dataset.getColumnKey(item);

                if (rowKey != null && columnKey != null) {
                    lookupTable.put(rowKey, columnKey, item);
                    processed++;
                }

                // Debug sample entries
                if (processed <= 5 || processed % 50000 == 0) {
                    LOG_NMA.debug(String.format("Added to lookup table: Row=%d, Col=%d, Value=%.5f",
                            rowSeq, colSeq, item.getCorrelation()));
                }
            }

            // Log progress for large datasets
            if (items.size() > 10000 && i % 10000 == 0) {
                LOG_NMA.info("Processed " + i + " of " + items.size() + " items for lookup table");
            }
        }

        // Set the rebuilt lookup table
        dataset.setLookupTable(lookupTable);
        LOG_NMA.info("Lookup table rebuild complete for " + structure.getName() + ". Processed " + processed + " items");
    }

    /**
     * Enhanced version of getOrCreateResidueItem that uses structure-specific
     * caches
     */
    protected ResidueDataItem getOrCreateResidueItem(Residue residue) {
        if (residue == null) {
            LOG_NMA.warn("Null residue provided to getOrCreateResidueItem");
            return null;
        }

        // Get the structure for this residue
        Structure structure = residue.getStructure();
        if (structure == null) {
            LOG_NMA.warn("Residue has no associated structure");
            return null;
        }

        // Get or create the cache for this structure
        Map<Residue, ResidueDataItem> residueItems = structureResidueItemsMap.computeIfAbsent(
                structure, k -> new IdentityHashMap<>());

        // Get or create the residue item
        if (!residueItems.containsKey(residue)) {
            LOG_NMA.debug("Creating new ResidueDataItem for residue " + residue.getIdentifier()
                    + " (" + residue.resolveResidueSequenceChainNumber() + ") in structure " + structure.getName());
            residueItems.put(residue, new ResidueDataItem(residue, PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER));
        }

        return residueItems.get(residue);
    }

    /**
     * Reset caches for a specific structure
     */
    public void resetCaches(Structure structure) {
        if (structure != null) {
            LOG_NMA.info("Clearing residue caches for structure: " + structure.getName());
            structureResidueItemsMap.remove(structure);
        }
    }

    /**
     * Reset all caches
     */
    public void resetAllCaches() {
        LOG_NMA.info("Clearing all residue caches");
        structureResidueItemsMap.clear();
    }

    private boolean checkInputCorrelationFileIntegrity(File file) throws IOException {
        // Check if the file is a valid cross-correlation data file
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String firstLine = reader.readLine();
            return firstLine != null && firstLine.contains("Cross-correlation matrix of normal modes from");
        }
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
