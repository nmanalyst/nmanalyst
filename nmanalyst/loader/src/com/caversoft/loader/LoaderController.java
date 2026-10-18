package com.caversoft.loader;

import com.caversoft.configuration.Configuration;
import com.caversoft.console.Console;
import com.caversoft.core.gui.dialog.AbstractDialog;
import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.core.utilities.CompletionUtils;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.amber.AmberStructureLoader;
import com.caversoft.loader.charmm.CHARMMStructureLoader;
import com.caversoft.loader.command.FetchCommand;
import com.caversoft.loader.command.LoadCommand;
import com.caversoft.loader.exception.StructureIdException;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.loader.exception.UnknownStructureFormatException;
import com.caversoft.loader.gromacs.GromacsStructureLoader;
import com.caversoft.loader.gui.WorkspaceFileNotFoundDialog;
import com.caversoft.loader.gui.dynamics.TrimmedAtomsNotificationDialog;
import com.caversoft.loader.gui.options.LoaderOptionsPanelController;
import com.caversoft.loader.mmcif.MMCIFStructureDownloader;
import com.caversoft.loader.mmcif.MMCIFStructureFileFilter;
import com.caversoft.loader.mmcif.MMCIFStructureLoader;
import com.caversoft.loader.mol.MOLStructureFileFilter;
import com.caversoft.loader.mol.MOLStructureLoader;
import com.caversoft.loader.mol2.MOL2StructureFileFilter;
import com.caversoft.loader.mol2.MOL2StructureLoader;
import com.caversoft.loader.pdb.PDBStructureDownloader;
import com.caversoft.loader.pdb.PDBStructureExporter;
import com.caversoft.loader.pdb.PDBStructureFileFilter;
import com.caversoft.loader.pdb.PDBStructureLoader;
import com.caversoft.loader.pdb.PDBStructureLoader3DM;
import com.caversoft.loader.pdbx.PDBXStructureFileFilter;
import com.caversoft.loader.pdbx.PDBXStructureLoader;
import com.caversoft.loader.pqr.PQRReader;
import com.caversoft.loader.pqr.PQRStructureFileFilter;
import com.caversoft.loader.pqr.PQRStructureLoader;
import com.caversoft.loader.sdf.SDFStructureFileFilter;
import com.caversoft.loader.sdf.SDFStructureLoader;
import com.caversoft.loader.util.CrossPlatformPathResolver;
import com.caversoft.loader.util.ManifestManager;
import com.caversoft.loader.util.PathResolutionCache;
import com.caversoft.loader.util.PathResolutionEngine;
import com.caversoft.loader.util.PathResolverFactory;
import com.caversoft.loader.util.PathSanitizer;
import com.caversoft.loader.util.StructureMapping;
import com.caversoft.loader.util.StructureMappingManifest;
import com.caversoft.loader.util.StructureRecord;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.exception.StructureInconsistenceException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceDataListener;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.awt.EventQueue;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.tascalate.concurrent.DependentPromise;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.mutable.MutableObject;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;
import org.openide.util.lookup.ServiceProviders;
import cz.caver.workspace.ExtraDataSourceRegistry;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilenameFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Controller for the loader module.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProviders({
    @ServiceProvider(service = LoaderController.class),
    @ServiceProvider(service = ExtraDataSourceRegistry.class)
})
@WorkspaceMember(uuid = "642fdd8a-4eed-4820-bad1-c81a0992483c")
public class LoaderController implements StructureListener, WorkspaceListener, WorkspaceDataListener, ExtraDataSourceRegistry {

    public static final int NO_SNAPSHOT_LIMIT = -1;

    private Log log = new Log(LoaderController.class);

    private Configuration configuration;
    private WorkspaceController workspaceController;
    private StructureController structureController;
    private StructureColorController structureColorController;
    /**
     * Dynamics loaders that were used to load a dynamics. A dynamics loader may
     * use system resources, e.g., opened files, that should be closed after
     * structure removal.
     */
    private Map<File, DynamicsLoader> notLoadedDynamicsLoaders = new HashMap<>();
    private Map<Structure, DynamicsLoader> dynamicsLoaders = new HashMap<>();
    /**
     * Support for saving and loading of dynamic structures with user extension.
     */
    private Map<File, StructureFileFormat> notLoadedDynamicsFormats = new HashMap<>();
    private Map<Structure, StructureFileFormat> dynamicsFormats = new HashMap<>();
    /**
     * Request processor.
     */
    private RequestProcessor rp = new RequestProcessor("CA-Loader-Controller", 1, true);
    /**
     * Modified sources that could be obtained while loading extra data.
     */
    private List<List<File>> modifiedSources;

    // Registry map
    private final Map<String, File> extraDataSourceRegistry = new ConcurrentHashMap<>();

    private boolean isWorkspaceSaveInProgress = false;

    private final Map<String, File> fileNameSourceRegistry = new ConcurrentHashMap<>();
    private StructureMappingManifest currentManifest = null;
    private static final String STRUCTURE_MAPPING_MANIFEST = "structure_mapping.json";

    private final PathResolutionCache pathCache = new PathResolutionCache();
    private final CrossPlatformPathResolver pathResolver;

    private StructureMappingManifest pendingSaveManifest = null;

    private File lastExtraDataDirectory;

    /**
     * The manifest entries of the workspace being loaded, by structure name, each with the record of the structure's
     * file when the workspace was saved with one (StructureRecord).
     */
    private final Map<String, StructureMapping> loadedStructureMappings = new ConcurrentHashMap<>();

    private final Map<String, CompletableFuture<Structure>> structureLoadCompletionSignals
            = new ConcurrentHashMap<>();

    public CompletableFuture<Structure> getStructureLoadingFuture(String structureName) {
        return structureLoadCompletionSignals.computeIfAbsent(structureName,
                k -> new CompletableFuture<>());
    }

    public void clearLoadingSignals() {
        structureLoadCompletionSignals.clear();
    }

    private void clearRegistries() {
        log.info("Clearing all registries and caches");
        extraDataSourceRegistry.clear();
        fileNameSourceRegistry.clear();
        pathCache.clearAll();
        currentManifest = null;
    }

    private StructureMappingManifest loadManifest(File manifestFile) {
        try {
            // Try JSON first
            ObjectMapper mapper = new ObjectMapper();
            return mapper.readValue(manifestFile, StructureMappingManifest.class);
        } catch (Exception e) {
            log.warn("Failed to load manifest as JSON, trying Java serialization", e);
            try (ObjectInputStream ois = new ObjectInputStream(
                    new FileInputStream(manifestFile))) {
                return (StructureMappingManifest) ois.readObject();
            } catch (Exception e2) {
                log.error("Failed to load manifest completely", e2);
                return null;
            }
        }
    }

    private void processIndexedDirectory(File indexDir, File importDir) {
        String indexStr = indexDir.getName();
        log.debug("Processing indexed directory: " + indexStr);

        // List all contents for debugging
        File[] allFiles = indexDir.listFiles();
        if (allFiles != null) {
            log.debug("Contents of directory " + indexStr + ":");
            for (File f : allFiles) {
                log.debug("  - " + f.getName() + " (file=" + f.isFile()
                        + ", size=" + (f.isFile() ? f.length() : "N/A") + ")");
            }
        }

        long endTime = System.currentTimeMillis() + 15000; // 15 second timeout

        // Find PDB files
        // Enhanced PDB file discovery
        File[] pdbFiles = findPDBFiles(indexDir);

        if (pdbFiles.length == 0) {
            // Try looking for any file that might be a PDB with different casing
            if (allFiles != null) {
                log.debug("Contents of directory :" + indexDir.getName());
                for (File f : allFiles) {
                    log.debug("  - {} (file={}, size={})" + " "
                            + f.getName() + " " + f.isFile() + " " + f.length());

                    // Check if this might be a PDB file with unusual casing
                    String name = f.getName();
                    if (name != null && name.toLowerCase().endsWith(".pdb") && f.isFile()) {
                        log.warn("Found potential PDB file with non-standard casing: " + name);
                        // Add to PDB files array
                        pdbFiles = new File[]{f};
                        break;
                    }
                }
            }
        }

        // Process first PDB file
        File sourceFile = Arrays.asList(pdbFiles).get(0);
        String originalFileName = sourceFile.getName();

        try {
            // Move to import directory
            File destFile = new File(importDir, originalFileName);
            Files.move(sourceFile.toPath(), destFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING);

            log.info("Moved [" + originalFileName + "] to import directory");

            // Register with intelligent mapping
            registerStructureFile(indexStr, originalFileName, destFile);

        } catch (IOException e) {
            log.error("Failed to move file: " + sourceFile, e);
        }
    }

    private void registerStructureFile(String indexStr, String originalFileName, File file) {
        if (currentManifest != null) {
            // Use manifest for mapping
            try {
                int index = Integer.parseInt(indexStr);
                Optional<StructureMapping> mapping = currentManifest.getMappingsSortedByOrder()
                        .stream()
                        .filter(m -> m.getLoadOrder() == index)
                        .findFirst();

                if (mapping.isPresent()) {
                    StructureMapping m = mapping.get();
                    registerWithMapping(m, file);
                    return;
                }
            } catch (NumberFormatException e) {
                log.warn("Invalid index: " + indexStr);
            }
        }

        // Fallback: derive structure name
        String structureName = deriveStructureName(originalFileName);
        registerDirectly(structureName, originalFileName, file);
    }

    /**
     * Registers a structure mapping with all necessary variations for flexible
     * lookup. This is the primary method for registering structure-to-file
     * mappings.
     */
    private void registerWithMapping(StructureMapping mapping, File file) {
        String structureName = mapping.getStructureName();
        String originalFileName = mapping.getOriginalFileName();

        // Primary registrations - these are the canonical mappings
        extraDataSourceRegistry.put(structureName, file);
        fileNameSourceRegistry.put(originalFileName, file);

        // Generate and register all variations for flexible lookup
        Set<String> variations = generateComprehensiveVariations(structureName, originalFileName);

        // Register all variations
        for (String variation : variations) {
            fileNameSourceRegistry.putIfAbsent(variation, file);
        }

        log.debug("Registered mapping: " + structureName + " -> " + file.getName()
                + " with " + variations.size() + " variations");
    }

    /**
     * Generates a comprehensive set of variations for flexible file lookup.
     * This ensures we can find files regardless of case, chain identifiers, or
     * extensions.
     */
    private Set<String> generateComprehensiveVariations(String structureName, String originalFileName) {
        Set<String> variations = new HashSet<>();

        // === Structure Name Variations ===
        // Basic case variations of the structure name
        variations.add(structureName.toLowerCase());
        variations.add(structureName.toUpperCase());

        // === Filename-based Variations ===
        // Remove extension to get base filename
        String filenameNoExt = originalFileName;
        int dotIndex = originalFileName.lastIndexOf('.');
        if (dotIndex > 0) {
            filenameNoExt = originalFileName.substring(0, dotIndex);
            variations.add(filenameNoExt);
            variations.add(filenameNoExt.toLowerCase());
            variations.add(filenameNoExt.toUpperCase());
        }

        // === Chain Identifier Handling ===
        // Use PathSanitizer to remove chain identifiers
        String cleanedFilename = PathSanitizer.removeChainIdentifiers(filenameNoExt);
        if (!cleanedFilename.equals(filenameNoExt)) {
            variations.add(cleanedFilename);
            variations.add(cleanedFilename.toLowerCase());
            variations.add(cleanedFilename.toUpperCase());
        }

        // === PDB Code Extraction ===
        // Extract potential PDB code using PathSanitizer
        String extractedName = PathSanitizer.extractStructureName(originalFileName);
        variations.add(extractedName);
        variations.add(extractedName.toLowerCase());
        variations.add(extractedName.toUpperCase());

        // If it's a valid PDB code, ensure we have all case variations
        if (PathSanitizer.isProbablePdbCode(extractedName.toLowerCase())) {
            String pdbCode = extractedName.substring(0, 4);
            variations.add(pdbCode.toLowerCase());
            variations.add(pdbCode.toUpperCase());
        }

        // === Common Chain Patterns ===
        // Add common patterns that might be used for lookup
        // Based on the structure name (e.g., "1BVY" -> "1bvy_A", "1bvy_a", etc.)
        String lowerStructure = structureName.toLowerCase();
        String upperStructure = structureName.toUpperCase();

        for (String chain : new String[]{"A", "B", "C", "D", "a", "b", "c", "d"}) {
            // Pattern: structurename_chain
            variations.add(lowerStructure + "_" + chain);
            variations.add(upperStructure + "_" + chain);
            variations.add(lowerStructure + "-" + chain);

            // Pattern: structurename_chain_
            variations.add(lowerStructure + "_chain_" + chain);
            variations.add(lowerStructure + "_chain" + chain);
        }

        // === Handle Special Cases ===
        // If the original filename has underscores, try to extract parts
        if (filenameNoExt.contains("_")) {
            String[] parts = filenameNoExt.split("_");
            if (parts.length > 0) {
                // First part might be the PDB code
                variations.add(parts[0]);
                variations.add(parts[0].toLowerCase());
                variations.add(parts[0].toUpperCase());
            }
        }

        return variations;
    }

    /**
     * Registers a direct mapping without a StructureMapping object. Used as a
     * fallback when manifest is not available.
     */
    private void registerDirectly(String structureName, String originalFileName, File file) {
        // Primary registrations
        extraDataSourceRegistry.put(structureName, file);
        fileNameSourceRegistry.put(originalFileName, file);

        // Generate variations (reuse the comprehensive method)
        Set<String> variations = generateComprehensiveVariations(structureName, originalFileName);

        for (String variation : variations) {
            fileNameSourceRegistry.putIfAbsent(variation, file);
        }

        log.debug("Registered direct mapping: " + structureName + " -> " + file.getName());
    }

