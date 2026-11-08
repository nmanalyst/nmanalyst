package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.IncompleteDataException;
import cz.caver.nma.model.ModeType;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.nma.model.NetworkNodes;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import cz.caver.nma.computation.CancellationToken;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Optimized Loading class for reading Normal Mode Analysis files. This class
 * handles the parsing of WEBnma format files containing eigenvalues, amino acid
 * sequences, and normal mode vectors.
 *
 * @author Guest (optimized version)
 */
public class Loading implements AutoCloseable {

    private static Log log = new Log(Loading.class);

    // Optimized patterns that avoid catastrophic backtracking
    // Pattern for matching individual floating point numbers (for eigenvalues)
    // a decimal number, with an exponent as Double.toString and Float.toString write one (the modes file, T33)
    private static final Pattern FLOAT_NUMBER_PATTERN = Pattern.compile("-?\\d+\\.\\d+(E-?\\d+)?");

    // Pattern for matching individual amino acid tokens (e.g., A.ILE15)
    // Format: Chain.ResidueCode[Number]
// NEW (correct - handles mixed case residue names):
    private static final Pattern AA_TOKEN_PATTERN = Pattern.compile("([A-Z])\\.([A-Z][A-Za-z]{2})(\\d+)");

    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    /**
     * Input reader for the file
     */
    private BufferedReader in;
    NMAResult nmaResult;
    private ArrayList<NMA> modeList = new ArrayList<>();
    Structure struct;
    private File file;

    /**
     * Constructor for Loading class
     *
     * @param file The normal mode file to be loaded
     * @param struct The structure associated with this normal mode data
     * @throws IncompleteDataException if data is incomplete
     * @throws FileNotFoundException if file doesn't exist
     */
    public Loading(File file, Structure struct) throws IncompleteDataException, FileNotFoundException {
        // CRITICAL: Log the association immediately
        log.info("=== Loading Constructor Called ===");
        log.info("Thread: " + Thread.currentThread().getName());
        log.info("File: " + file.getName() + " (hash: " + file.hashCode() + ")");
        log.info("Structure: " + struct.getName() + " (hash: " + struct.hashCode() + ")");

        this.file = file;
        this.struct = struct;

        // Quick validation - read first AA line to check structure match
        try (BufferedReader testReader = new BufferedReader(new FileReader(file))) {
            String line;
            int lineCount = 0;
            while ((line = testReader.readLine()) != null && lineCount < 20) {
                if (line.trim().matches("^[A-Z]\\.[A-Za-z]{3}\\d+.*")) {
                    // Found AA line - parse first residue number
                    String[] tokens = line.trim().split("\\s+", 2);
                    if (tokens.length > 0) {
                        Matcher matcher = AA_TOKEN_PATTERN.matcher(tokens[0]);
                        if (matcher.matches()) {
                            int firstFileResidue = Integer.parseInt(matcher.group(3));

                            // Get first structure residue
                            List<Residue> residues = struct.getAminoAcidResidues();
                            if (!residues.isEmpty()) {
                                int firstStructResidue = residues.get(0).getSequenceNumber();

                                // Check for major discrepancy
                                if (Math.abs(firstFileResidue - firstStructResidue) > 20) {
                                    log.error("CONTAMINATION WARNING!");
                                    log.error("File " + file.getName() + " first residue: " + firstFileResidue);
                                    log.error("Structure " + struct.getName() + " first residue: " + firstStructResidue);
                                    // Don't throw exception yet - just warn
                                } else {
                                    log.info("Validation passed - file and structure match");
                                }
                            }
                            break;
                        }
                    }
                }
                lineCount++;
            }
        } catch (IOException e) {
            log.debug("Could not perform quick validation " + e.getMessage());
        }

        log.info("=================================");

        this.in = new BufferedReader(new FileReader(file));
        this.nmaResult = new NMAResult(nmaController.generateNMAResultId(), struct);
        this.nmaResult.setNMAs(new NMAs(nmaController.generateNMAsId(), this.nmaResult, ModeType.WEBNMA));

        // Update the file-structure map with proper synchronization
        if (!nmaController.getActiveModeFileStructMap().values().contains(struct)) {
            nmaController.getActiveModeFileStructMap().put(
                    new AbstractMap.SimpleEntry(file.hashCode(), file), struct);
        }
    }

