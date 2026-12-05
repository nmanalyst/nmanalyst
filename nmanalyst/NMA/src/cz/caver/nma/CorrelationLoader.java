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
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NetworkNodes;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.visitlab.core.collections.NestedHashMap;
import cz.visitlab.core.controller.AbstractController;
import cz.visitlab.visualization.properties.PropertyID;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;

/**
 * Loads a structure's correlation file into a heat map that nobody sees until it is whole.
 * <p>
 * One task on a worker thread reads the file in batches of {@link #BATCH_LINES} lines into private structures: the
 * items in a list presized to the square of the residues of the computed chains, the correlation map, and the two
 * lists the sticks take their thresholds from. Then it checks the whole set: each pair once, as many pairs as the
 * square of the file's residues, every residue in the structure, every value finite and within -1 and 1, and the
 * value of (i, j) equal to that of (j, i), each to {@link #TOLERANCE}. Only then does the complete list go into a new
 * dataset, in one call. The task hands back a {@link Loaded}; publishing it is the controller's
 * (NMAController.publishLoadedCorrelations). A load that cannot finish completes exceptionally with a
 * {@link CorrelationLoadException} that says why, and leaves nothing behind.
 */
public class CorrelationLoader extends AbstractController {

    private static final Log LOG_NMA = new Log(CorrelationLoader.class);

    /** Lines read between two progress reports, and between two checks for a cancel or a newer load. */
    static final int BATCH_LINES = 50_000;

    /** A load whose batches have not moved for this long is reported in the log; it is never cut. */
    static final long STALL_REPORT_MS = 120_000L;

    /** How far the value of (i, j) may differ from that of (j, i), and lie beyond -1 or 1. */
    static final double TOLERANCE = 1e-6;

    /** The line that ends the correlation file's header (CorrelationsExport). */
    private static final String FORMAT_LINE = "# Format: Residue1 Residue2 CorrelationValue within8Angstroms";

    /** The progress handle's units: reading the file, then checking, building, and updating the properties. */
    private static final int PROGRESS_UNITS = 1000;
    private static final int PROGRESS_READ = 800;