    // ==================== LOOKUP FUNCTIONALITY ====================
    /**
     * Retrieves the registered extra source file for a structure. Uses multiple
     * lookup strategies to handle various naming conventions.
     *
     * @param structureName The name of the structure (e.g., "1BVY")
     * @return Optional containing the source file if found
     */
    @Override
    public Optional<File> getRegisteredExtraSource(String structureName) {
        if (structureName == null || structureName.trim().isEmpty()) {
            return Optional.empty();
        }

        log.debug("Looking up source for: " + structureName);

        // === Strategy 1: Direct Structure Name Lookup ===
        // Try exact match first
        File file = extraDataSourceRegistry.get(structureName);
        if (file != null && file.exists()) {
            log.debug("Found source via direct lookup: " + structureName);
            return Optional.of(file);
        }

        // === Strategy 2: Case Variations in Structure Registry ===
        // Try common case variations
        for (String variation : Arrays.asList(
                structureName.toUpperCase(),
                structureName.toLowerCase())) {
            file = extraDataSourceRegistry.get(variation);
            if (file != null && file.exists()) {
                log.debug("Found source via case variation: " + variation);
                return Optional.of(file);
            }
        }

        // === Strategy 3: Comprehensive Filename Registry Lookup ===
        // Generate all possible variations using our comprehensive method
        // We pass structureName as both parameters since we don't know the original filename
        Set<String> variations = generateComprehensiveVariations(structureName, structureName);

        // Also add some quick common patterns that might not be in the comprehensive set
        variations.add(structureName);
        variations.add(PathSanitizer.extractStructureName(structureName));

        for (String variation : variations) {
            file = fileNameSourceRegistry.get(variation);
            if (file != null && file.exists()) {
                log.debug("Found source via filename variation: " + variation);
                return Optional.of(file);
            }
        }

        // === Strategy 4: Manifest-Based Lookup ===
        // Use manifest to find by structure name or by treating input as filename
        if (currentManifest != null) {
            // First try as structure name
            Optional<StructureMapping> mapping
                    = currentManifest.getMappingByStructureName(structureName);

            // If not found, try treating the input as a filename
            if (!mapping.isPresent()) {
                mapping = currentManifest.getMappingByFileName(structureName);
            }

            if (mapping.isPresent()) {
                // Try to find using the original filename from manifest
                String originalFileName = mapping.get().getOriginalFileName();
                file = fileNameSourceRegistry.get(originalFileName);
                if (file != null && file.exists()) {
                    log.debug("Found source via manifest mapping: " + originalFileName);
                    return Optional.of(file);
                }

                // Also try the structure name from manifest
                String mappedStructureName = mapping.get().getStructureName();
                file = extraDataSourceRegistry.get(mappedStructureName);
                if (file != null && file.exists()) {
                    log.debug("Found source via manifest structure name: " + mappedStructureName);
                    return Optional.of(file);
                }
            }
        }

        // === Strategy 5: Pattern Matching (Last Resort) ===
        // Try prefix matching in case of partial names or typos
        String searchPattern = structureName.toLowerCase();

        // First check structure registry
        for (Map.Entry<String, File> entry : extraDataSourceRegistry.entrySet()) {
            String key = entry.getKey().toLowerCase();
            if (key.startsWith(searchPattern) || searchPattern.startsWith(key)) {
                File candidateFile = entry.getValue();
                if (candidateFile.exists()) {
                    log.debug("Found source via structure registry pattern match: " + entry.getKey());
                    return Optional.of(candidateFile);
                }
            }
        }

        // Then check filename registry
        for (Map.Entry<String, File> entry : fileNameSourceRegistry.entrySet()) {
            String key = entry.getKey().toLowerCase();
            // Check both prefix match and if the key contains our search pattern
            if (key.startsWith(searchPattern) || key.contains(searchPattern)) {
                File candidateFile = entry.getValue();
                if (candidateFile.exists()) {
                    log.debug("Found source via filename registry pattern match: " + entry.getKey());
                    return Optional.of(candidateFile);
                }
            }
        }

        // === Strategy 6: Extract and Retry ===
        // If input might be a filename, extract structure name and retry
        String extracted = PathSanitizer.extractStructureName(structureName);
        if (!extracted.equals(structureName)) {
            log.debug("Retrying with extracted structure name: " + extracted);
            return getRegisteredExtraSource(extracted);
        }

        log.debug("No source found for: " + structureName + " after trying all strategies");
        return Optional.empty();
    }

    // ==================== DIAGNOSTICS ====================
    /**
     * Generate diagnostic report for troubleshooting
     */
    public String generateDiagnosticReport() {
        StringBuilder report = new StringBuilder();
        report.append("=== LoaderController Diagnostic Report ===\n");
        report.append("Timestamp: ").append(new Date()).append("\n\n");

        report.append("Structure Registry (").append(extraDataSourceRegistry.size()).append(" entries):\n");
        extraDataSourceRegistry.forEach((k, v)
                -> report.append("  ").append(k).append(" -> ").append(v.getAbsolutePath()).append("\n"));

        report.append("\nFilename Registry (").append(fileNameSourceRegistry.size()).append(" entries):\n");
        fileNameSourceRegistry.forEach((k, v)
                -> report.append("  ").append(k).append(" -> ").append(v.getName()).append("\n"));

        if (currentManifest != null) {
            report.append("\nManifest Mappings (").append(currentManifest.getMappings().size()).append(" entries):\n");
            currentManifest.getMappingsSortedByOrder().forEach(m
                    -> report.append("  [").append(m.getLoadOrder()).append("] ")
                            .append(m.getStructureName()).append(" <- ")
                            .append(m.getOriginalFileName()).append("\n"));
        }

        return report.toString();
    }

    /**
     * Saves the structure mapping manifest and copies PDB files to the extra
     * data directory. This method is called by WorkspaceController during the
     * workspace save process, specifically when saving extra data for workspace
     * listeners.
     *
     * @param loaderExtraDir The directory where LoaderController's extra data
     * should be saved
     * @throws Exception if saving fails
     */
    public void saveExtraManifest(File loaderExtraDir) throws Exception {
        log.info("SaveExtraManifest: Starting manifest and file save to: " + loaderExtraDir.getAbsolutePath());

        if (!loaderExtraDir.exists() && !loaderExtraDir.mkdirs()) {
            throw new IOException("Failed to create LoaderController extra directory: " + loaderExtraDir);
        }

        // Get current structures
        List<Structure> structures = structureController.getStructures();
        if (structures.isEmpty()) {
            log.info("No structures to save in manifest");
            return;
        }

        // Create manifest and process structures
        StructureMappingManifest manifest = new StructureMappingManifest();
        int successCount = 0;

        for (int i = 0; i < structures.size(); i++) {
            try {
                Structure structure = structures.get(i);
                boolean processed = processStructureForManifest(structure, i, manifest, loaderExtraDir);
                if (processed) {
                    successCount++;
                }
            } catch (Exception e) {
                log.error("Failed to process structure at index " + i, e);
                // Continue with other structures
            }
        }

        // Save the manifest file
        saveManifestFile(manifest, loaderExtraDir);

        log.info("SaveExtraManifest completed: " + successCount + "/" + structures.size()
                + " structures processed successfully");
    }

    /**
     * Processes a single structure for manifest creation and file copying.
     *
     * @return true if structure was successfully processed
     */
    private boolean processStructureForManifest(Structure structure, int index,
            StructureMappingManifest manifest,
            File loaderExtraDir) {
        String structureName = structure.getName();
        if (structureName == null || structureName.trim().isEmpty()) {
            log.warn("Skipping structure at index " + index + " - no name");
            return false;
        }

        List<File> sources = structure.getSources();
        if (sources == null || sources.isEmpty()) {
            log.warn("Structure [" + structureName + "] has no source files");
            return false;
        }

        // Get primary source file
        File primarySource = sources.get(0);
        String originalFileName = primarySource.getName();
        String originalPath = primarySource.getAbsolutePath();

        // Clean path if needed
        if (PathSanitizer.containsConcatenatedPath(originalPath)) {
            originalPath = PathSanitizer.extractDominantPath(originalPath);
            primarySource = new File(originalPath);
        }

        // Create structure mapping
        StructureMapping mapping = new StructureMapping(
                structureName,
                originalFileName,
                originalPath,
                index
        );
        manifest.addMapping(mapping);

        // Copy source file to indexed directory
        boolean fileCopied = copySourceFileToIndexedDir(primarySource, originalFileName,
                index, loaderExtraDir);

        if (!fileCopied) {
            log.warn("Could not copy source file for [" + structureName
                    + "], but mapping was added to manifest");
        }

        return true;
    }