    /**
     * Optimized method to read and validate amino acid line from a normal mode
     * file. This method performs initial validation to ensure the file format
     * is correct.
     *
     * @param file The file being read
     * @param struct The structure to validate against
     * @throws IOException if file reading fails
     * @throws InterruptedException if thread is interrupted
     * @throws IncompleteDataException if data format is invalid
     */
    public static void readAaLine(File file, Structure struct) throws IOException, InterruptedException, IncompleteDataException {
        BufferedReader in = new BufferedReader(new FileReader(file));
        if (in == null) {
            throw new IllegalStateException("Reader was closed");
        }

        String modeLine;
        int lineCount = 0;
        boolean foundAminoAcidLine = false;

        try {
            while ((modeLine = in.readLine()) != null) {
                lineCount++;

                // Check for thread interruption
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException("Thread was interrupted");
                }

                // Skip empty lines
                if (modeLine.trim().isEmpty()) {
                    continue;
                }

                String trimmedLine = modeLine.trim();

                // Line 5 should contain eigenvalues
                if (lineCount == 5) {
                    // Validate eigenvalue line using optimized method
                    if (!validateEigenvalueLine(trimmedLine)) {
                        throw new IOException("Invalid eigenvalue format at line 5");
                    }
                } // Line 6 should contain amino acid sequence
                else if (lineCount == 6) {
                    // Process amino acid line using optimized method
                    processAaLine(file, trimmedLine, struct);
                    foundAminoAcidLine = true;
                    break; // We found what we need
                }
            }

            if (!foundAminoAcidLine) {
                throw new IncompleteDataException("No amino acid sequence found in file");
            }

        } finally {
            if (in != null) {
                in.close();
            }
        }
    }

    /**
     * Validates if a line contains properly formatted eigenvalues. Optimized to
     * avoid regex catastrophic backtracking.
     *
     * @param line The line to validate
     * @return true if line contains valid eigenvalues, false otherwise
     */
    private static boolean validateEigenvalueLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return false;
        }

        // Split by whitespace and validate each token is a float
        String[] tokens = line.trim().split("\\s+");
        if (tokens.length == 0) {
            return false;
        }

        // Check each token matches float pattern
        for (String token : tokens) {
            if (!FLOAT_NUMBER_PATTERN.matcher(token).matches()) {
                return false;
            }
        }

        return true;
    }

    /**
     * Static method to process amino acid line for initial file validation.
     * Optimized to avoid catastrophic backtracking in regex matching.
     *
     * @param file The file being processed
     * @param modeLine The line containing amino acid sequence
     * @param struct The structure to validate against
     */
    private static void processAaLine(File file, String modeLine, Structure struct) {
        NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
        try {
            // Split the line into tokens by whitespace
            String[] tokens = modeLine.split("\\s+");
            List<String> modeLineList = new ArrayList<>();
            List<Integer> sequenceNumbers = new ArrayList<>();
            Set<String> chainIdentifiers = new HashSet<>();

            for (String token : tokens) {
                Matcher matcher = AA_TOKEN_PATTERN.matcher(token);
                if (matcher.matches()) {
                    modeLineList.add(token);

                    // Extract components
                    String chainId = matcher.group(1);
                    String residueCode = matcher.group(2);
                    String sequenceStr = matcher.group(3);

                    chainIdentifiers.add(chainId);
                    sequenceNumbers.add(Integer.parseInt(sequenceStr));
                } else {
                    log.warn("Invalid amino acid token format: " + token);
                }
            }

            // Validate we found valid tokens
            if (modeLineList.isEmpty()) {
                log.error("No valid amino acid tokens found in line: " + modeLine);
                return;
            }

            // Compare with structure's amino acid sequence
            List<Integer> structureSequenceNumbers = struct.getAminoAcidResidues().stream()
                    .map(r -> r.getSequenceNumber())
                    .collect(Collectors.toList());

            // Check if sequences match (when no missing residues)
            if (!sequenceNumbers.equals(structureSequenceNumbers)
                    && (nmaController.getListMissingMap() == null || nmaController.getListMissingMap().isEmpty())) {
                log.warn("Amino acid sequence mismatch between file and structure");
                return;
            }

            // Store the chain information for this file
            List<String> chainList = new ArrayList<>(chainIdentifiers);
            nmaController.getComputedForChainFileListMap().put(file, chainList);

        } catch (NumberFormatException | NullPointerException ex) {
            log.error("Error processing amino acid line", ex);
        }
    }

    /**
     * Main method to read MMTK format normal modes from file. Optimized for
     * performance with better file reading strategy.
     *
     * @return NMAs object containing all normal modes
     * @throws IOException if file reading fails
     * @throws InterruptedException if thread is interrupted
     * @throws IncompleteDataException if file format is invalid
     * @throws ExecutionException if computation fails
     * @throws StackOverflowError if parsing causes stack overflow
     */
    public NMAs readMMTKModes() throws IOException, InterruptedException,
            IncompleteDataException, ExecutionException {
        return readMMTKModes(null);
    }

    /**
     * readMMTKModes with the token of its load: once the token is cancelled the parse stops at its next line with a
     * CancellationException (no token: nothing stops it).
     */
    public NMAs readMMTKModes(CancellationToken token) throws IOException, InterruptedException,
            IncompleteDataException, ExecutionException {

        if (in == null) {
            throw new IllegalStateException("Reader was closed");
        }

        // PERFORMANCE: Read entire file into memory with larger buffer
        BufferedReader bufferedIn = new BufferedReader(in, 64 * 1024); // 64KB buffer
        List<String> allLines = new ArrayList<>(10000); // Pre-size for typical files

        String line;
        while ((line = bufferedIn.readLine()) != null) {
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }
            stopIfCancelled(token);
            allLines.add(line);
        }

        if (allLines.size() < 7) {
            throw new IncompleteDataException("File too short: missing mode vectors or header lines");
        }

        // PERFORMANCE: Process header lines
        processEigenvalueLine(allLines.get(4).trim());
        nmaResult.getNMAs().setModesFile(this.file);
        nmaController.setNmaListByStruct(struct, modeList);

        // Process amino acid line - this MUST complete before processing mode values
        processAaLine(allLines.get(5).trim(), token);

        // CRITICAL NEW SECTION: Ensure initialization is truly complete
        List<NMA> verifyList = nmaResult.getNMAs().getNMAList();
        if (verifyList == null || verifyList.isEmpty()) {
            throw new IncompleteDataException("No NMA modes available after processAaLine");
        }

        // Double-check every mode is initialized
        int uninitializedCount = 0;
        for (NMA mode : verifyList) {
            if (mode.getModeArrayList() == null || mode.getModeArrayList().isEmpty()) {
                uninitializedCount++;
                log.error("Mode " + mode.getNumber() + " (" + mode.getName()
                        + ") has uninitialized array after processAaLine!");
            }
        }

        if (uninitializedCount > 0) {
            throw new IncompleteDataException(uninitializedCount
                    + " modes have uninitialized arrays after processAaLine completed");
        }

        log.info("All " + verifyList.size()
                + " modes verified as initialized. Safe to process mode values.");

        // NOW it's safe to start parallel processing of mode values
        int totalLines = allLines.size() - 6;
        int expectedLines = nmaResult.getNMAs().getAminoAcidsLen() * 3; // 3 coordinates per residue

        // Log for debugging
        log.info("Processing mode values: " + totalLines + " lines for " + verifyList.size() + " modes");
        log.info("Expected lines based on amino acids: " + expectedLines);

        // PERFORMANCE: Parallel processing for large files
        if (totalLines > 1000 && Runtime.getRuntime().availableProcessors() > 2) {
            // Process mode values in parallel
            int numThreads = Math.min(Runtime.getRuntime().availableProcessors(), 8);
            ExecutorService executor = Executors.newFixedThreadPool(numThreads);

            try {
                // Create batches for parallel processing
                int batchSize = Math.max(100, totalLines / numThreads);
                List<Future<Void>> futures = new ArrayList<>();

                for (int start = 6; start < allLines.size(); start += batchSize) {
                    int end = Math.min(start + batchSize, allLines.size());
                    int batchStart = start;

                    // CRITICAL: Capture necessary data, not 'this' reference
                    final NMAResult finalNmaResult = this.nmaResult;
                    final int aminoAcidsLen = nmaResult.getNMAs().getAminoAcidsLen();

                    Future<Void> future = executor.submit(() -> {
                        for (int i = batchStart; i < end; i++) {
                            stopIfCancelled(token);
                            try {
                                String modeLine = allLines.get(i).trim();
                                if (modeLine.isEmpty()) {
                                    log.warn("Empty line at position " + (i + 1) + ", skipping");
                                    continue;
                                }
                                // Pass the captured references instead of using instance fields
                                processModeValuesStatic(modeLine, i - 6, finalNmaResult, aminoAcidsLen);
                            } catch (Exception e) {
                                log.error("Error processing line " + (i + 1) + ": " + e.getMessage());
                                throw new RuntimeException("Error processing line " + (i + 1), e);
                            }
                        }
                        return null;
                    });
                    futures.add(future);
                }

                // CRITICAL: Wait for ALL tasks to complete
                executor.shutdown();
                try {
                    for (Future<Void> future : futures) {
                        future.get(); // Will throw if any batch failed
                    }
                    // Ensure executor terminates
                    if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
                        executor.shutdownNow();
                        throw new RuntimeException("Parallel processing timeout");
                    }
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    if (cause instanceof RuntimeException) {
                        throw (RuntimeException) cause;
                    }
                    throw new ExecutionException("Error during parallel processing", cause);
                }
            } finally {
                // Ensure executor is always shut down
                if (!executor.isShutdown()) {
                    executor.shutdownNow();
                }
            }
        } else {
            // Sequential processing for small files
            for (int i = 6; i < allLines.size(); i++) {
                stopIfCancelled(token);
                try {
                    String modeLine = allLines.get(i).trim();
                    if (modeLine.isEmpty()) {
                        log.warn("Empty line at position " + (i + 1) + ", skipping");
                        continue;
                    }
                    processModeValues(modeLine, i - 6);
                } catch (Exception e) {
                    log.error("Error processing line " + (i + 1) + ": " + e.getMessage());
                    throw new RuntimeException("Error processing line " + (i + 1), e);
                }
            }
        }

        // PERFORMANCE: Load mass data asynchronously (not for a stopped load: nothing of it runs after its worker)
        stopIfCancelled(token);
        CompletableFuture.runAsync(() -> {
            nmaController.getMassesDataByStruct(struct);
        });

        return nmaResult.getNMAs();
    }

    private void processEigenvalueLine(String eigenLine) throws IncompleteDataException {
        if (eigenLine == null || eigenLine.trim().isEmpty()) {
            throw new IncompleteDataException("Eigenvalue line is empty");
        }

        // PERFORMANCE: Direct split and parse without regex
        String[] values = eigenLine.trim().split("\\s+");
        ArrayList<Double> eigenvalues = new ArrayList<>(values.length);

        for (String value : values) {
            try {
                eigenvalues.add(Double.parseDouble(value));
            } catch (NumberFormatException e) {
                log.warn("Invalid eigenvalue: " + value);
            }
        }

        if (eigenvalues.isEmpty()) {
            throw new IncompleteDataException("No valid eigenvalues found");
        }

        log.info("Parsed " + eigenvalues.size() + " eigenvalues");

        // Store eigenvalues in the NMAs object
        nmaResult.getNMAs().setEigenvalues(eigenvalues);

        // Initialize NMA objects with pre-sized list
        modeList = new ArrayList<>(eigenvalues.size());
        for (int i = 0; i < eigenvalues.size(); i++) {
            NMA mode = new NMA(nmaController.generateNMAId(), i, nmaResult.getNMAs());
            modeList.add(mode);
        }

        // CRITICAL: Set the NMA list in the nmaResult so processAaLine can access it
        nmaResult.getNMAs().addAll(modeList);

        log.debug("Initialized " + modeList.size() + " NMA modes in nmaResult");
    }

    public NMAResult getNmaResult() {
        return nmaResult;
    }

    public static final Map<Integer, List<Integer>> structureResidueCache = new ConcurrentHashMap<>();

    /**
     * The amino acid line, then the modes' arrays, initialised on the controller's init executor (a fixed pool shared
     * by every load). With a token, a stopped load's tasks return at once, and its wait waits in 100 ms turns until
     * every task has ended, then stops with a CancellationException (no token: nothing stops it).
     */
    private void processAaLine(String modeLine, CancellationToken loadToken) throws IncompleteDataException {
        try {
            // PERFORMANCE: Use single pass parsing with pre-sized collections
            String[] tokens = modeLine.trim().split("\\s+");
            int tokenCount = tokens.length;

            // Pre-allocate collections with exact size to avoid resizing
            List<String> validatedTokens = new ArrayList<>(tokenCount);
            List<Integer> tempList = new ArrayList<>(tokenCount);

            // PERFORMANCE: Single pass validation and number extraction
            if (tokens.length > 100) {
                // Use parallel processing for large datasets
                List<TokenData> tokenDataList = Arrays.stream(tokens).parallel()
                        .map(token -> {
                            Matcher matcher = AA_TOKEN_PATTERN.matcher(token);
                            if (matcher.matches()) {
                                return new TokenData(token, Integer.parseInt(matcher.group(3)));
                            }
                            return null;
                        })
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());

                // Extract to separate lists while maintaining order
                for (TokenData data : tokenDataList) {
                    validatedTokens.add(data.token);
                    tempList.add(data.number);
                }
            } else {
                // Sequential processing for smaller datasets
                for (String token : tokens) {
                    Matcher matcher = AA_TOKEN_PATTERN.matcher(token);
                    if (matcher.matches()) {
                        validatedTokens.add(token);
                        // Extract number directly during validation (avoid second regex pass)
                        tempList.add(Integer.parseInt(matcher.group(3)));
                    } else {
                        log.warn("Invalid amino acid token: " + token);
                    }
                }
            }

            if (validatedTokens.isEmpty()) {
                throw new IncompleteDataException("No valid amino acid tokens found in line");
            }

            // ORIGINAL FUNCTIONALITY: Set amino acid letters
            nmaResult.getNMAs().setAaLetters(validatedTokens);

            // A row names the nodes of its own chains (NetworkNodes), one token per vector; an old row names every
            // amino acid of the structure, and is checked as before
            List<String> tokenChains = new ArrayList<>(validatedTokens.stream().map(token -> token.substring(0, 1))
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
            List<Integer> nodeNumbers = NetworkNodes.nodeResidues(struct, tokenChains).stream()
                    .map(Residue::getSequenceNumber).collect(Collectors.toList());
            boolean nodeRow = tempList.equals(nodeNumbers);

            // ORIGINAL FUNCTIONALITY: Check amino acid count
            if (!nodeRow && nmaResult.getNMAs().getAminoAcidsLen() != struct.getAminoAcidResidueCount()
                    && nmaController.getListMissingMap().isEmpty()) {
                log.warn("The selected Normal Mode file has the wrong amino acid sequence for the selected structure!");
                return;
            }

            // PERFORMANCE: Optimized sequence comparison using cached structure data
            Integer structureId = struct.getId();
            Integer structureModelId = struct.getModelId();
            Integer compositeStructKey = structureId + structureModelId;
            List<Integer> compareList = nodeRow ? nodeNumbers : structureResidueCache.get(compositeStructKey);

            if (compareList == null) {
                compareList = struct.getAminoAcidResidues().stream()
                        .map(Residue::getSequenceNumber)
                        .collect(Collectors.toList());

                structureResidueCache.put(compositeStructKey, compareList);
            }

            // After getting tempList and compareList, add contamination check:
            // Check for size mismatch first - different structures often have different lengths
            if (tempList.size() != compareList.size()) {
                log.error("=== STRUCTURE CONTAMINATION DETECTED (SIZE MISMATCH) ===");
                log.error("File: " + file.getName());
                log.error("Structure (contaminated): " + struct.getName());
                log.error("File has " + tempList.size() + " residues, structure has " + compareList.size());
                log.error("This indicates the Loading instance was created with wrong structure!");
                log.error("========================================================");

                throw new IncompleteDataException("Structure contamination: file " + file.getName()
                        + " has " + tempList.size() + " residues but structure " + struct.getName()
                        + " has " + compareList.size() + " residues");
            }

            // Check sequence match - any mismatch indicates contamination
            if (!tempList.equals(compareList)) {
                // Log details for debugging
                StringBuilder mismatchDetails = new StringBuilder();
                int mismatchCount = 0;
                for (int i = 0; i < Math.min(10, Math.min(tempList.size(), compareList.size())); i++) {
                    if (!tempList.get(i).equals(compareList.get(i))) {
                        mismatchDetails.append("  Position ").append(i).append(": file has ")
                                .append(tempList.get(i)).append(", structure has ")
                                .append(compareList.get(i)).append("\n");
                        mismatchCount++;
                    }
                }

                log.error("=== STRUCTURE CONTAMINATION DETECTED (SEQUENCE MISMATCH) ===");
                log.error("File: " + file.getName());
                log.error("Structure (contaminated): " + struct.getName());
                log.error("Mismatches in first 10 residues:");
                log.error(mismatchDetails.toString());
                if (tempList.size() > 10 || compareList.size() > 10) {
                    log.error("... and possibly more mismatches beyond position 10");
                }
                log.error("This indicates the Loading instance was created with wrong structure!");
                log.error("===========================================================");

                throw new IncompleteDataException("Structure contamination: file " + file.getName()
                        + " sequence doesn't match structure " + struct.getName()
                        + " (found " + mismatchCount + "+ mismatches)");
            }

            // FIXED: Compare only the extracted numbers with compareList
            if (!tempList.equals(compareList) && nmaController.getListMissingMap().isEmpty()) {
                log.warn("The selected Normal Mode file has the wrong amino acid sequence for the selected structure!");
                return;
            }

            // PERFORMANCE: Initialize modes - MUST happen before accessing mode maps
            List<NMA> nmaList = nmaResult.getNMAs().getNMAList();
            if (nmaList == null || nmaList.isEmpty()) {
                throw new IncompleteDataException("No NMA modes found in result");
            }

            int aminoAcidsLen = nmaResult.getNMAs().getAminoAcidsLen();
            List<String> aaLetters = nmaResult.getNMAs().getAaLetters();

            // PERFORMANCE: Initialize modes - MUST complete before we can process values
            log.info("Initializing " + nmaList.size() + " NMA mode arrays...");

            if (nmaList.size() > 100) {
                // Get the executor from NMAController instance
                ExecutorService nmaInitExecutor = nmaController.getNMAInitExecutor();

                // Log executor status before starting
                nmaController.logExecutorStatus();

                // Use CompletableFuture with the controller's executor
                List<CompletableFuture<Void>> initFutures = new ArrayList<>(nmaList.size());

                // Track initialization progress
                AtomicInteger completed = new AtomicInteger(0);
                int totalModes = nmaList.size();

                for (int i = 0; i < nmaList.size(); i++) {
                    final NMA mode = nmaList.get(i);
                    final int modeIndex = i;

                    CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                        // a stopped load's queued tasks end at once
                        if (loadToken != null && loadToken.isCancelled()) {
                            return;
                        }
                        try {
                            //log.debug("Initializing mode " + modeIndex + " on thread: " + Thread.currentThread().getName());
                            mode.initModeArray(aminoAcidsLen);
                            mode.initModeAtomMap(aaLetters);

                            int done = completed.incrementAndGet();
                            if (done % 100 == 0) {
                                log.info("Mode initialization progress: " + done + "/" + totalModes);
                            }
                        } catch (Exception e) {
                            log.error("Failed to initialize mode " + modeIndex, e);
                            throw new RuntimeException("Mode initialization failed for mode " + modeIndex, e);
                        }
                    }, nmaInitExecutor);  // Use executor from controller

                    initFutures.add(future);
                }

                // CRITICAL: Wait for ALL initializations to complete with timeout
                try {
                    // Wait with a reasonable timeout (e.g., 5 minutes for large datasets)
                    CompletableFuture<Void> allFutures = CompletableFuture.allOf(
                            initFutures.toArray(new CompletableFuture[0])
                    );

                    // in 100 ms turns, the token checked at each: a stopped load still waits for its tasks to end (they
                    // return at once), so that nothing of it runs after its worker; the same 3-minute limit
                    long waitUntil = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(3);
                    while (true) {
                        try {
                            allFutures.get(100, TimeUnit.MILLISECONDS);
                            break;
                        } catch (TimeoutException turn) {
                            if (System.currentTimeMillis() > waitUntil) {
                                throw turn;
                            }
                        }
                    }
                    stopIfCancelled(loadToken);
                    log.info("Parallel initialization of " + nmaList.size() + " modes completed successfully");

                    // Log executor status after completion
                    nmaController.logExecutorStatus();

                } catch (TimeoutException e) {
                    // Cancel remaining futures
                    initFutures.forEach(f -> f.cancel(true));
                    throw new IncompleteDataException("Mode initialization timed out after 5 minutes. Completed: "
                            + completed.get() + "/" + totalModes);
                } catch (InterruptedException e) {
                    // Restore interrupt status
                    Thread.currentThread().interrupt();
                    // Cancel remaining futures
                    initFutures.forEach(f -> f.cancel(true));
                    throw new IncompleteDataException("Mode initialization was interrupted. Completed: "
                            + completed.get() + "/" + totalModes);
                } catch (ExecutionException e) {
                    // Cancel remaining futures
                    initFutures.forEach(f -> f.cancel(true));
                    Throwable cause = e.getCause();
                    throw new IncompleteDataException("Failed to initialize NMA mode arrays: "
                            + cause.getMessage());
                }
            } else {
                // Sequential for small number of modes
                for (int i = 0; i < nmaList.size(); i++) {
                    NMA mode = nmaList.get(i);
                    stopIfCancelled(loadToken);
                    try {
                        mode.initModeArray(aminoAcidsLen);
                        mode.initModeAtomMap(aaLetters);
                    } catch (Exception e) {
                        throw new IncompleteDataException("Failed to initialize mode " + i + ": " + e.getMessage());
                    }
                }
                log.info("Sequential initialization of " + nmaList.size() + " modes completed");
            }

            // CRITICAL: Verify all arrays are actually initialized before continuing
            for (int i = 0; i < nmaList.size(); i++) {
                NMA mode = nmaList.get(i);
                if (mode.getModeArrayList() == null || mode.getModeArrayList().isEmpty()) {
                    throw new IncompleteDataException("Mode array not initialized for mode " + i
                            + " after initialization phase");
                }
                if (mode.getModeArraySize() != aminoAcidsLen) {
                    throw new IncompleteDataException("Mode array size mismatch for mode " + i
                            + ": expected " + aminoAcidsLen + " but got " + mode.getModeArraySize());
                }
            }

            log.info("Verified all " + nmaList.size() + " mode arrays are properly initialized");

            // The computed chains are the row's own, in the order of its tokens
            List<String> chainList = new ArrayList<>(tokenChains);

            // ORIGINAL FUNCTIONALITY: Set computed chains (already de-duplicated)
            nmaController.setTempComputedForChainListByStruct(struct, chainList);
            nmaController.getComputedForChainFileListMap().put(file, chainList);

            // ORIGINAL FUNCTIONALITY: Update GUI state
            GUIState updatedState = nmaController.getGuiStateByStruct(struct).withComputedForChains(chainList);
            nmaController.setGuiStateByStruct(updatedState, struct);

            // ORIGINAL FUNCTIONALITY: Set computed chain list
            this.nmaResult.getNMAs().setComputedForChainList(chainList);

            log.info("Successfully processed amino acid line with " + validatedTokens.size() + " residues and " + chainList.size() + " chains");

        } catch (CancellationException stopped) {
            // the load was stopped: its caller logs it
            throw stopped;
        } catch (NumberFormatException nfe) {
            log.error("Error parsing numbers in amino acid line", nfe);
            throw new IncompleteDataException("Invalid number format in amino acid line: " + nfe.getMessage());
        } catch (IndexOutOfBoundsException e) {
            log.error("Index out of bounds in processAaLine", e);
            throw new IncompleteDataException("Failed to process amino acid line: " + e.getMessage());
        } catch (Exception e) {
            log.error("Error processing amino acid line", e);
            throw new IncompleteDataException("Failed to process amino acid line: " + e.getMessage());
        }
    }