    /** The loads' worker pool: daemon threads, which end after a minute without a load. */
    private static final ExecutorService LOADS = Executors.newCachedThreadPool(daemonThreads("Correlation-Load"));
    private static final ScheduledExecutorService WATCHDOG
            = Executors.newSingleThreadScheduledExecutor(daemonThreads("Correlation-Load-Watchdog"));

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);

    private final Map<Structure, Map<Residue, ResidueDataItem>> structureResidueItemsMap = Collections.synchronizedMap(new HashMap<>());

    /** What a load built, whole and checked, for the controller to publish. Nobody else holds any of it. */
    public static final class Loaded {

        public final Structure structure;
        public final File file;
        /** The chains the chart result is made for (as processComputationResult takes them). */
        public final List<String> chains;
        public final CorrelationDataset dataset;
        public final Map<Residue, Map<Residue, Double>> correlationMap;
        /** The sticks' threshold lists, sorted by absolute value. */
        public final List<Float> positiveThresholdList;
        public final List<Float> negativeThresholdList;

        Loaded(Structure structure, File file, List<String> chains, CorrelationDataset dataset,
                Map<Residue, Map<Residue, Double>> correlationMap, List<Float> positive, List<Float> negative) {
            this.structure = structure;
            this.file = file;
            this.chains = chains;
            this.dataset = dataset;
            this.correlationMap = correlationMap;
            this.positiveThresholdList = positive;
            this.negativeThresholdList = negative;
        }
    }

    /** How the caller follows a load. Both methods are called on the load's thread. */
    public interface Control {

        /** False once the load is no longer wanted: a newer load or computation, or the structure removed. */
        boolean stillWanted();

        /** After each batch: the lines read so far, and the lines the file is expected to hold. */
        default void batchRead(long lines, long expectedLines) {
        }
    }

    /**
     * Loads the structure's correlation file; see the class description. The progress handle's cancel stops the load
     * at its next batch.
     */
    public Promise<Loaded> load(Structure structure, File file, Control control) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        ProgressHandle progress = ProgressHandleFactory.createHandle("Loading the correlations of " + structure.getName(),
                () -> {
                    cancelled.set(true);
                    return true;
                });
        CompletableFuture<Loaded> result = new CompletableFuture<>();
        LOADS.execute(() -> {
            AtomicLong lastBatch = new AtomicLong(System.currentTimeMillis());
            AtomicBoolean stallReported = new AtomicBoolean(false);
            ScheduledFuture<?> watchdog = WATCHDOG.scheduleWithFixedDelay(
                    () -> reportStall(structure, file, lastBatch, stallReported),
                    STALL_REPORT_MS, STALL_REPORT_MS / 4, TimeUnit.MILLISECONDS);
            long[] pairs = {0};
            progress.start(PROGRESS_UNITS);
            try {
                result.complete(build(structure, file, control, cancelled, progress, lastBatch, pairs));
            } catch (OutOfMemoryError ex) {
                // what the build held were its own locals: none is reachable any more
                result.completeExceptionally(new CorrelationLoadException(CorrelationLoadException.Kind.FAILED,
                        CorrelationMemoryEstimate.outOfMemory(structure.getName(), pairs[0]), ex));
            } catch (CorrelationLoadException ex) {
                result.completeExceptionally(ex);
            } catch (Throwable ex) {
                // any other error too: a load that never completes would leave the window waiting for it
                result.completeExceptionally(new CorrelationLoadException(CorrelationLoadException.Kind.FAILED,
                        "The correlations of " + structure.getName() + " could not be read from " + file.getName()
                        + ": " + ex, ex));
            } finally {
                watchdog.cancel(false);
                progress.finish();
            }
        });
        return Promises.from(result);
    }

    private Loaded build(Structure structure, File file, Control control, AtomicBoolean cancelled,
            ProgressHandle progress, AtomicLong lastBatch, long[] pairs) throws IOException, CorrelationLoadException {
        String name = structure.getName();
        if (!checkInputCorrelationFileIntegrity(file)) {
            throw failed(name, file.getName() + " is not a correlation file of NMAnalyst");
        }
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (!nmaResult.isPresent()) {
            throw failed(name, "its normal modes are not loaded");
        }
        List<String> chains = nmaResult.get().getNMAs().getComputedForChainList();
        if (chains == null || chains.isEmpty()) {
            chains = nmaController.getComputedChainsForStructure(structure);
        }

        // What the file is read against, copied under the structure's lock: its residues by id, and the C-alpha
        // atoms' places at the reference snapshot, over which the sticks' thresholds are taken (pairs more than 8 A
        // apart, as NMAController.compCorrs takes them). The lock is not held while the file is read.
        int snapshotId = nmaController.getActiveInitialStructureSnapshotIdByStruct(structure);
        Map<Integer, Residue> residuesById = new HashMap<>();
        Map<Residue, Vector3f> alphaCarbons = new IdentityHashMap<>();
        boolean measurable;
        int chainResidues;
        structureController.lockStructureWrite(structure);
        try {
            measurable = snapshotId < structure.getSnapshotCount();
            for (Residue residue : structure.getResidues()) {
                residuesById.put(residue.getId(), residue);
                Atom alphaCarbon = residue.getAlphaCarbon();
                if (measurable && alphaCarbon != null) {
                    alphaCarbons.put(residue, new Vector3f(alphaCarbon.getPosition(snapshotId)));
                }
            }
            chainResidues = nmaController.getChainListResidues(structure, chains).size();
        } finally {
            structureController.unlockStructureWrite(structure);
        }
        if (!measurable) {
            ReasonLog.warn("Snapshot " + snapshotId + " of " + name + " is not loaded:"
                    + " the correlation sticks' thresholds are taken over every pair of " + file.getName());
        }

        // The memory the matrix needs, before anything is built
        long expected = (long) chainResidues * chainResidues;
        pairs[0] = expected;
        String refusal = CorrelationMemoryEstimate.refusal(name, expected);
        if (refusal != null) {
            throw new CorrelationLoadException(CorrelationLoadException.Kind.FAILED, refusal);
        }
        LOG_NMA.info("Loading " + file.getName() + " for " + name + ": about " + expected + " pairs of "
                + chainResidues + " residues of chains " + chains + ", about "
                + CorrelationMemoryEstimate.requiredBytes(expected) / (1024 * 1024) + " MB needed of "
                + CorrelationMemoryEstimate.availableHeap.getAsLong() / (1024 * 1024) + " MB free");

        // 1. The file, in batches, into private structures
        progress.progress("Reading " + file.getName(), 0);
        List<CorrelationDataItem> items = new ArrayList<>((int) Math.min(Math.max(expected, 16), Integer.MAX_VALUE - 8));
        int[] rows = new int[(int) Math.min(Math.max(expected, 16), Integer.MAX_VALUE - 8)];
        int[] columns = new int[rows.length];
        Map<Integer, Integer> indexById = new HashMap<>();
        List<Residue> residueOfIndex = new ArrayList<>();
        Map<Integer, ResidueDataItem> residueItems = new HashMap<>();
        Map<Residue, Map<Residue, Double>> correlationMap = new ConcurrentHashMap<>();
        List<Float> positive = new ArrayList<>();
        List<Float> negative = new ArrayList<>();
        long lines = 0;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            boolean header = true;
            String line;
            while ((line = reader.readLine()) != null) {
                if (header) {
                    if (line.trim().startsWith(FORMAT_LINE)) {
                        header = false;
                    }
                    continue;
                }
                String[] tokens = line.trim().split("\\s+");
                if (tokens.length != 4) {
                    continue;
                }
                lines++;
                int residueId1 = Integer.parseInt(tokens[0]);
                int residueId2 = Integer.parseInt(tokens[1]);
                double correlationValue = Double.parseDouble(tokens[2]);
                boolean within8Angstroms = Boolean.parseBoolean(tokens[3]);
                if (!within8Angstroms) {
                    continue;
                }
                Residue res1 = residuesById.get(residueId1);
                Residue res2 = residuesById.get(residueId2);
                if (res1 == null || res2 == null) {
                    throw failed(name, "the file names residue id " + (res1 == null ? residueId1 : residueId2)
                            + " (line " + lines + " of its pairs), which " + name + " does not have");
                }
                if (!(Math.abs(correlationValue) <= 1 + TOLERANCE)) {
                    throw failed(name, "the value " + tokens[2] + " of " + describe(res1) + " and " + describe(res2)
                            + " is not a correlation (finite, within -1 and 1)");
                }

                CorrelationDataItem item = new CorrelationDataItem(
                        residueItems.computeIfAbsent(residueId1, id -> new ResidueDataItem(res1, PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER)),
                        residueItems.computeIfAbsent(residueId2, id -> new ResidueDataItem(res2, PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER)),
                        (float) correlationValue);
                int n = items.size();
                if (n == rows.length) {
                    rows = Arrays.copyOf(rows, n + n / 2 + 16);
                    columns = Arrays.copyOf(columns, rows.length);
                }
                rows[n] = indexOf(residueId1, res1, indexById, residueOfIndex);
                columns[n] = indexOf(residueId2, res2, indexById, residueOfIndex);
                items.add(item);
                correlationMap.computeIfAbsent(res1, r -> new ConcurrentHashMap<>()).put(res2, correlationValue);
                boolean listed = !measurable || countsForStickThresholds(alphaCarbons.get(res1), alphaCarbons.get(res2));
                if (listed && correlationValue > 0) {
                    positive.add((float) correlationValue);
                } else if (listed && correlationValue < 0) {
                    negative.add((float) correlationValue);
                }

                if (lines % BATCH_LINES == 0) {
                    batchRead(name, control, cancelled, progress, lastBatch, lines, expected);
                }
            }
        }
        batchRead(name, control, cancelled, progress, lastBatch, lines, expected);
        positive.sort(Comparator.comparingDouble(Math::abs));
        negative.sort(Comparator.comparingDouble(Math::abs));

        // A residue of the computed chains that is no node of the network (NetworkNodes): an earlier version wrote
        // it, with 0.0, and put the values of the residues after it on the residue before their own
        List<String> computedChains = chains;
        List<Residue> notNodes = residueOfIndex.stream().filter(r -> r.getChain() != null
                && computedChains.contains(r.getChain().getIdentifier()) && !NetworkNodes.isPolymerResidueWithCa(r))
                .collect(Collectors.toList());
        if (!notNodes.isEmpty()) {
            String withoutCa = notNodes.stream().filter(r -> NetworkNodes.nodeCa(r) == null)
                    .map(CorrelationLoader::describe).collect(Collectors.joining(", "));
            String others = notNodes.stream().filter(r -> NetworkNodes.nodeCa(r) != null)
                    .map(CorrelationLoader::describe).collect(Collectors.joining(", "));
            throw failed(name, "they were saved by an earlier version of NMAnalyst, which put the correlations that"
                    + " follow a residue without a CA on the wrong residues."
                    + (withoutCa.isEmpty() ? "" : " Residues without a CA: " + withoutCa + ".")
                    + (others.isEmpty() ? "" : " Residues that are not in the network: " + others + ".")
                    + " Please compute the correlations again");
        }

        // 2. The whole set
        progress.progress("Checking the correlations of " + name, PROGRESS_READ + 20);
        int count = items.size();
        int residues = residueOfIndex.size();
        if (count == 0) {
            throw failed(name, file.getName() + " holds no correlation");
        }
        long cells = (long) residues * residues;
        float[] values = new float[(int) cells];
        BitSet seen = new BitSet((int) cells);
        for (int i = 0; i < count; i++) {
            int cell = rows[i] * residues + columns[i];
            if (seen.get(cell)) {
                throw failed(name, "the pair of " + describe(residueOfIndex.get(rows[i])) + " and "
                        + describe(residueOfIndex.get(columns[i])) + " appears twice");
            }
            seen.set(cell);
            values[cell] = items.get(i).getCorrelation();
        }
        if (count != cells) {
            int missing = seen.nextClearBit(0);
            throw failed(name, (cells - count) + " of the " + cells + " pairs of its " + residues
                    + " residues are missing, the first that of " + describe(residueOfIndex.get(missing / residues))
                    + " and " + describe(residueOfIndex.get(missing % residues)));
        }
        for (int i = 0; i < residues; i++) {
            for (int j = i + 1; j < residues; j++) {
                float ij = values[i * residues + j];
                float ji = values[j * residues + i];
                if (Math.abs(ij - ji) > TOLERANCE) {
                    throw failed(name, describe(residueOfIndex.get(i)) + " and " + describe(residueOfIndex.get(j))
                            + " have " + ij + " one way and " + ji + " the other");
                }
            }
        }
        stopIfNotWanted(name, control, cancelled);

        // 3. One call: the dataset's list copied once, its lookup built once
        progress.progress("Building the heat map of " + name, PROGRESS_READ + 50);
        CorrelationDataset dataset = new CorrelationDataset();
        dataset.addDataItems(items);
        if (dataset.size() != count) {
            throw failed(name, "the heat map took " + dataset.size() + " of its " + count + " pairs");
        }
        progress.progress("Updating the heat map's properties", PROGRESS_READ + 100);
        // the batched update steps by a tenth of the items, which is 0 below 10
        if (count >= 10) {
            dataset.updateDatasetPropertiesInBatches();
        } else {
            dataset.updateDatasetProperties();
        }
        ensureLookupTableValid(dataset);
        stopIfNotWanted(name, control, cancelled);

        LOG_NMA.info("Loaded " + count + " correlations of " + residues + " residues for " + name + " from "
                + file.getName() + ": every check passed");
        return new Loaded(structure, file, Collections.unmodifiableList(new ArrayList<>(chains)), dataset,
                correlationMap, positive, negative);
    }

    private void batchRead(String name, Control control, AtomicBoolean cancelled, ProgressHandle progress,
            AtomicLong lastBatch, long lines, long expected) throws CorrelationLoadException {
        lastBatch.set(System.currentTimeMillis());
        control.batchRead(lines, expected);
        int units = expected > 0 ? (int) Math.min(PROGRESS_READ, lines * PROGRESS_READ / expected) : 0;
        progress.progress("Read " + lines + " of about " + expected + " correlations of " + name, units);
        stopIfNotWanted(name, control, cancelled);
    }

    private static void stopIfNotWanted(String name, Control control, AtomicBoolean cancelled) throws CorrelationLoadException {
        if (cancelled.get()) {
            throw new CorrelationLoadException(CorrelationLoadException.Kind.CANCELLED,
                    "Loading the correlations of " + name + " was cancelled.");
        }
        if (!control.stillWanted()) {
            throw new CorrelationLoadException(CorrelationLoadException.Kind.STALE,
                    "The correlations of " + name + " being loaded are no longer wanted: a newer load or computation"
                    + " of its correlations started, or the structure was removed.");
        }
    }

    private static void reportStall(Structure structure, File file, AtomicLong lastBatch, AtomicBoolean reported) {
        long quiet = System.currentTimeMillis() - lastBatch.get();
        if (quiet >= STALL_REPORT_MS && reported.compareAndSet(false, true)) {
            LOG_NMA.warn("The correlation load of " + structure.getName() + " from " + file.getName()
                    + " has not moved for " + quiet / 1000 + " s; it goes on");
        } else if (quiet < STALL_REPORT_MS) {
            reported.set(false);
        }
    }

    private static int indexOf(int residueId, Residue residue, Map<Integer, Integer> indexById, List<Residue> residueOfIndex) {
        Integer index = indexById.get(residueId);
        if (index == null) {
            index = residueOfIndex.size();
            indexById.put(residueId, index);
            residueOfIndex.add(residue);
        }
        return index;
    }

    private static String describe(Residue residue) {
        return residue.getIdentifier() + " " + residue.getSequenceNumber()
                + (residue.getChain() != null ? " (chain " + residue.getChain().getIdentifier() + ")" : "");
    }

    private static CorrelationLoadException failed(String name, String reason) {
        return new CorrelationLoadException(CorrelationLoadException.Kind.FAILED,
                "The correlations of " + name + " were not loaded: " + reason + ".");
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

    /** The same rule over C-alpha places copied beforehand; null for a residue without a C-alpha. */
    static boolean countsForStickThresholds(Vector3f alphaCarbon1, Vector3f alphaCarbon2) {
        return alphaCarbon1 != null && alphaCarbon2 != null && VecmathUtils.distance(alphaCarbon1, alphaCarbon2) > 8;
    }

    private static ThreadFactory daemonThreads(String prefix) {
        AtomicInteger count = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, prefix + "-" + count.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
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