    /**
     * Copies a source file to the appropriate indexed directory.
     *
     * @return true if file was successfully copied
     */
    private boolean copySourceFileToIndexedDir(File sourceFile, String fileName,
            int index, File loaderExtraDir) {
        // Create indexed directory
        File indexDir = new File(loaderExtraDir, String.valueOf(index));
        if (!indexDir.exists() && !indexDir.mkdirs()) {
            log.error("Failed to create indexed directory: " + indexDir);
            return false;
        }

        // Copy file if it exists
        if (!sourceFile.exists()) {
            log.warn("Source file does not exist: " + sourceFile.getAbsolutePath());
            return false;
        }

        try {
            File destFile = new File(indexDir, fileName);
            Files.copy(sourceFile.toPath(), destFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
            log.debug("Copied [" + fileName + "] to index directory " + index);
            return true;
        } catch (IOException e) {
            log.error("Failed to copy file [" + fileName + "] to index " + index, e);
            return false;
        }
    }

    /**
     * Saves the manifest file with appropriate error handling and fallback.
     */
    private void saveManifestFile(StructureMappingManifest manifest, File targetDir)
            throws Exception {
        File manifestFile = new File(targetDir, STRUCTURE_MAPPING_MANIFEST);

        // First attempt: Save as JSON
        try {
            ObjectMapper mapper = new ObjectMapper();
            mapper.enable(SerializationFeature.INDENT_OUTPUT);
            //mapper.enable(Feature.INDENT_OUTPUT);
            mapper.writeValue(manifestFile, manifest);
            log.info("Saved structure mapping manifest as JSON with "
                    + manifest.getMappings().size() + " entries");
            return;
        } catch (Exception e) {
            log.warn("Failed to save manifest as JSON, trying Java serialization", e);
        }

        // Fallback: Java serialization
        try (ObjectOutputStream oos = new ObjectOutputStream(
                new FileOutputStream(manifestFile))) {
            oos.writeObject(manifest);
            log.info("Saved manifest using Java serialization with "
                    + manifest.getMappings().size() + " entries");
        } catch (IOException e) {
            log.error("Failed to save manifest using both JSON and Java serialization", e);
            throw new IOException("Could not save structure mapping manifest", e);
        }
    }

    /**
     * Integration point for WorkspaceController. This method should be called
     * from WorkspaceControllerImpl when saving extra data.
     *
     * Example integration in WorkspaceControllerImpl.saveExtra():
     * <pre>
     * for (WorkspaceDataListener listener : dataListeners) {
     *     if (listener instanceof LoaderController) {
     *         LoaderController loader = (LoaderController) listener;
     *         File loaderDir = new File(extraDir, "LoaderController");
     *         loaderDir.mkdirs();
     *         loader.saveExtraManifest(loaderDir);
     *     }
     * }
     * </pre>
     */
    public void saveWorkspaceExtraData(File extraDir) throws Exception {
        File loaderExtraDir = new File(extraDir, "LoaderController");
        saveExtraManifest(loaderExtraDir);
    }

// Alternative method name for backward compatibility if needed
    public void saveStructureMappingManifest(File workspaceExtraDir) throws Exception {
        saveWorkspaceExtraData(workspaceExtraDir);
    }

    // Helper method to generate filename variations
    private Set<String> generateFileNameVariations(String structureName) {
        Set<String> variations = new HashSet<>();

        // Add original
        variations.add(structureName);

        // Add case variations
        variations.add(structureName.toLowerCase());
        variations.add(structureName.toUpperCase());

        // Try common patterns
        variations.add(structureName.toLowerCase() + "_A");
        variations.add(structureName.toLowerCase() + "_a");
        variations.add(structureName.toUpperCase() + "_A");

        // Without extension if present
        int dotIndex = structureName.lastIndexOf('.');
        if (dotIndex > 0) {
            String withoutExt = structureName.substring(0, dotIndex);
            variations.add(withoutExt);
            variations.add(withoutExt.toLowerCase());
            variations.add(withoutExt.toUpperCase());
        }

        return variations;
    }

    @Override
    public void registerExtraSources(Map<String, File> sourceMap) {
        if (sourceMap != null) {
            log.info("Registering " + sourceMap.size() + " source(s) found in EXTRA data.");
            extraDataSourceRegistry.putAll(sourceMap);
            // Log registered sources for debugging
            sourceMap.forEach((name, file) -> log.debug("  Registered EXTRA source: [" + name + "] -> [" + (file != null ? file.getAbsolutePath() : "null") + "]"));
        } else {
            log.warn("registerExtraSources called with null map.");
        }
    }

    /**
     * Called at the start of every workspace load: nothing a previous load registered (its archive copies, the folder
     * of its extra data, its manifest, the path engine's resolved paths) may answer for this workspace's structures.
     */
    @Override
    public void clearRegistry() {
        log.info("Clearing LoaderController's extra data source registry, the last extra data folder, the manifest"
                + " entries and the path engine's cache.");
        extraDataSourceRegistry.clear();
        fileNameSourceRegistry.clear();
        lastExtraDataDirectory = null;
        loadedStructureMappings.clear();
        PathResolutionEngine.getInstance().clearAllCaches();
    }

    public LoaderController() {
        Console console = Lookup.getDefault().lookup(Console.class);

        // load command is registered
        console.addCommand(new LoadCommand());
        console.addCommand(new FetchCommand());
        console.addCommand(new FetchCommand("download"));
        //console.addCommand(new ImportTunnelsCommand());

        configuration = Lookup.getDefault().lookup(Configuration.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        structureColorController = Lookup.getDefault().lookup(StructureColorController.class);

        structureController.addStructureListener(this);

        this.pathResolver = (CrossPlatformPathResolver) PathResolverFactory.getInstance();
    }

    public Promise<List<Structure>> loadStructureFromPDB(File file) {
        return loadStructure(file, StructureFileFormat.PDB);
    }

    private List<Structure> loadStructureSync(File file, StructureFileFormat format) throws StructureLoaderException {
        try {
            return loadStructure(file, format).get();
        } catch (InterruptedException | ExecutionException ex) {
            throw new StructureLoaderException("Structure loading failed", ex);
        }
    }

    public Promise<List<Structure>> loadStructure(File file) throws UnknownStructureFormatException {
        StructureFileFormat format = determineFileFormat(file);
        return loadStructure(file, format);
    }

    public Promise<List<Structure>> loadStructure(File file, StructureFileFormat format) {
        StructureLoader loader = createStructureLoader(format);

        ProgressHandle ph = ProgressHandleFactory.createHandle("", loader::cancel);

        CompletableFuture<List<Structure>> loaded = new CompletableFuture<>();

        loader.addStructureLoaderListener(new StructureLoaderListener() {
            @Override
            public void structureLoaded(StructureLoaderEvent e) {
                // complete loaded future
                loaded.complete(e.getStructures());
            }

            @Override
            public void structureLoadingFailed(StructureLoaderEvent e) {
                ph.finish();
                // complete loaded future exceptionally
                loaded.completeExceptionally(e.getCause());
                // handle failure
                String message = null;
                Throwable cause = e.getCause();
                if (cause instanceof InterruptedException) {
                    // cancelled
                    return;
                } else if (cause instanceof Exception) {
                    if (cause instanceof StructureLoaderException || cause instanceof IOException) {
                        message = String.format("Loading of structure file %s failed.\n"
                                + "Could not open specified file",
                                e.getTopology().getPath());
                    }
                }
                if (message == null) {
                    message = String.format("Loading of structure file %s failed.\nSee application log for more details",
                            e.getTopology().getPath());
                }
                log.error(message, cause);
                LoaderTasks.showErrorDialog(message);
            }
        });

        // files are loaded
        ph.setDisplayName("Loading structure file " + file.getName() + "...");
        ph.start();

        loader.loadStructure(file);

        return Promises.from(loaded)
                .whenComplete((structures, ex) -> {
                    if (structures != null) {
                        addStructuresAsync(structures, ph);
                    }
                });
    }

    private DynamicsResult loadDynamicsSync(File topology, File[] trajectoryFiles, StructureFileFormat format, int snapshotLimit)
            throws StructureLoaderException {
        try {
            return loadDynamics(topology, trajectoryFiles, format, snapshotLimit).get();
        } catch (InterruptedException | ExecutionException ex) {
            throw new StructureLoaderException("Structure loading failed", ex);
        }
    }

    public Promise<DynamicsResult> loadDynamicsFromPDB(File file) {
        return loadDynamics(file, null, StructureFileFormat.PDB, NO_SNAPSHOT_LIMIT);
    }

    // TODO currently, only PDB is supported, uncomment when needed
//    public Future<DynamicsResult> loadDynamics(File file, StructureFileFormat format) {
//        return loadDynamics(file, format, NO_SNAPSHOT_LIMIT);
//    }
    // TODO currently, only PDB is supported, uncomment when needed
//    public Future<DynamicsResult> loadDynamics(File file, StructureFileFormat format, int snapshotLimit) {
//        return loadDynamics(file, null, format, snapshotLimit);
//    }
    public Promise<DynamicsResult> loadDynamics(File topology, File[] trajectoryFiles, StructureFileFormat format) {
        return loadDynamics(topology, trajectoryFiles, format, NO_SNAPSHOT_LIMIT);
    }

    public Promise<DynamicsResult> loadDynamics(File topology, File[] trajectoryFiles, StructureFileFormat format, int snapshotLimit) {
        DynamicsLoader loader = createDynamicsLoader(format);

        notLoadedDynamicsFormats.put(topology, format);
        notLoadedDynamicsLoaders.put(topology, loader);

        ProgressHandle ph = ProgressHandleFactory.createHandle("", loader::cancel);

        CompletableFuture<Structure> loaded = new CompletableFuture<>();

        loader.addStructureLoaderListener(new StructureLoaderListener() {
            @Override
            public void structureLoaded(StructureLoaderEvent e) {
                // complete loaded future
                loaded.complete(e.getStructure());
                // notify user about possible trimmed atoms
                EventQueue.invokeLater(() -> {
                    if (LoaderOptionsPanelController.getNotifyMissingCoordinates()) {
                        if (e.getTrimmedAtoms() > 0 && e.getTrajectoryFiles().length > 0) {
                            String message = String.format(
                                    "<html>Atoms (%d) were trimmed from %s.<br>These atoms were not present in %s.",
                                    e.getTrimmedAtoms(), e.getTopology().getName(), e.getTrajectoryFiles()[0].getName());
                            TrimmedAtomsNotificationDialog dialog = new TrimmedAtomsNotificationDialog(message);
                            dialog.setVisible(true);
                            // remember notification status
                            LoaderOptionsPanelController.setNotifyMissingCoordinates(!dialog.isDoNotShowAgain());
                        }
                    }
                });
            }

            @Override
            public void structureLoadingFailed(StructureLoaderEvent e) {
                ph.finish();
                // complete loaded future exceptionally
                loaded.completeExceptionally(e.getCause());
                // handle failure
                String message = null;
                Throwable cause = e.getCause();
                if (cause instanceof Exception) {
                    Exception ex = (Exception) cause;
                    if (cause instanceof InterruptedException) {
                        // cancelled
                        return;
                    } else if (cause instanceof StructureLoaderException || cause instanceof IOException) {
                        message = String.format("Loading of structure file %s failed.\n"
                                + "Could not open specified file or the file is not a valid %s file!",
                                e.getTopology().getPath(), format.getName());
                    } else if (ex instanceof StructureInconsistenceException) {
                        // structure is inconsistent
                        message = String.format("Loading of structure file %s failed.\n%s",
                                e.getTopology().getPath(), StringUtils.defaultIfBlank(ex.getMessage(), ""));
                    }
                }
                if (message == null) {
                    message = String.format("Loading of structure file %s failed.\nSee application log for more details",
                            e.getTopology().getPath());
                }
                log.error(message, cause);
                LoaderTasks.showErrorDialog(message);
            }
        });

        // files are loaded
        ph.setDisplayName("Loading structure file " + topology.getName() + "...");
        ph.start();

        Future<DynamicsResult> result;
        if (trajectoryFiles != null && trajectoryFiles.length > 0) {
            result = loader.loadDynamics(topology, trajectoryFiles, snapshotLimit);
        } else {
            result = loader.loadDynamics(topology, snapshotLimit);
        }

        return Promises.from(loaded)
                .thenApply(structure -> {
                    try {
                        DynamicsResult dr = result.get();
                        addStructuresAsync(Collections.singletonList(dr.getStructure()), ph);
                        return dr;
                    } catch (InterruptedException | ExecutionException ex) {
                        // loaded completed normally, i.e., no cancellation nor error
                        throw new CompletionException(ex);
                    }
                });
    }

    private void addStructuresAsync(List<Structure> structures, ProgressHandle ph) {
        // loaded structures from the file are added to the controller
        for (Structure s : structures) {
            if (Thread.interrupted()) {
                // cancelled
                break;
            }
            try {
                // start structure addition on EDT, but wait in worker thread
                MutableObject<Promise<?>> added = new MutableObject<>();
                EventQueue.invokeAndWait(() -> {
                    Promise<?> f = structureController.addStructures(Collections.singletonList(s), ph);
                    added.setValue(f);
                });
                // wait structure addition
                added.getValue().get();
                // wait (let user interact) before next structure is added
                Thread.sleep(100);
            } catch (InterruptedException ex) {
                // cancelled
                break;
            } catch (ExecutionException | InvocationTargetException ex) {
                // unexpected, log only
                log.error("Adding structure(s) failed", ex.getCause());
            }
        }
        ph.finish();
    }

    private StructureFileFormat determineFileFormat(File file) throws UnknownStructureFormatException {
        StructureFileFormat format;

        if (new PDBStructureFileFilter().accept(file)) {
            if (PDBStructureLoader3DM.is3DMFormat(file)) {
                format = StructureFileFormat.PDB3DM;
            } else if (PQRReader.isPQRFileFormat(file)) {
                format = StructureFileFormat.PQR;
            } else {
                format = StructureFileFormat.PDB;
            }
        } else if (new PQRStructureFileFilter().accept(file)) {
            format = StructureFileFormat.PQR;
        } else if (new MOLStructureFileFilter().accept(file)) {
            format = StructureFileFormat.MOL;
        } else if (new MOL2StructureFileFilter().accept(file)) {
            format = StructureFileFormat.MOL2;
        } else if (new PDBXStructureFileFilter().accept(file)) {
            format = StructureFileFormat.PDBX;
        } else if (new MMCIFStructureFileFilter().accept(file)) {
            format = StructureFileFormat.MMCIF;
        } else if (new SDFStructureFileFilter().accept(file)) {
            format = StructureFileFormat.SDF;
        } else {
            throw new UnknownStructureFormatException("uknown structure file format " + file);
        }

        return format;
    }

    private StructureLoader createStructureLoader(StructureFileFormat format) {
        switch (format) {
            case PDB:
                return new PDBStructureLoader();
            case PDBX:
                return new PDBXStructureLoader();
            case PDB3DM:
                return new PDBStructureLoader3DM();
            case PQR:
                return new PQRStructureLoader();
            case MOL:
                return new MOLStructureLoader();
            case MOL2:
                return new MOL2StructureLoader();
            case SDF:
                return new SDFStructureLoader();
            case MMCIF:
                return new MMCIFStructureLoader();
            default:
                throw new IllegalArgumentException("unknown structure file format " + format);
        }
    }

    private DynamicsLoader createDynamicsLoader(StructureFileFormat format) {
        switch (format) {
            case PDB:
                return new PDBStructureLoader();
            case AMBER:
                return new AmberStructureLoader();
            case GROMACS:
                return new GromacsStructureLoader();
            case CHARMM:
                return new CHARMMStructureLoader();
            default:
                throw new IllegalArgumentException("unknown structure file format " + format);
        }
    }

    /*
     * Structure downloading
     */
    public Promise<Structure> downloadStructure(String structureId, boolean obsolete, boolean load, File dir) {
        // assemble download chain
        DependentPromise<StructureFile> download
                = // try to download PDB
                downloadStructurePDB(structureId, obsolete, dir)
                        .handleAsync((sf, t) -> {
                            if (t != null) {
                                Throwable cause = t.getCause();
                                if (cause != null && cause instanceof StructureIdException) {
                                    // PDB not found, try to download MMCIF, see 5VYC
                                    return downloadStructureCIF(structureId, dir);
                                } else {
                                    // other error, return failed
                                    return Promises.<StructureFile>failure(cause);
                                }
                            } else {
                                return Promises.success(sf);
                            }
                        }, rp, true)
                        .thenComposeAsync(s -> s, rp, true);

        // assemble load chain
        Promise<Structure> downloadThenLoad;
        if (load) {
            downloadThenLoad = download.thenApplyAsync(
                    CompletionUtils.wrapThrowableFunction(sf -> {
                        // TODO replace loadStructureSync with async
                        return loadStructureSync(sf.file, sf.format).get(0);
                    }), rp, true);
        } else {
            downloadThenLoad = download.thenApply(sf -> null, true);
        }

        return downloadThenLoad;
    }

    private static class StructureFile {

        File file;
        StructureFileFormat format;

        public StructureFile(File file, StructureFileFormat format) {
            this.file = file;
            this.format = format;
        }

    }

    private DependentPromise<StructureFile> downloadStructurePDB(String structureId, boolean obsolete, File dir) {
        return downloadStructure(structureId, obsolete, new File(dir, structureId + ".pdb"), StructureFileFormat.PDB);
    }

    private DependentPromise<StructureFile> downloadStructureCIF(String structureId, File dir) {
        return downloadStructure(structureId, false, new File(dir, structureId + ".cif"), StructureFileFormat.MMCIF);
    }

    private DependentPromise<StructureFile> downloadStructure(String structureId, boolean obsolete, File file, StructureFileFormat format) {
        // start structure download
        return newStructureDownloader(format, obsolete)
                .downloadStructure(structureId, file)
                .dependent() // enable recursive cancellation
                .thenApplyAsync(f -> new StructureFile(f, format), rp, true);
    }

    private StructureDownloader newStructureDownloader(StructureFileFormat format, boolean obsolete) {
        switch (format) {
            case PDB:
                return new PDBStructureDownloader(obsolete);
            case MMCIF:
                return new MMCIFStructureDownloader();
            default:
                throw new IllegalArgumentException("unknown structure file format " + format);
        }
    }

    /*
     * Other implementation and utility methods
     */
    @Override
    public void structureAdded(StructureEvent e) {
        // reference dynamics loaders by structures they loaded
        Structure structure = e.getStructure();
        DynamicsLoader loader = notLoadedDynamicsLoaders.remove(structure.getTopologySource());
        if (loader != null) {
            StructureFileFormat format = notLoadedDynamicsFormats.get(structure.getTopologySource());
            dynamicsFormats.put(structure, format);
            dynamicsLoaders.put(structure, loader);
        }
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // remove format if stored
        dynamicsFormats.remove(e.getStructure());
        // free resources used by dynamics loaders
        DynamicsLoader loader = dynamicsLoaders.remove(e.getStructure());
        if (loader != null) {
            try {
                loader.close();
            } catch (Exception ex) {
                log.error("Closing loader failed: " + ex.getMessage());
            }
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        Map<StorableStructure, StructureFileFormat> storables = new HashMap<>();

        for (Structure structure : structureController.getStructures()) {
            StorableStructure storable = new StorableStructure();

            // AMBER, GROMACS, CHARMM
            if (structure.getTopologySource() != null) {
                storable.topologyFile = structure.getTopologySource();
                storable.sources = LoaderUtils.getTrajectoryFiles(structure.getSources());
            } else { // PDB files
                storable.sources = structure.getSources();
            }

            // structures that were created from selection for example
            if (structure.isInternallyModified() && structure.getSources().isEmpty()) {
                String caverDir = (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
                File file = FileUtilities.getSafeFile(caverDir, structure.getName() + ".pdb");

                PDBStructureExporter exporter = new PDBStructureExporter();
                exporter.exportStructure(structure, file);

                storable.sources = new ArrayList<>();
                storable.sources.add(file);
            }

            storable.name = structure.getName();
            storable.curFrame = structure.getCurrentFrame();
            storable.active = structureController.isActive(structure);

            // add storable structure into save context
            context.addStorable(structure, storable);

            storables.put(storable, dynamicsFormats.get(structure));
        }

        return storables;
    }

// This integrates path resolution fixes while maintaining ALL existing functionality
    @Override
    @SuppressWarnings("unchecked")
    public void load(Object data, LoadContext context) throws Exception {
        log.info("LoaderController.load: Starting structure loading from workspace.");

        // Clear any previous signals
        clearLoadingSignals();

        Map<StorableStructure, StructureFileFormat> storables;
        String mapTypeInfo;

        // --- Initialize Path Resolution Engine ---
        PathResolutionEngine pathEngine = PathResolutionEngine.getInstance();

        // --- Determine Map Type and Log (UNCHANGED) ---
        if (data instanceof List<?>) {
            List<StorableStructure> woFormats = (List<StorableStructure>) data;
            storables = new HashMap<>();
            for (StorableStructure storable : woFormats) {
                storables.put(storable, null);
            }
            mapTypeInfo = "List (converted to HashMap)";
            log.warn("LoaderController.load: Received legacy List data...");
        } else if (data instanceof Map<?, ?>) {
            try {
                storables = (Map<StorableStructure, StructureFileFormat>) data;
                mapTypeInfo = data.getClass().getName();
                log.info("LoaderController.load: Received StorableStructure map of type: " + mapTypeInfo);
                if (!(data instanceof LinkedHashMap)) {
                    log.warn("... Iteration order NOT guaranteed by map type.");
                } else {
                    log.info("... Iteration order SHOULD BE preserved by map type.");
                }
            } catch (ClassCastException e) {
                log.error("LoaderController.load: Failed to cast received data to Map<StorableStructure, StructureFileFormat>", e);
                throw e;
            }
        } else {
            log.error("LoaderController.load: Received unexpected data type: " + (data != null ? data.getClass().getName() : "null"));
            throw new IllegalArgumentException("Invalid data type received in LoaderController.load");
        }

        // --- Clear existing structures (UNCHANGED) ---
        EventQueueUtils.invokeAndWait(() -> {
            log.info("LoaderController.load: Clearing existing structures (EDT).");
            if (structureController != null) {
                structureController.clearStructures();
                // REMOVED: structureController.resetStructureIdCounter();
                // IDs should remain globally unique across workspace loads
                // to prevent equality collisions with stale async references
            } else {
                log.error("LoaderController.load: structureController is null, cannot clear structures!");
            }
        });

        // --- Placeholder Handling (UNCHANGED) ---
        log.info("LoaderController.load: Processing potential trajectory placeholders...");
        Set<StorableStructure> processedPlaceholders = new HashSet<>();
        Set<StorableStructure> originalKeys = new HashSet<>(storables.keySet());

        for (StorableStructure ss_placeholder : originalKeys) {
            if (handleTrajectoryPlaceholders(ss_placeholder, ss_placeholder.sources, context)) {
                log.info("LoaderController.load: Structure [" + ss_placeholder.name + "] handled by placeholder logic.");
                processedPlaceholders.add(ss_placeholder);
            }
        }
        storables.keySet().removeAll(processedPlaceholders);
        log.info("LoaderController.load: Finished placeholder processing. " + processedPlaceholders.size() + " handled. " + storables.size() + " remaining for main loop.");

        // --- Main Loading Loop (ENHANCED) ---
        List<Structure> structuresToActivate = new ArrayList<>();
        AtomicInteger iterationCounter = new AtomicInteger(0);
        Set<StorableStructure> keysToProcess = new LinkedHashSet<>(storables.keySet());

        log.info("LoaderController.load: Starting main loop over " + keysToProcess.size() + " remaining StorableStructure keys.");

        for (StorableStructure ss : keysToProcess) {
            int currentIteration = iterationCounter.incrementAndGet();
            String structureName = ss.name;
            if (structureName == null || structureName.trim().isEmpty()) {
                log.error("LoaderController.load: Iteration #" + currentIteration + ": Skipping StorableStructure with null or empty name. HashCode=" + System.identityHashCode(ss));
                continue;
            }
            log.info("LoaderController.load: Iteration #" + currentIteration + ". Processing StorableStructure: name=[" + structureName + "]");

            File topologyFileToLoad = null;
            String fileTypeAttempted = "pdb";
            // the registry holds this workspace's own copies only (cleared at the start of every load)
            boolean fromOwnCopy = false;

            // --- ENHANCED: Find Topology File with Multiple Strategies ---
            // Priority 1: Check Extra Data Registry (with enhanced lookup)
            topologyFileToLoad = findInExtraDataRegistry(structureName, ss);

            if (topologyFileToLoad != null) {
                fromOwnCopy = true;
                log.info("LoaderController.load: Iteration #" + currentIteration + ": Using DEFINITIVE source file for [" + structureName + "] from EXTRA data registry: [" + topologyFileToLoad.getAbsolutePath() + "]");
            } else {
                // Priority 2: Use Path Resolution Engine
                log.info("LoaderController.load: Iteration #" + currentIteration + ": No source found in EXTRA data registry for [" + structureName + "]. Trying path resolution.");

                if (ss.sources != null && !ss.sources.isEmpty() && ss.sources.get(0) != null) {
                    File firstSource = ss.sources.get(0);
                    String sourcePath = firstSource.getAbsolutePath();

                    // Clean concatenated paths
                    if (PathSanitizer.containsConcatenatedPath(sourcePath)) {
                        log.warn("LoaderController.load: Iteration #" + currentIteration + ": Detected concatenated path: [" + sourcePath + "]");
                        sourcePath = PathSanitizer.extractDominantPath(sourcePath);
                        log.info("LoaderController.load: Iteration #" + currentIteration + ": Fixed concatenated path to: [" + sourcePath + "]");
                    }

                    // Try path resolution engine
                    Path resolved = pathEngine.resolveStructurePath(
                            structureName,
                            sourcePath,
                            getExtraDataDirectory() // Use actual extra data path if available
                    );

                    if (resolved != null && Files.exists(resolved)) {
                        topologyFileToLoad = resolved.toFile();
                        log.info("LoaderController.load: Iteration #" + currentIteration + ": Path resolution engine found file: " + topologyFileToLoad.getAbsolutePath());
                    } else {
                        // Fallback: Check if original path exists (for same-machine scenarios)
                        firstSource = new File(sourcePath);
                        if (firstSource.exists()) {
                            topologyFileToLoad = firstSource;
                            log.info("LoaderController.load: Iteration #" + currentIteration + ": Using original source path: " + topologyFileToLoad.getAbsolutePath());
                        } else {
                            // Last resort: Try registry again with various name patterns
                            topologyFileToLoad = tryAlternativeRegistryLookup(structureName, firstSource.getName());

                            if (topologyFileToLoad != null) {
                                fromOwnCopy = true;
                                log.info("LoaderController.load: Iteration #" + currentIteration + ": Found in registry using alternative lookup: " + topologyFileToLoad.getAbsolutePath());
                            } else {
                                log.error("LoaderController.load: Iteration #" + currentIteration + ": All automated resolution attempts failed for [" + structureName + "]");
                            }
                        }
                    }
                }
            }

            // The record saved with the workspace, when it has one: a file found anywhere but in the workspace's own
            // copy must match it, or it is not loaded and the user is asked
            StructureRecord savedRecord = StructureRecord.of(loadedStructureMappings.get(structureName));
            String refusal = null;
            if (topologyFileToLoad != null && !fromOwnCopy && savedRecord != null) {
                String difference = differenceFromRecord(topologyFileToLoad, savedRecord);
                if (difference != null) {
                    refusal = "The file found at " + topologyFileToLoad.getAbsolutePath()
                            + " differs from the one saved with the workspace: " + difference + ".";
                    log.warn("LoaderController.load: Iteration #" + currentIteration + ": Not loading [" + structureName + "]: " + refusal);
                    topologyFileToLoad = null;
                }
            }

            // --- Priority 3: Prompt User if Still Not Found ---
            if (topologyFileToLoad == null) {
                log.warn("LoaderController.load: Iteration #" + currentIteration + ": Automated checks failed to find topology file for [" + structureName + "]. Prompting user.");

                // the stored file's own name and the folder it was saved from; the picker opens in the workspace's folder
                File storedFile = storedFileOf(ss);
                File workspaceFile = context == null ? null : context.getObject(WorkspaceController.class, File.class);
                File pickerFolder = workspaceFile == null ? null : workspaceFile.getParentFile();

                while (topologyFileToLoad == null) {
                    Optional<File> userProvidedFile = showMissingSourceDialogOnEDT(structureName, storedFile, refusal, pickerFolder);
                    if (!userProvidedFile.isPresent()) {
                        break;
                    }
                    File picked = userProvidedFile.get();
                    String difference = savedRecord == null ? null : differenceFromRecord(picked, savedRecord);
                    if (difference == null) {
                        topologyFileToLoad = picked;
                        log.info("LoaderController.load: Iteration #" + currentIteration + ": Using user-provided file for [" + structureName + "]: " + topologyFileToLoad.getAbsolutePath());
                    } else {
                        refusal = "The file picked, " + picked.getAbsolutePath()
                                + ", differs from the one saved with the workspace: " + difference + ".";
                        log.warn("LoaderController.load: Iteration #" + currentIteration + ": Not loading [" + structureName + "]: " + refusal);
                    }
                }
                if (topologyFileToLoad == null) {
                    log.error("LoaderController.load: Iteration #" + currentIteration + ": User cancelled or failed to provide missing topology file for [" + structureName + "]. Skipping this structure.");
                    log.warn("LoaderController.load: The workspace opens without structure [" + structureName + "]: its file "
                            + storedFile.getName() + ", saved from " + storedFile.getParent() + ", was not given.");
                    // named in the workspace's status and log at the load's end
                    List<String> notRestored = context == null ? null : context.getObject(ExtraDataSourceRegistry.class, List.class);
                    if (notRestored != null) {
                        notRestored.add(structureName);
                    }
                    continue;
                }
            }

            // --- Structure Loading (UNCHANGED) ---
            List<Structure> structuresLoadedInThisIteration = Collections.emptyList();
            log.info("LoaderController.load: Iteration #" + currentIteration + ": Attempting to load structure [" + structureName + "] from definitive file: " + topologyFileToLoad.getAbsolutePath());
            try {
                StructureFileFormat actualFormat = determineFileFormat(topologyFileToLoad);
                log.info("LoaderController.load: Iteration #" + currentIteration + ": Format of loaded file determined as " + actualFormat + ". Calling appropriate load method.");

                StructureFileFormat originalFormatHint = storables.get(ss);
                boolean isDynamic = (originalFormatHint == StructureFileFormat.AMBER
                        || originalFormatHint == StructureFileFormat.GROMACS
                        || originalFormatHint == StructureFileFormat.CHARMM
                        || (originalFormatHint == StructureFileFormat.PDB && ss.topologyFile == null && ss.sources != null && ss.sources.size() > 1));

                if (isDynamic) {
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Detected DYNAMIC structure type for [" + structureName + "].");
                    // Dynamic loading logic
                    log.error("LoaderController.load: Iteration #" + currentIteration + ": DYNAMIC loading from workspace is NOT YET FULLY IMPLEMENTED. Loading topology only as fallback.");
                    structuresLoadedInThisIteration = loadStructureSync(topologyFileToLoad, actualFormat);
                } else {
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Detected STATIC structure type for [" + structureName + "].");
                    structuresLoadedInThisIteration = loadStructureSync(topologyFileToLoad, actualFormat);
                }
                log.info("LoaderController.load: Iteration #" + currentIteration + ": Loading method returned " + structuresLoadedInThisIteration.size() + " structure(s).");

            } catch (Exception loadEx) {
                log.error("LoaderController.load: Iteration #" + currentIteration + ": Exception during structure loading for [" + structureName + "]", loadEx);
                structuresLoadedInThisIteration = Collections.emptyList();
            }

            // --- Process Loaded Structure(s) (UNCHANGED) ---
            if (structuresLoadedInThisIteration.isEmpty()) {
                log.warn("LoaderController.load: Iteration #" + currentIteration + ": No structure objects were loaded for [" + structureName + "].");
            } else {
                for (Structure s : structuresLoadedInThisIteration) {
                    if (s == null) {
                        log.error("LoaderController.load: Iteration #" + currentIteration + ": Null Structure returned by loader for [" + structureName + "]");
                        continue;
                    }

                    String originalNameFromLoad = s.getName();
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Processing loaded Structure: initialName=[" + originalNameFromLoad + "], hashCode=" + System.identityHashCode(s));
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Corresponding StorableStructure: name=[" + structureName + "], hashCode=" + System.identityHashCode(ss));

                    if (originalNameFromLoad != null && !originalNameFromLoad.equalsIgnoreCase(structureName)) {
                        log.warn("!!!! LOADER/STORED NAME MISMATCH (Iteration #" + currentIteration + ") !!!!");
                        log.warn("     Loaded Structure initial name: [" + originalNameFromLoad + "]");
                        log.warn("     StorableStructure name expected: [" + structureName + "]");
                        log.warn("     Will proceed with renaming to stored name [" + structureName + "].");
                    }

                    s.setCurrentFrame(ss.curFrame);

                    if (ss.active) {
                        log.info("LoaderController.load: Iteration #" + currentIteration + ": Marking Structure [" + (originalNameFromLoad != null ? originalNameFromLoad : "unnamed") + "] for activation as [" + structureName + "].");
                        structuresToActivate.add(s);
                    }

                    final String nameToAssign = structureName;
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Preparing to rename Structure [hashCode=" + System.identityHashCode(s) + "] to DEFINITIVE Stored Name [" + nameToAssign + "] on EDT.");
                    EventQueueUtils.invokeAndWait(() -> {
                        if (structureController == null) {
                            log.error("rename structure EDT: structureController is null!");
                            return;
                        }
                        log.debug("LoaderController.load: Iteration #" + currentIteration + ": Executing renameStructure(..., \"" + nameToAssign + "\") on EDT.");
                        boolean renameSuccess = structureController.renameStructure(s, nameToAssign);
                        if (!renameSuccess) {
                            log.error("LoaderController.load: Iteration #" + currentIteration + ": renameStructure call failed. A structure named [" + nameToAssign + "] likely already exists!");
                        } else {
                            log.debug("LoaderController.load: Iteration #" + currentIteration + ": renameStructure call successful.");
                        }
                    });

                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Adding to LoadContext: Storable [" + nameToAssign + "] (hashCode=" + System.identityHashCode(ss) + ") -> Structure [" + s.getName() + "] (hashCode=" + System.identityHashCode(s) + ")");
                    context.addObject(ss, s);

                    // Ensure structure is fully initialized before signaling
                    final Structure finalStructure = s;
                    final String finalName = nameToAssign;

//                  Give structure controller time to fully index the structure
                    SwingUtilities.invokeLater(() -> {
                        // Small delay to ensure all internal indexing is complete
                        Timer timer = new Timer(100, e -> {
                            CompletableFuture<Structure> signal = structureLoadCompletionSignals.get(finalName);
                            if (signal != null) {
                                signal.complete(finalStructure);
                                log.info("Signaled structure loading completion for: " + finalName);
                            }
                        });
                        timer.setRepeats(false);
                        timer.start();
                    });
                }
            }
        }

        log.info("LoaderController.load: Finished loop over StorableStructure keys.");

        // --- Final Activation (UNCHANGED) ---
        EventQueueUtils.invokeAndWait(() -> {
            log.info("LoaderController.load: Activating " + structuresToActivate.size() + " structure(s) on EDT.");
            List<Structure> allLoadedActive = new ArrayList<>();
            if (structureController != null) {
                for (Structure s : structureController.getStructures()) {
                    StorableStructure correspondingStorable = findStorableByName(originalKeys, s.getName());
                    if (correspondingStorable != null && correspondingStorable.active) {
                        allLoadedActive.add(s);
                        log.debug("... Activating structure [" + s.getName() + "] ...");
                    }
                }
                structureController.clearActiveStructures();
                if (!allLoadedActive.isEmpty()) {
                    structureController.addActiveStructures(allLoadedActive);
                }
            }
            log.info("LoaderController.load: Structure activation complete.");
        });

        log.info("LoaderController.load: Structure loading from workspace finished.");
    }

// ===== NEW HELPER METHODS FOR ENHANCED PATH RESOLUTION =====
    /**
     * Enhanced registry lookup with multiple strategies
     */
    private File findInExtraDataRegistry(String structureName, StorableStructure ss) {
        // Direct lookup
        File file = extraDataSourceRegistry.get(structureName);
        if (file != null && file.exists()) {
            return file;
        }

        // Try case variations
        String[] variations = {
            structureName.toUpperCase(),
            structureName.toLowerCase(),
            ss.name,
            ss.name.toUpperCase(),
            ss.name.toLowerCase()
        };

        for (String variation : variations) {
            file = extraDataSourceRegistry.get(variation);
            if (file != null && file.exists()) {
                log.debug("Found in registry using variation: " + variation);
                return file;
            }
        }

        // Try by original filename if available
        if (ss.sources != null && !ss.sources.isEmpty()) {
            String originalFileName = ss.sources.get(0).getName();
            file = fileNameSourceRegistry.get(originalFileName);
            if (file != null && file.exists()) {
                log.debug("Found in registry using original filename: " + originalFileName);
                return file;
            }

            // Try without extension
            int dotIndex = originalFileName.lastIndexOf('.');
            if (dotIndex > 0) {
                String baseName = originalFileName.substring(0, dotIndex);
                file = fileNameSourceRegistry.get(baseName);
                if (file != null && file.exists()) {
                    log.debug("Found in registry using base filename: " + baseName);
                    return file;
                }
            }
        }

        return null;
    }

    /**
     * Try alternative registry lookup patterns
     */
    private File tryAlternativeRegistryLookup(String structureName, String originalFileName) {
        // Generate comprehensive variations
        Set<String> lookupKeys = generateComprehensiveVariations(structureName, originalFileName);

        for (String key : lookupKeys) {
            File file = extraDataSourceRegistry.get(key);
            if (file == null) {
                file = fileNameSourceRegistry.get(key);
            }

            if (file != null && file.exists()) {
                log.debug("Alternative lookup succeeded with key: " + key);
                return file;
            }
        }

        return null;
    }

    /**
     * Get the extra data directory if available
     */
    private Path getExtraDataDirectory() {
        // This should be set during loadExtraData
        // You might need to add a field to store this
        if (lastExtraDataDirectory != null) {
            return lastExtraDataDirectory.toPath();
        }

        // No extra data, no folder: the system temp folder holds other programs' and other workspaces' files
        return null;
    }

    /**
     * Derive structure name from filename
     */
    private String deriveStructureName(String filename) {
        if (filename == null) {
            return "UNKNOWN";
        }

        // Remove extension
        int dotIndex = filename.lastIndexOf('.');
        String baseName = dotIndex > 0 ? filename.substring(0, dotIndex) : filename;

        // Convert to uppercase and remove common suffixes
        baseName = baseName.toUpperCase();

        // Remove chain identifiers (e.g., _A, _B)
        if (baseName.matches(".*_[A-Z]$")) {
            baseName = baseName.substring(0, baseName.length() - 2);
        }

        return baseName;
    }

    /**
     * Alternative lookup method that searches by filename only. Useful when
     * structure names don't match but filenames do.
     */
    private Optional<File> getRegisteredExtraSourceByFileName(String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            return Optional.empty();
        }

        // Search in filename registry
        File file = fileNameSourceRegistry.get(fileName);
        if (file != null && file.exists()) {
            return Optional.of(file);
        }

        // Try without extension
        String nameWithoutExt = fileName;
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex > 0) {
            nameWithoutExt = fileName.substring(0, dotIndex);
            file = fileNameSourceRegistry.get(nameWithoutExt);
            if (file != null && file.exists()) {
                return Optional.of(file);
            }
        }

        // Try lowercase variations
        file = fileNameSourceRegistry.get(fileName.toLowerCase());
        if (file == null) {
            file = fileNameSourceRegistry.get(nameWithoutExt.toLowerCase());
        }

        if (file != null && file.exists()) {
            return Optional.of(file);
        }

        return Optional.empty();
    }

    // Helper needed for activation logic
    private StorableStructure findStorableByName(Set<StorableStructure> storables, String name) {
        if (name == null) {
            return null;
        }
        for (StorableStructure ss : storables) {
            if (name.equals(ss.name)) {
                return ss;
            }
        }
        return null;
    }

    /**
     * Displays a dialog prompting the user to locate missing source files. MUST
     * be called carefully, usually after automated checks fail.
     *
     * @param structureName The name of the structure whose file is missing.
     * @param missingFiles A Set containing File objects representing the
     * expected (but missing) files. These File objects might just contain the
     * expected name and potentially a guessed parent path.
     * @return An Optional containing the File selected by the user if they
     * clicked OK and selected a file, otherwise Optional.empty().
     */
    private Optional<File> showMissingSourceDialogOnEDT(String structureName, Set<File> missingFiles) {
        log.warn("Attempting to show missing file dialog for structure [" + structureName + "], missing: " + missingFiles);
        if (missingFiles == null || missingFiles.isEmpty()) {
            log.error("showMissingSourceDialogOnEDT called with no missing files specified for " + structureName);
            return Optional.empty();
        }

        AtomicReference<File[]> selectedFilesRef = new AtomicReference<>();

        try {
            EventQueueUtils.invokeAndWait(() -> {
                log.debug("Creating WorkspaceFileNotFoundDialog on EDT for [" + structureName + "]");
                WorkspaceFileNotFoundDialog dlg = new WorkspaceFileNotFoundDialog(structureName, missingFiles);
                dlg.setVisible(true);
                if (dlg.getReturnStatus() == AbstractDialog.RET_OK) {
                    log.debug("User clicked OK in dialog.");
                    selectedFilesRef.set(dlg.getFiles());
                } else {
                    log.info("User cancelled missing file dialog for [" + structureName + "]");
                    selectedFilesRef.set(null); // Explicitly set null on cancel
                }
            });

            File[] selectedFiles = selectedFilesRef.get();
            if (selectedFiles != null && selectedFiles.length > 0) {
                // Assuming the dialog is configured to return only one file in this context
                if (selectedFiles.length > 1) {
                    log.warn("User selected multiple files (" + selectedFiles.length + ") in dialog for [" + structureName + "], using only the first one.");
                }
                File chosenFile = selectedFiles[0];
                log.info("User provided missing file for [" + structureName + "]: " + chosenFile.getAbsolutePath());
                // Basic validation: does the chosen file exist?
                if (!chosenFile.exists() || !chosenFile.isFile()) {
                    log.error("User provided file does not exist or is not a file: " + chosenFile.getAbsolutePath());
                    // Show another error? For now, just return empty.
                    final String errorMsg = "The file you selected does not exist or is not a valid file:\n" + chosenFile.getAbsolutePath();
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, errorMsg, "Invalid File Selected", JOptionPane.ERROR_MESSAGE));
                    return Optional.empty();
                }
                return Optional.of(chosenFile);
            }

        } catch (InterruptedException | InvocationTargetException e) {
            log.error("Error while showing/waiting for missing file dialog for [" + structureName + "]", e);
            Thread.currentThread().interrupt(); // Restore interrupt status
        } catch (Exception e) {
            log.error("Unexpected error in showMissingSourceDialogOnEDT for [" + structureName + "]", e);
        }

        return Optional.empty(); // Return empty if cancelled, error, or no file selected
    }