// Helper class for parallel processing to maintain token-number pairs
    private static class TokenData {

        final String token;
        final int number;

        TokenData(String token, int number) {
            this.token = token;
            this.number = number;
        }
    }

    /**
     * Process mode vector values (lines 7+ of the file). Each atom has X,Y,Z
     * coordinates on consecutive lines.
     *
     * @param modeLine The line containing mode values
     * @param lineIndex The line index (0-based, starting from line 7)
     * @throws IncompleteDataException if data format is invalid
     */
    /** A safe point of the load's parse. */
    private static void stopIfCancelled(CancellationToken token) {
        if (token != null && token.isCancelled()) {
            throw new CancellationException(token.getCancellationReason());
        }
    }

    private void processModeValues(String modeLine, int lineIndex) throws IncompleteDataException {
        if (modeLine == null || modeLine.isEmpty()) {
            throw new IncompleteDataException("Empty mode line at index " + lineIndex);
        }

        // Split line by whitespace to get individual values
        String[] modeValues = modeLine.trim().split("\\s+");

        // Calculate which coordinate (X=0, Y=1, Z=2) and atom index
        int coordinateType = lineIndex % 3;
        int atomIndex = lineIndex / 3;

        List<NMA> nmaList = nmaResult.getNMAs().getNMAList();

        if (nmaList == null || nmaList.isEmpty()) {
            throw new IncompleteDataException("No NMA modes initialized before line " + (lineIndex + 7));
        }

        // Validate number of values matches number of modes
        if (modeValues.length != nmaList.size()) {
            throw new IncompleteDataException(
                    "Mismatch at line " + (lineIndex + 7) + ": "
                    + "Expected " + nmaList.size() + " values, but found " + modeValues.length
            );
        }

        // Validate atom index is within bounds
        int expectedAtomCount = nmaResult.getNMAs().getAminoAcidsLen();
        if (atomIndex >= expectedAtomCount) {
            throw new IncompleteDataException(
                    "Atom index " + atomIndex + " exceeds expected count " + expectedAtomCount
                    + " at line " + (lineIndex + 7)
            );
        }

        // Parse and store values for each mode
        for (int i = 0; i < nmaList.size() && i < modeValues.length; i++) {
            float value;
            try {
                value = Float.parseFloat(modeValues[i]);
            } catch (NumberFormatException ex) {
                throw new IncompleteDataException(
                        "Invalid float value at line " + (lineIndex + 7) + ", column " + (i + 1) + ": " + modeValues[i]
                );
            }

            NMA nma = nmaList.get(i);

            // Defensive check: ensure mode array is initialized
            if (nma.getModeArrayList() == null) {
                throw new IncompleteDataException(
                        "Mode array not initialized for NMA " + nma.getNumber() + " at line " + (lineIndex + 7)
                );
            }

            try {
                switch (coordinateType) {
                    case 0:
                        nma.setX(atomIndex, value);
                        break;
                    case 1:
                        nma.setY(atomIndex, value);
                        break;
                    case 2:
                        nma.setZ(atomIndex, value);
                        break;
                    default:
                        throw new IllegalStateException("Invalid coordinate type: " + coordinateType);
                }
            } catch (ArrayIndexOutOfBoundsException e) {
                throw new IncompleteDataException(
                        "Array index out of bounds for atom " + atomIndex + " in mode " + nma.getNumber()
                        + " at line " + (lineIndex + 7) + ". Mode array length: "
                        + (nma.getModeArrayList() != null ? nma.getModeArraySize() : "null")
                );
            }
        }
    }

    // Add this static method to avoid capturing 'this' reference
    private static void processModeValuesStatic(String modeLine, int lineIndex,
            NMAResult nmaResult, int expectedAminoAcidsLen) throws IncompleteDataException {

        if (modeLine == null || modeLine.isEmpty()) {
            throw new IncompleteDataException("Empty mode line at index " + lineIndex);
        }

        if (nmaResult == null) {
            throw new IncompleteDataException("NMAResult is null at line index " + lineIndex);
        }

        // Split line by whitespace to get individual values
        String[] modeValues = modeLine.trim().split("\\s+");

        // Calculate which coordinate (X=0, Y=1, Z=2) and atom index
        int coordinateType = lineIndex % 3;
        int atomIndex = lineIndex / 3;

        List<NMA> nmaList = nmaResult.getNMAs().getNMAList();

        if (nmaList == null || nmaList.isEmpty()) {
            throw new IncompleteDataException(
                    "No NMA modes found when processing line " + (lineIndex + 7)
                    + ". This suggests processEigenvalueLine failed or didn't run.");
        }

        // Validate atom index is within bounds
        if (atomIndex >= expectedAminoAcidsLen) {
            throw new IncompleteDataException(
                    "Atom index " + atomIndex + " exceeds expected count " + expectedAminoAcidsLen
                    + " at line " + (lineIndex + 7));
        }

        // Process values for each mode
        for (int i = 0; i < nmaList.size() && i < modeValues.length; i++) {
            float value;
            try {
                value = Float.parseFloat(modeValues[i]);
            } catch (NumberFormatException ex) {
                throw new IncompleteDataException(
                        "Invalid float value at line " + (lineIndex + 7) + ", column " + (i + 1) + ": " + modeValues[i]);
            }

            NMA nma = nmaList.get(i);

            // Pre-check the mode's state
            if (nma.getModeArrayList() == null) {
                throw new IncompleteDataException(
                        "Mode " + i + " (" + nma.getName() + ") has null array when processing line "
                        + (lineIndex + 7) + ". This indicates incomplete initialization.");
            }

            // Set values based on coordinate type
            try {
                switch (coordinateType) {
                    case 0:
                        nma.setX(atomIndex, value);
                        break;
                    case 1:
                        nma.setY(atomIndex, value);
                        break;
                    case 2:
                        nma.setZ(atomIndex, value);
                        break;
                    default:
                        throw new IllegalStateException("Invalid coordinate type: " + coordinateType);
                }
            } catch (Exception e) {
                throw new IncompleteDataException(
                        "Error setting coordinate for atom " + atomIndex + " in mode " + nma.getNumber()
                        + " at line " + (lineIndex + 7) + ": " + e.getMessage());
            }
        }
    }

    /**
     * Utility method to split a list into chunks of specified size. Used for
     * batch processing of data.
     *
     * @param list The list to split
     * @param chunkSize The size of each chunk
     * @return List of chunks
     */
    static <T> List<List<T>> chopped(List<T> list, final int chunkSize) {
        List<List<T>> parts = new ArrayList<>();
        final int totalSize = list.size();
        for (int i = 0; i < totalSize; i += chunkSize) {
            parts.add(new ArrayList<>(
                    list.subList(i, Math.min(totalSize, i + chunkSize)))
            );
        }
        return parts;
    }

    /**
     * Close the file reader and release resources.
     *
     * @throws Exception if closing fails
     */
    @Override
    public void close() throws Exception {
        if (in != null) {
            try {
                in.close();
            } finally {
                in = null;
            }
        }
    }
}