    /**
     * The missing-file dialog for a structure of the workspace being loaded: it names the stored file and the folder
     * it was saved from, says why a file found or picked was not loaded when one was, and opens its picker in the
     * given folder (the workspace file's).
     *
     * @return the file the user picked, if any
     */
    private Optional<File> showMissingSourceDialogOnEDT(String structureName, File storedFile, String refusal, File pickerFolder) {
        log.warn("Attempting to show missing file dialog for structure [" + structureName + "], stored file: " + storedFile
                + (refusal != null ? ", " + refusal : ""));
        AtomicReference<File[]> selectedFilesRef = new AtomicReference<>();
        try {
            EventQueueUtils.invokeAndWait(() -> {
                WorkspaceFileNotFoundDialog dlg = new WorkspaceFileNotFoundDialog(structureName, storedFile, refusal, pickerFolder);
                dlg.setVisible(true);
                if (dlg.getReturnStatus() == AbstractDialog.RET_OK) {
                    selectedFilesRef.set(dlg.getFiles());
                } else {
                    log.info("User cancelled missing file dialog for [" + structureName + "]");
                }
            });
        } catch (InterruptedException e) {
            log.error("Interrupted while waiting for missing file dialog for [" + structureName + "]", e);
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (InvocationTargetException e) {
            log.error("Error while showing missing file dialog for [" + structureName + "]", e.getCause());
            return Optional.empty();
        }
        File[] selectedFiles = selectedFilesRef.get();
        if (selectedFiles == null || selectedFiles.length == 0) {
            return Optional.empty();
        }
        File chosenFile = selectedFiles[0];
        log.info("User provided missing file for [" + structureName + "]: " + chosenFile.getAbsolutePath());
        if (!chosenFile.isFile()) {
            log.error("User provided file does not exist or is not a file: " + chosenFile.getAbsolutePath());
            final String errorMsg = "The file you selected does not exist or is not a valid file:\n" + chosenFile.getAbsolutePath();
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, errorMsg, "Invalid File Selected", JOptionPane.ERROR_MESSAGE));
            return Optional.empty();
        }
        return Optional.of(chosenFile);
    }

    /** The structure's stored file: the manifest's entry when the workspace has one, else the state's recorded source. */
    private File storedFileOf(StorableStructure ss) {
        StructureMapping mapping = loadedStructureMappings.get(ss.name);
        if (mapping != null && mapping.getOriginalPath() != null) {
            return new File(mapping.getOriginalPath());
        }
        if (ss.sources != null && !ss.sources.isEmpty() && ss.sources.get(0) != null) {
            String path = ss.sources.get(0).getAbsolutePath();
            return new File(PathSanitizer.containsConcatenatedPath(path) ? PathSanitizer.extractDominantPath(path) : path);
        }
        return new File(workspaceController.getCaverHomeFolder(), ss.name);
    }

    /** How a file differs from a structure's saved record, in words, or null when it does not. */
    private String differenceFromRecord(File file, StructureRecord saved) {
        try {
            return StructureRecord.difference(file, determineFileFormat(file), saved);
        } catch (UnknownStructureFormatException ex) {
            return "it is not a structure file the loader reads";
        }
    }

    /** Writes the record of a structure's file into its manifest entry, when the loader reads its format. */
    private void writeRecord(File file, StructureMapping mapping) {
        try {
            StructureRecord record = StructureRecord.read(file, determineFileFormat(file));
            if (record != null) {
                record.writeTo(mapping);
            }
        } catch (UnknownStructureFormatException ex) {
            log.debug("No record for " + file + ": " + ex.getMessage());
        }
    }

    private void showGenericFileNotFoundDialog(String structureName, String fileDescription) {
        log.error("Showing generic file not found error for structure [" + structureName + "], missing: " + fileDescription);
        final String message = "Could not automatically locate the required file:\n"
                + fileDescription + "\n\n"
                + "For structure: " + structureName + "\n\n"
                + "Loading for this structure cannot proceed.";
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, message, "Workspace File Not Found", JOptionPane.ERROR_MESSAGE));
    }

    /**
     * Create placeholder files based on source patterns
     */
    private List<File> createPlaceholderFiles(File directory, String structureName, List<File> sourcePatterns)
            throws IOException {
        List<File> placeholderFiles = new ArrayList<>();

        // Create main PDB file if not already created
        File mainPdb = new File(directory, structureName + ".pdb");
        if (!mainPdb.exists()) {
            createMinimalValidPdbFile(mainPdb, structureName);
        }
        placeholderFiles.add(mainPdb);

        // Create amplitude-based placeholder files
        int index = 0;
        for (File sourcePattern : sourcePatterns) {
            // Extract filename only
            String sourceFileName = sourcePattern.getName();

            // Create a placeholder file in the new directory
            File placeholder = new File(directory, structureName + "_" + index + "_" + sourceFileName);
            placeholder.createNewFile();

            // Mark as placeholder file
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(placeholder))) {
                writer.write("PLACEHOLDER");
            }

            TrajectoryPlaceholderRegistry.getInstance().markAsPlaceholder(placeholder);
            placeholderFiles.add(placeholder);
            index++;
        }

        return placeholderFiles;
    }

    /**
     * Create a minimal valid PDB file that will pass PDB reader validation
     */
    private void createMinimalValidPdbFile(File file, String structureName) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            // Basic PDB format with PLACEHOLDER marker for identification
            writer.write("HEADER    PLACEHOLDER FOR " + structureName + "\n");
            writer.write("ATOM      1  CA  ALA A   1      10.000  10.000  10.000  1.00 20.00           C\n");
            writer.write("ATOM      2  N   ALA A   1      11.000  10.000  10.000  1.00 20.00           N\n");
            writer.write("TER\n");
            writer.write("END\n");
            writer.write("REMARK " + TrajectoryPlaceholderRegistry.PLACEHOLDER_MARKER + "\n");
        }
    }

    /**
     * Convert a Windows path to a macOS path.
     */
    private String convertWindowsPathToMacOS(String windowsPath) {
        // Handle null or empty paths
        if (windowsPath == null || windowsPath.isEmpty()) {
            return null;
        }

        try {
            // Extract drive letter and path
            if (windowsPath.length() >= 2 && windowsPath.charAt(1) == ':') {
                String driveLetter = windowsPath.substring(0, 1).toLowerCase();
                String pathPart = windowsPath.substring(2).replace('\\', '/');

                // Check for common paths
                if (pathPart.startsWith("Users/")) {
                    // Extract Windows username
                    int nextSlash = pathPart.indexOf('/', "Users/".length());
                    if (nextSlash > 0) {
                        String winUsername = pathPart.substring("Users/".length(), nextSlash);
                        String restOfPath = pathPart.substring(nextSlash);

                        // Replace with macOS username
                        String macUsername = System.getProperty("user.name");
                        return "/Users/" + macUsername + restOfPath;
                    }
                }

                // For other paths, try to map based on drive letter
                if ("c".equals(driveLetter)) {
                    // Map C: drive to user's home directory on macOS
                    return "/Users/" + System.getProperty("user.name") + "/" + pathPart;
                } else {
                    // For other drives, map to a directory under user's home
                    return "/Users/" + System.getProperty("user.name") + "/Volumes/"
                            + driveLetter + "_drive/" + pathPart;
                }
            }
        } catch (Exception e) {
            log.warn("Error converting Windows path to macOS: " + e.getMessage());
        }

        return null;
    }

    /**
     * Check if the current OS is Windows.
     */
    private boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().startsWith("windows");
    }

    /**
     * Extract base PDB filename from a placeholder filename.
     */
    private String extractBasePdbName(String filename) {
        // Handle common placeholder name patterns
        if (filename == null || filename.isEmpty()) {
            return null;
        }

        // Pattern: structureName.pdb-X.Y
        int dashIndex = filename.indexOf('-');
        if (dashIndex > 0 && filename.toLowerCase().substring(0, dashIndex).endsWith(".pdb")) {
            return filename.substring(0, dashIndex);
        }

        // Pattern: structureName_X.Y
        int underscoreIndex = filename.indexOf('_');
        if (underscoreIndex > 0) {
            return filename.substring(0, underscoreIndex) + ".pdb";
        }

        return null;
    }

    /**
     * Find a file recursively in a directory.
     */
    private File findFileRecursively(File directory, String filename) {
        if (!directory.exists() || !directory.isDirectory()) {
            return null;
        }

        File[] files = directory.listFiles();
        if (files == null) {
            return null;
        }

        // Check this directory
        for (File file : files) {
            if (file.isFile() && file.getName().equals(filename)) {
                return file;
            }
        }

        // Recursively check subdirectories
        for (File subDir : files) {
            if (subDir.isDirectory()) {
                File found = findFileRecursively(subDir, filename);
                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    /**
     * Register trajectory parameters with the TrajectoryPlaceholderRegistry
     */
    /**
     * Enhanced method to register trajectory parameters for proper
     * cross-platform reconstruction
     */
    private void registerTrajectoryParameters(File placeholderFile, String structureName) {
        TrajectoryPlaceholderRegistry registry = TrajectoryPlaceholderRegistry.getInstance();

        // Extract real path information from concatenated paths if needed
        String sourcePattern = placeholderFile.getAbsolutePath();
        if (PathSanitizer.containsConcatenatedPath(sourcePattern)) {
            sourcePattern = PathSanitizer.extractDominantPath(sourcePattern);
        }

        // Register clean, sanitized source pattern
        registry.registerSourcePattern(structureName, PathSanitizer.sanitizePath(sourcePattern));

        // Register the original PDB file explicitly
        File originalPdbFile = findOriginalPdbFile(placeholderFile, structureName);
        if (originalPdbFile != null && originalPdbFile.exists()) {
            registry.registerPdbFile(structureName, originalPdbFile);
            log.info("Registered original PDB file for trajectory reconstruction: " + originalPdbFile.getAbsolutePath());
        }

        // Extract amplitude if possible
        String fileName = placeholderFile.getName();
        Pattern pattern = Pattern.compile("(.+\\.pdb)-([0-9]+\\.[0-9]+).*");
        Matcher matcher = pattern.matcher(fileName);

        if (matcher.matches()) {
            try {
                float amplitude = Float.parseFloat(matcher.group(2));
                registry.registerAmplitude(structureName, amplitude);
                log.info("Registered amplitude " + amplitude + " for structure " + structureName);
            } catch (NumberFormatException e) {
                log.debug("Could not extract amplitude from filename: " + fileName);
            }
        }
    }

    /**
     * Gets high-priority import directories for faster searching.
     */
    private List<File> getHighPriorityImportDirectories() {
        List<File> importDirs = new ArrayList<>();

        // Add user nmanalyst import dir
        File userHome = new File(System.getProperty("user.home"));
        File userImport = new File(new File(userHome, "nmanalyst"), "import");
        if (userImport.exists()) {
            importDirs.add(userImport);

            // Add recent dated subdirectories
            File[] subdirs = userImport.listFiles(file
                    -> file.isDirectory() && file.getName().matches("\\d{14}"));
            if (subdirs != null) {
                Arrays.sort(subdirs, (f1, f2)
                        -> Long.compare(f2.lastModified(), f1.lastModified()));
                for (int i = 0; i < Math.min(5, subdirs.length); i++) { // Limit to 5 most recent
                    importDirs.add(subdirs[i]);
                }
            }
        }

        // Add CAVER_HOME import dir if available
        String caverHomeStr = (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
            File caverImport = new File(caverHomeStr, "import");
            if (caverImport.exists()) {
                importDirs.add(caverImport);

                // Add recent dated subdirectories
                File[] subdirs = caverImport.listFiles(file
                        -> file.isDirectory() && file.getName().matches("\\d{14}"));
                if (subdirs != null) {
                    Arrays.sort(subdirs, (f1, f2)
                            -> Long.compare(f2.lastModified(), f1.lastModified()));
                    for (int i = 0; i < Math.min(5, subdirs.length); i++) { // Limit to 5 most recent
                        importDirs.add(subdirs[i]);
                    }
                }
            }
        }

        return importDirs;
    }

    /**
     * Enhanced method to find the original PDB file with improved
     * case-insensitive matching.
     */
    private File findOriginalPdbFile(File placeholderFile, String structureName) {
        log.info("Finding original PDB file for " + structureName + " from placeholder: "
                + (placeholderFile != null ? placeholderFile.getAbsolutePath() : "null"));

        // Check cache first
        File cachedFile = PathSanitizer.getCachedPdbFilePath(structureName);
        if (cachedFile != null) {
            log.info("Using cached PDB file path for " + structureName + ": " + cachedFile.getAbsolutePath());
            return cachedFile;
        }

        // Direct case-insensitive check for files in the most likely locations
        String[] possibleFilenames = {
            structureName + ".pdb",
            structureName.toUpperCase() + ".pdb",
            structureName.toLowerCase() + ".pdb"
        };

// Handle chain ID variations (e.g., 2rch_a -> 2rch_A)
        if (structureName.contains("_")) {
            String[] parts = structureName.split("_", 2);
            if (parts.length == 2) {
                possibleFilenames = new String[]{
                    structureName + ".pdb",
                    parts[0].toLowerCase() + "_" + parts[1].toUpperCase() + ".pdb", // Most common format
                    parts[0] + "_" + parts[1].toUpperCase() + ".pdb",
                    structureName.toUpperCase() + ".pdb",
                    structureName.toLowerCase() + ".pdb"
                };
            }
        }

// Check import directories directly first (fastest path)
        List<File> highPriorityDirs = getHighPriorityImportDirectories();
        for (File dir : highPriorityDirs) {
            for (String filename : possibleFilenames) {
                File directFile = new File(dir, filename);
                if (directFile.exists() && directFile.isFile()) {
                    log.info("Found PDB file directly in import directory: " + directFile.getAbsolutePath());
                    PathSanitizer.cachePdbFilePath(structureName, directFile);
                    return directFile;
                }
            }
        }

        // Handle any special characters in the structure name
        structureName = PathSanitizer.handleSpecialCharacters(structureName);

        // Create normalized structure name for consistent matching
        String normalizedName = PathSanitizer.normalizeStructureName(structureName);

        // Try to find embedded PDB in workspace data first
        File extraDataDir = new File(workspaceController.getTempDataFolder(), "extra");
        if (extraDataDir.exists()) {
            File loaderDir = new File(extraDataDir, "LoaderController");
            if (loaderDir.exists()) {
                // Search for files using case variations
                File embeddedPdb = findFileWithCaseVariations(loaderDir, structureName, ".pdb", 2);
                if (embeddedPdb != null) {
                    log.info("Found embedded PDB file: " + embeddedPdb.getAbsolutePath());
                    PathSanitizer.cachePdbFilePath(structureName, embeddedPdb);
                    return embeddedPdb;
                }
            }
        }

        // Check registry for previously registered PDB file
        File registryFile = TrajectoryPlaceholderRegistry.getInstance().getOriginalPdbFile(structureName);
        if (registryFile != null && registryFile.exists()) {
            log.info("Found original PDB file via registry: " + registryFile.getAbsolutePath());
            PathSanitizer.cachePdbFilePath(structureName, registryFile);
            return registryFile;
        }

        // Look in standard locations with optimized search
        List<File> standardDirs = getStandardSearchDirectories();

        // Generate variations of PDB filename to try
        String[] filenameVariations = generatePdbFilenameVariations(structureName);
        List<File> searchedLocations = new ArrayList<>();

        for (File dir : standardDirs) {
            if (!dir.exists()) {
                continue;
            }

            // Try each filename variation
            for (String filename : filenameVariations) {
                // Look for direct match first
                File directMatch = new File(dir, filename);
                searchedLocations.add(directMatch);

                if (directMatch.exists() && PathSanitizer.canAccessFile(directMatch)) {
                    log.info("Found PDB file directly: " + directMatch.getAbsolutePath());
                    PathSanitizer.cachePdbFilePath(structureName, directMatch);
                    return directMatch;
                }

                // Then try in subdirectories with a reasonable depth limit
                try {
                    Optional<File> found = findFileInDirectoryWithVariations(dir, filename, 3);
                    if (found.isPresent()) {
                        File foundFile = found.get();
                        searchedLocations.add(foundFile);

                        if (PathSanitizer.canAccessFile(foundFile)) {
                            log.info("Found PDB file in standard directory: " + foundFile.getAbsolutePath());
                            PathSanitizer.cachePdbFilePath(structureName, foundFile);
                            return foundFile;
                        }
                    }
                } catch (IOException e) {
                    log.warn("Error searching directory: " + e.getMessage());
                }
            }
        }

        // Last resort: try deep file search
        Optional<File> deepSearchResult = deepFileSearch(structureName, ".pdb");
        if (deepSearchResult.isPresent()) {
            File foundFile = deepSearchResult.get();
            log.info("Found PDB file with deep search: " + foundFile.getAbsolutePath());
            PathSanitizer.cachePdbFilePath(structureName, foundFile);
            return foundFile;
        }

        // If we reach here, we've failed to find the file
        generateLoadingDiagnostics(structureName, searchedLocations);
        log.warn("Could not find original PDB file for " + structureName);
        return null;
    }

    /**
     * Finds a file with different case variations of the filename.
     */
    private File findFileWithCaseVariations(File directory, String baseName, String extension, int maxDepth) {
        if (directory == null || !directory.exists() || !directory.isDirectory() || maxDepth < 0) {
            return null;
        }

        // Generate filename variations to try
        String[] variations = generatePdbFilenameVariations(baseName);

        // Try each variation
        for (String filename : variations) {
            File target = new File(directory, filename);
            if (target.exists() && target.isFile()) {
                return target;
            }
        }

        // Stop recursion if we've reached max depth
        if (maxDepth == 0) {
            return null;
        }

        // Skip problematic directories
        Set<String> skipDirs = new HashSet<>(Arrays.asList(
                "Application Data", "AppData", "Program Files", "Windows", "System32",
                "ProgramData", "System Volume Information", "$Recycle.Bin", "$WINDOWS.~BT",
                "OneDriveTemp", ".vscode", "node_modules", ".git"
        ));

        // Search subdirectories with error handling
        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs != null) {
            for (File subdir : subdirs) {
                // Skip problematic directories
                if (skipDirs.contains(subdir.getName())) {
                    continue;
                }

                try {
                    File found = findFileWithCaseVariations(subdir, baseName, extension, maxDepth - 1);
                    if (found != null) {
                        return found;
                    }
                } catch (Exception e) {
                    // Silently skip directories we can't access
                    log.debug("Skipping inaccessible directory: " + subdir.getAbsolutePath());
                }
            }
        }

        return null;
    }

    /**
     * Finds a file in a directory tree with filename variations and improved
     * error handling.
     */
    private Optional<File> findFileInDirectoryWithVariations(File startDir, String filename, int maxDepth) throws IOException {
        if (!startDir.exists() || !startDir.isDirectory()) {
            return Optional.empty();
        }

        // Create path matcher that's case-insensitive
        final String filenamePattern = filename.toLowerCase();

        // Use Files.find with case-insensitive matching
        return Files.find(startDir.toPath(), maxDepth, (path, attrs) -> {
            if (!attrs.isRegularFile()) {
                return false;
            }

            // Case-insensitive comparison
            String pathFilename = path.getFileName().toString().toLowerCase();
            return pathFilename.equals(filenamePattern);
        })
                .map(Path::toFile)
                .findFirst();
    }

    /**
     * Generates variations of PDB filenames to try.
     */
    private String[] generatePdbFilenameVariations(String structureName) {
        List<String> variations = new ArrayList<>();

        // Start with exact matches (most likely)
        variations.add(structureName + ".pdb");

        // For PDB structures with chain identifiers, try uppercase chain ID first
        // (this is the most common convention)
        if (structureName.contains("_")) {
            String[] parts = structureName.split("_", 2);
            if (parts.length == 2) {
                // Most common PDB naming convention: lowercase PDB ID, uppercase chain ID
                variations.add(parts[0].toLowerCase() + "_" + parts[1].toUpperCase() + ".pdb");
            }
        }

        // Then try other common variations
        variations.add(structureName.toLowerCase() + ".pdb");
        variations.add(structureName.toUpperCase() + ".pdb");

        // Add more variations for chain ID after the common ones
        if (structureName.contains("_")) {
            String[] parts = structureName.split("_", 2);
            if (parts.length == 2) {
                variations.add(parts[0].toUpperCase() + "_" + parts[1].toUpperCase() + ".pdb");
                variations.add(parts[0].toUpperCase() + "_" + parts[1].toLowerCase() + ".pdb");

                // Add chain ID with no underscore (less common)
                variations.add(parts[0] + parts[1].toUpperCase() + ".pdb");
                variations.add(parts[0].toUpperCase() + parts[1].toUpperCase() + ".pdb");
            }
        }

        return variations.toArray(new String[0]);
    }

    /**
     * Deep search as a last resort, using glob pattern matching.
     */
    private Optional<File> deepFileSearch(String structureName, String extension) {
        // Only use as a last resort due to performance impact
        log.info("Attempting deep search for " + structureName + extension);

        List<File> rootDirs = getStandardSearchDirectories();
        String normalizedName = PathSanitizer.normalizeStructureName(structureName);

        for (File rootDir : rootDirs) {
            if (!rootDir.exists() || !rootDir.isDirectory()) {
                continue;
            }

            try {
                // Use glob pattern to find files matching the pattern anywhere in the tree
                Optional<Path> found = Files.find(rootDir.toPath(), 5, // Limit depth
                        (path, attr) -> {
                            if (!attr.isRegularFile()) {
                                return false;
                            }

                            String filename = path.getFileName().toString().toLowerCase();
                            return filename.contains(normalizedName.toLowerCase())
                            && filename.endsWith(extension.toLowerCase());
                        })
                        .findFirst();

                if (found.isPresent()) {
                    return Optional.of(found.get().toFile());
                }
            } catch (IOException e) {
                log.warn("Error during deep search: " + e.getMessage());
            }
        }

        return Optional.empty();
    }

    /**
     * Optimized method to get standard search directories with import
     * directories prioritized.
     */
    private List<File> getStandardSearchDirectories() {
        List<File> dirs = new ArrayList<>();

        String caverHomeStr = (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
            // Add import directory with highest priority since it's the most likely location
            File importDir = new File(caverHomeStr, "import");
            if (importDir.exists()) {
                dirs.add(importDir);

                // Also add recent dated subdirectories of import (common pattern from logs)
                File[] importSubdirs = importDir.listFiles(file
                        -> file.isDirectory() && file.getName().matches("\\d{14}"));
                if (importSubdirs != null) {
                    // Sort by newest first to prioritize recent imports
                    Arrays.sort(importSubdirs, (f1, f2)
                            -> Long.compare(f2.lastModified(), f1.lastModified()));
                    dirs.addAll(Arrays.asList(importSubdirs));
                }
            }
        }

        // Also add user-specific import folder with high priority
        File userHome = new File(System.getProperty("user.home"));
        File userImport = new File(new File(userHome, "nmanalyst"), "import");
        if (userImport.exists()) {
            dirs.add(userImport);

            // Add dated subdirectories here too
            File[] userImportSubdirs = userImport.listFiles(file
                    -> file.isDirectory() && file.getName().matches("\\d{14}"));
            if (userImportSubdirs != null) {
                Arrays.sort(userImportSubdirs, (f1, f2)
                        -> Long.compare(f2.lastModified(), f1.lastModified()));
                dirs.addAll(Arrays.asList(userImportSubdirs));
            }
        }

        // Continue with existing priorities
        if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
            File caverHome = new File(caverHomeStr);
            dirs.add(caverHome);
        }

        // Add current workspace temporary directory with high priority
        if (workspaceController.getTempDataFolder() != null) {
            dirs.add(workspaceController.getTempDataFolder());
        }

        // Then add other platform-specific user directories
        if (PathSanitizer.isWindowsOS()) {
            dirs.add(new File(userHome, "nmanalyst"));
            dirs.add(new File("C:\\nmanalyst"));
            dirs.add(new File("C:\\nmanalyst\\caver3"));
        } else {
            dirs.add(new File(userHome, "nmanalyst"));
            dirs.add(new File(userHome, "Documents/nmanalyst"));
        }

        // Add user home last as it could contain many files
        dirs.add(userHome);

        return dirs;
    }

    /**
     * Generates a diagnostic report for structure loading issues.
     */
    private void generateLoadingDiagnostics(String structureName, List<File> searchedLocations) {
        StringBuilder report = new StringBuilder();
        report.append("==== Structure Loading Diagnostics ====\n");
        report.append("Structure Name: ").append(structureName).append("\n");
        report.append("System Information: \n");
        report.append("  OS: ").append(System.getProperty("os.name")).append(" ")
                .append(System.getProperty("os.version")).append("\n");
        report.append("  User Home: ").append(System.getProperty("user.home")).append("\n");

        report.append("\nSearched Locations:\n");
        for (int i = 0; i < searchedLocations.size(); i++) {
            File location = searchedLocations.get(i);
            report.append("  ").append(i + 1).append(". ")
                    .append(location.getAbsolutePath())
                    .append(" (exists: ").append(location.exists())
                    .append(", directory: ").append(location.isDirectory())
                    .append(")\n");
        }

        log.info(report.toString());

        // Save diagnostic report to file
        try {
            File logDir = new File(System.getProperty("user.home"), "nmanalyst_logs");
            if (!logDir.exists()) {
                logDir.mkdirs();
            }

            File reportFile = new File(logDir, "loading_diagnostics_"
                    + structureName + "_" + System.currentTimeMillis() + ".txt");

            try (FileWriter writer = new FileWriter(reportFile)) {
                writer.write(report.toString());
            }

            log.info("Diagnostic report saved to: " + reportFile.getAbsolutePath());
        } catch (IOException e) {
            log.warn("Failed to save diagnostic report: " + e.getMessage());
        }
    }

    /**
     * Checks if a filename matches the trajectory placeholder pattern. Enhanced
     * to be more robust with case variations.
     */
    public static boolean isTrajectoryPlaceholderFilename(String filename) {
        if (filename == null || filename.isEmpty()) {
            return false;
        }

        // Robust pattern matching for trajectory files with case insensitivity
        Pattern pattern = Pattern.compile("(.+\\.pdb)(-|_2_|\\+)?([+-]?\\d+\\.\\d+).*", Pattern.CASE_INSENSITIVE);
        return pattern.matcher(filename).matches();
    }

    /**
     * Handles loading the base structure for trajectories represented by
     * placeholders. It prioritizes finding the real source PDB via the
     * ExtraDataSourceRegistry or CrossPlatformWorkspaceManager before
     * attempting to load. It no longer creates fake PDB files.
     *
     * @param ss The StorableStructure containing metadata (name, active
     * status).
     * @param sources The list of source files potentially containing
     * placeholders.
     * @param context The LoadContext for adding the loaded structure object.
     * @return true if the placeholder structure was successfully detected AND
     * loaded, false otherwise.
     */
    private boolean handleTrajectoryPlaceholders(StorableStructure ss, List<File> sources, LoadContext context) {
        // Basic validation
        if (ss == null || ss.name == null || sources == null || sources.isEmpty()) {
            return false;
        }

        String structureName = ss.name;
        TrajectoryPlaceholderRegistry placeholderRegistry = TrajectoryPlaceholderRegistry.getInstance(); // Get placeholder specific registry instance

        // 1. Detect if this entry represents a placeholder scenario
        boolean hasPlaceholderSources = sources.stream()
                .anyMatch(src -> src != null && isTrajectoryPlaceholderFilename(src.getName()));

        if (!hasPlaceholderSources) {
            log.debug("Structure [" + structureName + "] does not appear to use placeholder sources. Skipping placeholder handling.");
            return false; // Not a placeholder case
        }

        log.info("Detected placeholder sources for structure: [" + structureName + "]. Attempting to find original PDB.");

        // 2. Find the *single* original PDB file using the reliable methods
        File originalPdbFile = null;

        // Priority 1: Check Extra Data Registry (for PDB extracted from workspace 'extra' data)
        Optional<File> extraSourceOpt = getRegisteredExtraSource(structureName);
        if (extraSourceOpt.isPresent()) {
            File potentialPdb = extraSourceOpt.get();
            // Verify it looks like a PDB file
            if (potentialPdb.exists() && potentialPdb.isFile() && potentialPdb.getName().toLowerCase().endsWith(".pdb")) {
                originalPdbFile = potentialPdb;
                log.info("Found original PDB for placeholder structure [" + structureName + "] via ExtraDataSourceRegistry: " + originalPdbFile.getAbsolutePath());
            } else {
                log.warn("ExtraDataSourceRegistry contained a file for [" + structureName + "] but it doesn't seem to be a PDB: " + potentialPdb.getAbsolutePath());
            }
        }

        // Priority 2: Fallback using StorableStructure.sources (less reliable), only if Priority 1 found nothing
        if (originalPdbFile == null && ss.sources != null && !ss.sources.isEmpty() && ss.sources.get(0) != null) {
            File firstSource = ss.sources.get(0);
            // We need the *original* PDB, not the placeholder file itself.
            // This fallback is difficult without the manager. Can we derive the expected PDB name?
            String expectedPdbName = structureName + ".pdb";
            File potentialPdb = new File(firstSource.getParent(), expectedPdbName); // Guess location based on placeholder
            if (potentialPdb.exists()) {
                log.warn("Using FALLBACK PDB path derived from placeholder sources for [" + structureName + "]: " + potentialPdb.getAbsolutePath());
                originalPdbFile = potentialPdb;
            } else {
                log.error("Cannot find original PDB for placeholder [" + structureName + "] using fallback mechanism.");
            }
        }

        // Priority 3: Prompt User if Still Not Found
        if (originalPdbFile == null) {
            log.warn("Automated checks failed to find original PDB for placeholder [" + structureName + "]. Prompting user.");
            Set<File> missingSet = new LinkedHashSet<>();
            String expectedFilename = structureName + ".pdb";
            String hintPath = (ss.sources != null && !ss.sources.isEmpty() && ss.sources.get(0) != null)
                    ? ss.sources.get(0).getParent()
                    : workspaceController.getCaverHomeFolder().getAbsolutePath();
            missingSet.add(new File(hintPath, expectedFilename));

            Optional<File> userProvidedFile = showMissingSourceDialogOnEDT(structureName, missingSet);
            if (userProvidedFile.isPresent()) {
                originalPdbFile = userProvidedFile.get();
                log.info("Using user-provided original PDB for placeholder [" + structureName + "]: " + originalPdbFile.getAbsolutePath());
            } else {
                log.error("Could not find or get original PDB file for placeholder structure [" + structureName + "]. Cannot load.");
                return false; // Failed to handle
            }
        }

        // --- Removed the old findOriginalPdbFile call and the fake PDB creation logic ---
        // 3. Load the Structure from the found original PDB
        if (originalPdbFile != null && originalPdbFile.exists()) {
            log.info("Attempting to load base structure for placeholder [" + structureName + "] from: " + originalPdbFile.getAbsolutePath());
            try {
                // Load structure synchronously (as done in the main loop)
                List<Structure> loadedStructures = loadStructureSync(originalPdbFile, StructureFileFormat.PDB); // Assuming PDB format

                if (loadedStructures != null && !loadedStructures.isEmpty() && loadedStructures.get(0) != null) {
                    Structure structure = loadedStructures.get(0);
                    String initialName = structure.getName(); // Name assigned by loader

                    // 4. Rename, Set Sources, Update Context, Activate
                    final String nameToAssign = structureName; // Use name from StorableStructure
                    log.info("Preparing to rename loaded placeholder base structure [" + initialName + "] to [" + nameToAssign + "]");
                    EventQueueUtils.invokeAndWait(() -> {
                        boolean renameSuccess = structureController.renameStructure(structure, nameToAssign);
                        if (!renameSuccess) {
                            log.error("Failed to rename placeholder base structure to [" + nameToAssign + "]!");
                        }
                    });

                    // Set the *original placeholder sources* list on the loaded structure
                    // This is crucial for later reconstruction logic
                    structure.setSources(sources);
                    log.info("Set placeholder sources (count: " + sources.size() + ") on loaded structure [" + nameToAssign + "]");

                    // Add to context
                    context.addObject(ss, structure);
                    log.info("Added placeholder structure [" + nameToAssign + "] to LoadContext.");

                    // Activate if necessary
                    if (ss.active) {
                        log.info("Marking placeholder structure [" + nameToAssign + "] for activation.");
                        // Activation happens later in the main load loop's final step
                        // We just need to ensure it's handled there.
                        // We can add it to a temporary list here if needed, but the main loop already does this.
                    }

                    // 5. Register with TrajectoryPlaceholderRegistry (Optional but recommended)
                    // This confirms the link between the name, the loaded object, and the placeholder files.
                    placeholderRegistry.registerPdbFile(structureName, originalPdbFile); // Register the *real* PDB used
                    placeholderRegistry.registerPlaceholderFiles(structureName, sources); // Register the list of placeholders
                    placeholderRegistry.markStructureLoaded(structureName, structure); // Mark as loaded
                    log.info("Registered placeholder information with TrajectoryPlaceholderRegistry for [" + structureName + "].");

                    log.info("Successfully loaded base structure [" + structureName + "] using placeholder workflow.");
                    return true; // Successfully handled

                } else {
                    log.error("Loading structure from found original PDB [" + originalPdbFile.getAbsolutePath() + "] failed or returned empty list for [" + structureName + "].");
                }
            } catch (Exception e) {
                log.error("Error during structure loading or processing within handleTrajectoryPlaceholders for [" + structureName + "]", e);
            }
        } else {
            log.error("Could not find the original PDB file for placeholder structure [" + structureName + "] using any method. Cannot load.");
            // Show error to user?
            final String finalStructureName = structureName;
            showGenericFileNotFoundDialog(finalStructureName, "pdb (original for placeholder)");
        }

        // If we reach here, handling failed
        return false;
    }

    /**
     * IMPORTANT - DO NOT REMOVE: Could not invoke onExtraDataSaved for
     * LoaderController java.lang.NoSuchMethodException
     */
    public void onExtraDataSaved(File loaderExtraDir) {
        try {
            if (pendingSaveManifest != null) {
                saveManifestFile(pendingSaveManifest, loaderExtraDir);
                log.info("Saved pre-created manifest with original paths");
                pendingSaveManifest = null; // Clear it
            } else {
                log.error("No pending manifest found - original paths lost!");
            }
        } catch (Exception e) {
            log.error("Failed to save manifest", e);
        }
    }

    @Override
    public List<List<File>> saveExtraData(boolean saveInputData) throws Exception {
        List<List<File>> dataFiles = new ArrayList<>();

        if (!saveInputData) {
            // No input files, but this module's manifest with each structure's file and its record, so that a file
            // found or picked for a structure at load can be checked: a list holding one empty list makes the
            // workspace write this module's folder and call onExtraDataSaved, which writes the manifest.
            pendingSaveManifest = new StructureMappingManifest();
            int order = 0;
            for (Structure s : structureController.getStructures()) {
                File original = s.getSources() != null && !s.getSources().isEmpty() ? s.getSources().get(0) : null;
                File source = s.getTopologySource() != null ? cleanTopologySource(s.getTopologySource())
                        : original != null ? cleanTopologySource(original) : null;
                if (source == null || !source.exists()) {
                    continue;
                }
                StructureMapping mapping = new StructureMapping(s.getName(), source.getName(),
                        (original != null ? original : source).getAbsolutePath(), order++);
                writeRecord(source, mapping);
                pendingSaveManifest.addMapping(mapping);
            }
            if (order > 0) {
                dataFiles.add(new ArrayList<>());
            } else {
                pendingSaveManifest = null;
            }
            return dataFiles;
        }

        // Create a temporary manifest NOW with original paths
        pendingSaveManifest = new StructureMappingManifest();

        File exportDir = workspaceController.createTempDirectory("export");
        PDBStructureExporter exporter = new PDBStructureExporter();

        int index = 0;
        for (Structure s : structureController.getStructures()) {
            File exported = null;

            if (s.isInternallyModified() && !s.isDynamic()) {
                exported = new File(exportDir, s.getName() + ".pdb");
                exporter.exportStructure(s, exported);
                log.info(String.format("Structure %s is modified and exported to: %s",
                        s.getName(), exportDir.getName()));
            }

            // Get source files and clean concatenated paths
            List<File> cleanedSources = new ArrayList<>();

            if (s.getTopologySource() != null) {
                File topologySource = cleanTopologySource(s.getTopologySource());
                if (topologySource != null && topologySource.exists()) {
                    cleanedSources.add(topologySource);
                } else if (exported != null) {
                    cleanedSources.add(exported);
                }

                // Add trajectory files if any
                for (File trajFile : LoaderUtils.getTrajectoryFiles(s.getSources())) {
                    File cleanedTraj = cleanTopologySource(trajFile);
                    if (cleanedTraj != null && cleanedTraj.exists()) {
                        cleanedSources.add(cleanedTraj);
                    }
                }
            } else if (s.getSources() != null && !s.getSources().isEmpty()) {
                // Clean each source file
                for (File source : s.getSources()) {
                    File cleanedSource = cleanTopologySource(source);
                    if (cleanedSource != null && cleanedSource.exists()) {
                        cleanedSources.add(cleanedSource);
                    } else if (exported != null) {
                        cleanedSources.add(exported);
                    }
                }
            } else if (exported != null) {
                cleanedSources.add(exported);
            }

            // Capture the ORIGINAL source info before any copying
            if (!cleanedSources.isEmpty()) {
                File primarySource = cleanedSources.get(0);

                // Get the ACTUAL original path, not the cleaned one
                File originalSource = s.getSources() != null && !s.getSources().isEmpty()
                        ? s.getSources().get(0) : primarySource;

                StructureMapping mapping = new StructureMapping(
                        s.getName(),
                        primarySource.getName(),
                        originalSource.getAbsolutePath(), // Original path, not cleaned
                        index++
                );
                writeRecord(primarySource, mapping);
                pendingSaveManifest.addMapping(mapping);

                dataFiles.add(cleanedSources);
            }
        }

        return dataFiles;
    }

    /**
     * Enhanced PDB file discovery with case-insensitive matching
     */
    private File[] findPDBFiles(File directory) {
        if (directory == null || !directory.isDirectory()) {
            log.warn("Invalid directory for PDB file search: " + directory);
            return new File[0];
        }

        // Case-insensitive file filter for PDB files
        FilenameFilter pdbFilter = new FilenameFilter() {
            @Override
            public boolean accept(File dir, String name) {
                if (name == null) {
                    return false;
                }
                String lowerName = name.toLowerCase();

                // Match .pdb files (case-insensitive)
                boolean isPDB = lowerName.endsWith(".pdb") || lowerName.endsWith(".ent");

                // Also check if it's a regular file (not directory)
                File file = new File(dir, name);
                boolean isFile = file.isFile();

                if (isPDB && isFile) {
                    log.debug("Found PDB file: (size:  bytes)" + name + " " + file.length());
                    return true;
                }

                return false;
            }
        };

        File[] pdbFiles = directory.listFiles(pdbFilter);
        if (pdbFiles == null) {
            pdbFiles = new File[0];
        }

        log.info("Found PDB files in directory: " + pdbFiles.length + " " + directory);

        // Log all files in directory for debugging
        File[] allFiles = directory.listFiles();
        if (allFiles != null) {
            log.debug("All files in directory :" + directory);
            for (File f : allFiles) {
                log.debug("  -  (file=, size=)"
                        + f.getName() + " " + f.isFile() + " " + f.length());
            }
        }

        return pdbFiles;
    }

    /**
     * Cleans a topology source file path, handling concatenated paths
     */
    private File cleanTopologySource(File sourceFile) {
        if (sourceFile == null) {
            return null;
        }

        String path = sourceFile.getAbsolutePath();

        // Handle concatenated paths
        if (PathSanitizer.containsConcatenatedPath(path)) {
            path = PathSanitizer.extractDominantPath(path);
            log.debug("Cleaned concatenated path: " + path);
        }

        File cleanedFile = new File(path);

        // If the file doesn't exist, try to find it by name
        if (!cleanedFile.exists()) {
            String fileName = cleanedFile.getName();
            log.debug("File not found at cleaned path, searching for: " + fileName);

            // Try common locations
            File[] searchDirs = {
                new File(System.getProperty("user.home"), "nmanalyst/import"),
                new File(workspaceController.getCaverHomeFolder(), "import"),
                new File(System.getProperty("user.dir"))
            };

            for (File dir : searchDirs) {
                File candidate = new File(dir, fileName);
                if (candidate.exists()) {
                    log.debug("Found file at: " + candidate.getAbsolutePath());
                    return candidate;
                }
            }
        }

        return cleanedFile;
    }

    /**
     * Creates a temporary directory for placeholder files
     */
    private File createPlaceholderDirectory(String structureName) {
        try {
            String tempDirPath = System.getProperty("java.io.tmpdir");
            File baseDir = new File(tempDirPath, "nmanalyst_placeholders");
            if (!baseDir.exists()) {
                baseDir.mkdirs();
            }

            File tempDir = new File(baseDir, structureName + "_placeholders");
            if (!tempDir.exists()) {
                tempDir.mkdirs();
            }

            log.info("Created temporary directory for " + structureName + ": " + tempDir.getAbsolutePath());
            return tempDir;
        } catch (Exception e) {
            log.error("Error creating temporary directory: " + e.getMessage());
            return null;
        }
    }

    /**
     * Extracts the source pattern from a placeholder filename
     */
    private String extractSourcePatternFromPlaceholder(File placeholder) {
        // Try to read from the placeholder file content first
        try (BufferedReader reader = new BufferedReader(new FileReader(placeholder))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("SOURCE_PATTERN=")) {
                    return line.substring("SOURCE_PATTERN=".length());
                }
            }
        } catch (IOException e) {
            // Ignore and try other methods
        }

        // Try to derive from placeholder filename
        String filename = placeholder.getName();

        // Check for common patterns
        if (filename.contains(".pdb-")) {
            // This looks like a pattern from a trajectory
            int dashIndex = filename.indexOf('-');
            if (dashIndex > 0) {
                String baseName = filename.substring(0, dashIndex + 1);
                return placeholder.getParentFile().getAbsolutePath() + File.separator + baseName;
            }
        }

        // Use the file path as a fallback
        return placeholder.getAbsolutePath();
    }

    /**
     * Checks if a file is a trajectory placeholder that should be skipped
     */
    private boolean isTrajectoryPlaceholder(File file) {
        try {
            // Check file size first (placeholders should be tiny)
            if (file.length() > 100) {
                return false;
            }

            // Check if registered in TrajectoryPlaceholderRegistry
            if (TrajectoryPlaceholderRegistry.getInstance().isPlaceholder(file)) {
                return true;
            }

            // Check content directly as fallback
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String content = reader.readLine();
                return content != null && content.trim().equals(TrajectoryPlaceholderRegistry.PLACEHOLDER_MARKER);
            }
        } catch (IOException e) {
            // If we can't read the file, it's not a valid placeholder
            return false;
        }
    }

    private boolean shouldSaveManifest() {
        // Check if we have structures to save
        List<Structure> structures = structureController.getStructures();
        return structures != null && !structures.isEmpty();
    }

    /**
     * Enhanced loadExtraData method with proper manifest loading and path
     * resolution
     */
    @Override
    public void loadExtraData(File extraDataDir) {
        log.info("LoaderController.loadExtraData: Processing extra data from directory: " + extraDataDir);

        this.lastExtraDataDirectory = extraDataDir;

        // Clear any existing registrations
        extraDataSourceRegistry.clear();
        log.info("Clearing LoaderController's extra data source registry.");

        // Initialize path resolution engine
        PathResolutionEngine pathEngine = PathResolutionEngine.getInstance();

        // Load manifest
        ManifestManager manifestManager = new ManifestManager();
        StructureMappingManifest manifest = manifestManager.loadManifest(extraDataDir);

        Map<String, StructureMapping> structureMappings = new HashMap<>();

        if (manifest != null && manifest.getMappings() != null) {
            log.info("Loaded manifest with " + manifest.getMappings().size() + " mappings");

            // Create mapping lookup
            for (StructureMapping mapping : manifest.getMappings()) {
                structureMappings.put(mapping.getStructureName(), mapping);
                log.debug("Manifest mapping: " + mapping.getStructureName()
                        + " -> " + mapping.getOriginalFileName()
                        + " (order: " + mapping.getLoadOrder() + ")");
            }
        } else {
            log.warn("No valid manifest found, will proceed with directory scanning");
        }
        // kept for the structure lookup: the stored file and, when saved with one, its record
        loadedStructureMappings.clear();
        loadedStructureMappings.putAll(structureMappings);

        // Create target import directory
        String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
        File targetImportDir = new File(System.getProperty("user.home"),
                "nmanalyst/import/" + timestamp);
        targetImportDir.mkdirs();

        log.info("loadExtraData: Target import directory for moved files: " + targetImportDir);

        // Process numbered directories
        File[] indexedDirs = extraDataDir.listFiles((dir, name) -> {
            try {
                Integer.parseInt(name);
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        });

        if (indexedDirs != null && indexedDirs.length > 0) {
            Arrays.sort(indexedDirs, (a, b) -> {
                int numA = Integer.parseInt(a.getName());
                int numB = Integer.parseInt(b.getName());
                return Integer.compare(numA, numB);
            });

            log.debug("loadExtraData: Found " + indexedDirs.length + " indexed directories to process.");

            for (File indexDir : indexedDirs) {
                processIndexedDirectoryEnhanced(indexDir, targetImportDir,
                        structureMappings, manifest);
            }
        }

        log.info("loadExtraData: Finished processing. Registered "
                + extraDataSourceRegistry.size() + " sources.");
    }

    /**
     * Enhanced indexed directory processing with manifest awareness
     */
    private void processIndexedDirectoryEnhanced(File indexDir, File targetImportDir,
            Map<String, StructureMapping> mappings,
            StructureMappingManifest manifest) {
        log.debug("Processing indexed directory: " + indexDir.getName());

        int dirIndex = Integer.parseInt(indexDir.getName());

        // Find PDB files with case-insensitive search
        File[] pdbFiles = findPDBFiles(indexDir);

        if (pdbFiles.length == 0) {
            log.warn("No PDB files found in directory: " + indexDir);
            return;
        }

        for (File pdbFile : pdbFiles) {
            String filename = pdbFile.getName();

            // Try to match with manifest
            StructureMapping mapping = findMappingForFile(filename, dirIndex, mappings, manifest);

            if (mapping != null) {
                log.info("Found mapping for {}: structure={}, order="
                        + filename + " " + mapping.getStructureName() + " " + mapping.getLoadOrder());

                // Register with correct structure name
                registerStructureSource(mapping.getStructureName(), pdbFile, targetImportDir);
            } else {
                // Fallback: derive structure name from filename
                String structureName = deriveStructureName(filename);
                log.warn("No mapping found for {}, using derived name: " + filename + " " + structureName);

                registerStructureSource(structureName, pdbFile, targetImportDir);
            }
        }
    }

    /**
     * Find mapping for a PDB file
     */
    private StructureMapping findMappingForFile(String filename, int dirIndex,
            Map<String, StructureMapping> mappings,
            StructureMappingManifest manifest) {
        // First try by load order
        if (manifest != null && manifest.getMappings() != null) {
            for (StructureMapping mapping : manifest.getMappings()) {
                if (mapping.getLoadOrder() == dirIndex) {
                    return mapping;
                }
            }
        }

        // Then try by filename match
        for (StructureMapping mapping : mappings.values()) {
            if (filename.equalsIgnoreCase(mapping.getOriginalFileName())) {
                return mapping;
            }
        }

        return null;
    }

    /**
     * Register structure source with enhanced path handling Fixed to use File
     * instead of FileSource
     */
    private void registerStructureSource(String structureName, File pdbFile, File targetImportDir) {
        try {
            // Copy to import directory
            File targetFile = new File(targetImportDir, pdbFile.getName());
            Files.copy(pdbFile.toPath(), targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING);

            log.info("Copied " + pdbFile.getName() + " to import directory as " + targetFile);

            // Register in multiple ways for better lookup - using File directly
            extraDataSourceRegistry.put(structureName, targetFile);
            extraDataSourceRegistry.put(structureName.toUpperCase(), targetFile);
            extraDataSourceRegistry.put(structureName.toLowerCase(), targetFile);

            // Also register by filename without extension
            String baseFilename = pdbFile.getName();
            int dotIndex = baseFilename.lastIndexOf('.');
            if (dotIndex > 0) {
                String baseName = baseFilename.substring(0, dotIndex);
                extraDataSourceRegistry.put(baseName, targetFile);
                extraDataSourceRegistry.put(baseName.toUpperCase(), targetFile);
            }

            log.info("Registered source for structure: " + structureName + " -> " + targetFile);

        } catch (IOException e) {
            log.error("Failed to copy PDB file " + pdbFile + " to import directory: " + e.getMessage());
        }
    }

    /**
     * NEW: Gets the registered PDB file for a given structure name.
     *
     * This is the authoritative source during workspace loading. The
     * extraDataSourceRegistry is populated during loadExtraData() and contains
     * the actual PDB files extracted from the workspace.
     *
     * This method is used by NMAController during workspace loading to obtain
     * the structure file for correlation cache key generation without
     * triggering expensive file searches.
     *
     * @param structureName The structure name to lookup
     * @return The registered File, or null if not found
     */
    public File getRegisteredSourceForStructure(String structureName) {
        if (structureName == null || structureName.trim().isEmpty()) {
            return null;
        }

        // Try exact match first
        File file = extraDataSourceRegistry.get(structureName);
        if (file != null && file.exists()) {
            log.debug("Found registered source for '" + structureName + "' (exact match): "
                    + file.getAbsolutePath());
            return file;
        }

        // Try uppercase variation (common in registry)
        file = extraDataSourceRegistry.get(structureName.toUpperCase());
        if (file != null && file.exists()) {
            log.debug("Found registered source for '" + structureName + "' (uppercase): "
                    + file.getAbsolutePath());
            return file;
        }

        // Try lowercase variation
        file = extraDataSourceRegistry.get(structureName.toLowerCase());
        if (file != null && file.exists()) {
            log.debug("Found registered source for '" + structureName + "' (lowercase): "
                    + file.getAbsolutePath());
            return file;
        }

        // Try filename-based lookup (registered by filename without extension)
        file = fileNameSourceRegistry.get(structureName);
        if (file != null && file.exists()) {
            log.debug("Found registered source for '" + structureName + "' (filename registry): "
                    + file.getAbsolutePath());
            return file;
        }

        log.debug("No registered source found for structure: " + structureName);
        return null;
    }

    private void moveDirectory(File dirFrom, File dirTo) throws Exception {
        if (dirFrom.isDirectory()) {
            dirTo.mkdir();
            for (File f : dirFrom.listFiles()) {
                moveDirectory(f, new File(dirTo, f.getName()));
            }
        } else {
            Files.move(dirFrom.toPath(), dirTo.toPath());
        }
    }

}
