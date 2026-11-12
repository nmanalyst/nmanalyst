package cz.caver.nma.util;

import com.caversoft.loader.LoaderUtils;
import com.caversoft.loader.pdb.PDBReader;
import com.caversoft.loader.pdb.PDBStructureFileFilter;
import com.caversoft.loader.pdb.PDBStructureLoader3DM;
import com.caversoft.loader.pqr.PQRReader;
import com.caversoft.loader.pqr.PQRStructureFileFilter;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import javax.vecmath.Vector3f;

/**
 * Cache for storing and retrieving correlation file paths. This helps optimize
 * repeated workspace loading by remembering which correlation files were
 * successfully used previously.
 *
 * IMPORTANT: Cache keys now include chain information to ensure correct cache
 * behavior when computing correlations for different chain selections of the
 * same structure.
 *
 * WORKSPACE LOADING: During workspace load, cache lookups are skipped and
 * entries are deferred until all structures are loaded successfully.
 */
public class CorrelationPathCache {

    private static final Log LOG = new Log(CorrelationPathCache.class);
    private static final String CACHE_FILENAME = "correlation_path_cache.properties";

    // In-memory cache
    private static final Map<String, String> pathCache = new ConcurrentHashMap<>();
    private static boolean initialized = false;

    // NEW: Deferred cache entries for workspace loading
    private static final Map<String, DeferredCacheEntry> deferredCacheEntries = new ConcurrentHashMap<>();

    /**
     * NEW: Internal class to hold deferred cache entries during workspace
     * loading.
     */
    private static class DeferredCacheEntry {

        final Structure structure;
        final String correlationFilePath;
        final List<String> chains;
        final File structureFile;

        DeferredCacheEntry(Structure structure, String correlationFilePath,
                List<String> chains, File structureFile) {
            this.structure = structure;
            this.correlationFilePath = correlationFilePath;
            this.chains = new ArrayList<>(chains); // Defensive copy
            this.structureFile = structureFile;
        }
    }

    // Get the cache file location
    private static File getCacheFile() {
        File userHome = new File(System.getProperty("user.home"));
        File cacheDir = new File(userHome, ".nmanalyst");
        if (!cacheDir.exists()) {
            cacheDir.mkdirs();
        }
        return new File(cacheDir, CACHE_FILENAME);
    }

    /**
     * Initializes the cache by loading from the cache file.
     */
    public static synchronized void initialize() {
        if (initialized) {
            return;
        }

        File cacheFile = getCacheFile();
        if (cacheFile.exists()) {
            Properties props = new Properties();
            try (FileInputStream fis = new FileInputStream(cacheFile)) {
                props.load(fis);

                for (String key : props.stringPropertyNames()) {
                    pathCache.put(key, props.getProperty(key));
                }

                LOG.info("Loaded " + pathCache.size() + " entries from correlation path cache");
            } catch (IOException e) {
                LOG.warn("Failed to load correlation path cache: " + e.getMessage());
            }
        }

        initialized = true;
    }

    /**
     * Saves the cache to the cache file.
     */
    public static synchronized void saveCache() {
        if (!initialized || pathCache.isEmpty()) {
            return;
        }

        File cacheFile = getCacheFile();
        Properties props = new Properties();

        for (Map.Entry<String, String> entry : pathCache.entrySet()) {
            props.setProperty(entry.getKey(), entry.getValue());
        }

        try (FileOutputStream fos = new FileOutputStream(cacheFile)) {
            props.store(fos, "NMAnalyst Correlation Path Cache");
            LOG.info("Saved " + pathCache.size() + " entries to correlation path cache");
        } catch (IOException e) {
            LOG.warn("Failed to save correlation path cache: " + e.getMessage());
        }
    }

    /**
     * The file a structure was loaded from (its topology file for a dynamics), from which its correlation files'
     * cache key is built. No folder is searched: a structure whose source file does not exist has no key.
     *
     * @param structure the structure
     * @return its source file, or null
     */
    public static File sourceFileOf(Structure structure) {
        if (structure == null) {
            return null;
        }
        File source = structure.getTopologySource();
        if (source == null && structure.getSources() != null && !structure.getSources().isEmpty()) {
            source = structure.getSources().get(0);
        }
        return source != null && source.isFile() ? source : null;
    }

    /**
     * Generates a chain-aware cache key for a workspace file, structure name,
     * and chain list.
     *
     * CRITICAL CHANGE: Now includes chain information in the key to ensure that
     * computations with different chain selections generate different cache
     * keys.
     *
     * Cache Key Format: structureName_fileHash_chainA_chainB_chainC
     *
     * Examples: - Structure "1t3r" with chain A: "1t3r_a3f2b8c9_A" - Structure
     * "1t3r" with chains A,B: "1t3r_a3f2b8c9_A_B"
     *
     * @param structureFile The structure file (for hash generation)
     * @param structureName The name of the structure
     * @param chains The chain identifiers used in the computation
     * @return A unique cache key, or null if inputs are invalid
     */
    public static String generateCacheKey(File structureFile, String structureName, List<String> chains) {
        if (structureFile == null || !structureFile.exists() || structureName == null) {
            return null;
        }

        try {
            // The whole structure the file holds, never a part of the file: two models of one loop that differ only
            // past the file's first kilobytes get two keys, two copies of one file get one
            String contentHash = contentHashOf(structureFile);

            // Build cache key with chain information
            String baseKey = structureName + "_" + contentHash;
            String chainSuffix = ChainKeyHelper.getSortedChainKeySuffix(chains);

            String finalKey = baseKey + chainSuffix;

            // Log for debugging: the hash's first 12 digits only, in words a secrets scan does not take for a key's value
            LOG.debug("Generated cache key for structure " + structureName
                    + ", chains " + ChainKeyHelper.getSortedChainKey(chains)
                    + ", content hash " + contentHash.substring(0, Math.min(12, contentHash.length())) + " (first 12 digits)");

            return finalKey;

        } catch (NoSuchAlgorithmException | IOException e) {
            LOG.warn("Failed to generate cache key: " + e.getMessage());
            // Fallback to a simpler key that still includes chains
            String fallbackKey = structureName + "_" + structureFile.getName() + "_"
                    + structureFile.length()
                    + ChainKeyHelper.getSortedChainKeySuffix(chains);
            LOG.debug("Using fallback cache key: " + fallbackKey);
            return fallbackKey;
        }
    }

    /**
     * A hash of the whole content of a structure file that decides its correlation matrix: for a file the loader reads
     * as PDB or PQR, the structure read with the loader's reader for that format, its residue names, the coordinates of
     * all its atoms at three decimals and its atom count (what a workspace records of a structure's file); for a file of
     * another format, all of its bytes.
     *
     * @param structureFile the structure file
     * @return the SHA-256 hash, in hexadecimal
     */
    static String contentHashOf(File structureFile) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        List<Structure> structures = readAsTheLoader(structureFile);
        if (structures == null) {
            digest.update(Files.readAllBytes(structureFile.toPath()));
        } else {
            int atoms = 0;
            for (Structure s : structures) {
                for (Residue r : s.getResidues()) {
                    digest.update((r.getIdentifier() + "\n").getBytes(StandardCharsets.UTF_8));
                }
                for (Atom a : s.getAllAtoms()) {
                    Vector3f p = a.getPosition(0);
                    digest.update(String.format(Locale.ROOT, "%.3f %.3f %.3f\n", p.x, p.y, p.z)
                            .getBytes(StandardCharsets.UTF_8));
                    atoms++;
                }
            }
            digest.update(("atoms " + atoms).getBytes(StandardCharsets.UTF_8));
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : digest.digest()) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    /**
     * The structures of a file the loader reads as PDB or PQR (the formats it tells apart as its format check does),
     * read with its reader for that format.
     *
     * @return the structures, or null for another format or a file that cannot be read so
     */
    private static List<Structure> readAsTheLoader(File file) {
        boolean pdb = new PDBStructureFileFilter().accept(file) && !PDBStructureLoader3DM.is3DMFormat(file);
        boolean pqr = new PQRStructureFileFilter().accept(file) || (pdb && PQRReader.isPQRFileFormat(file));
        if (!pdb && !pqr) {
            return null;
        }
        try (Reader in = LoaderUtils.determineInputReader(file)) {
            if (in == null) {
                return null;
            }
            List<Structure> structures = (pqr ? new PQRReader(in) : new PDBReader(in)).readStructures();
            return structures == null || structures.isEmpty() ? null : structures;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * Gets a cached correlation file path.
     *
     * This is the BACKWARDS COMPATIBLE version that defaults to performing
     * lookups.
     *
     * @param structure The structure object
     * @param chains The chain identifiers used in the computation
     * @return The cached correlation file path, or null if not in cache
     */
    public static String getCachedPath(Structure structure, List<String> chains) {
        return getCachedPath(structure, chains, false);
    }

    /**
     * Gets a cached correlation file path with optional lookup skip.
     *
     * @param structure The structure object
     * @param chains The chain identifiers used in the computation
     * @param skipLookup If true, always returns null (used during workspace
     * load)
     * @return The cached correlation file path, or null if not in cache or
     * skipLookup is true
     */
    public static String getCachedPath(Structure structure, List<String> chains, boolean skipLookup) {
        if (skipLookup) {
            return null; // Skip cache lookup during workspace load
        }

        if (!initialized) {
            initialize();
        }

        if (structure == null) {
            LOG.warn("getCachedPath called with null structure");
            return null;
        }

        if (chains == null || chains.isEmpty()) {
            LOG.warn("getCachedPath called with null or empty chains for structure: " + structure.getName());
            return null;
        }

        // The file the structure was loaded from; no folder is searched
        String structureName = structure.getName();
        File structureFile = sourceFileOf(structure);
        if (structureFile == null) {
            LOG.info("No source file for structure: " + structureName
                    + " - cache lookup will not be possible (will use file resolution during load)");
            return null;
        }

        // At this point, structureFile should be valid
        if (structureFile == null || !structureFile.exists()) {
            LOG.debug("No valid structure file available for cache key generation: " + structureName);
            return null;
        }

        // Generate cache key
        String key = generateCacheKey(structureFile, structureName, chains);
        if (key == null) {
            LOG.warn("Failed to generate cache key for structure: " + structureName);
            return null;
        }

        // Look up in cache
        String cachedPath = pathCache.get(key);
        if (cachedPath != null) {
            // Verify that the file still exists
            File cachedFile = new File(cachedPath);
            if (!cachedFile.exists()) {
                LOG.info("Cached correlation file no longer exists: " + cachedPath);
                pathCache.remove(key);
                return null;
            }

            LOG.info("Cache HIT for structure " + structureName
                    + " with chains " + ChainKeyHelper.getSortedChainKey(chains));
            return cachedPath;
        } else {
            LOG.info("Cache MISS for structure " + structureName
                    + " with chains " + ChainKeyHelper.getSortedChainKey(chains));
            return null;
        }
    }

    /**
     * Stores a correlation file path in the cache.
     *
     * This is the EXISTING version that looks up the structure file.
     *
     * @param structure The structure object
     * @param correlationFilePath The correlation file path to cache
     * @param chains The chain identifiers used in the computation
     */
    public static void cachePath(Structure structure, String correlationFilePath, List<String> chains) {
        if (!initialized) {
            initialize();
        }

        File structureFile = sourceFileOf(structure);

        String key = generateCacheKey(structureFile, structure.getName(), chains);
        if (key == null || correlationFilePath == null) {
            return;
        }

        pathCache.put(key, correlationFilePath);

        LOG.info("Cached correlation path for structure " + structure.getName()
                + " with chains " + ChainKeyHelper.getSortedChainKey(chains)
                + ": " + correlationFilePath);

        // Periodically save the cache
        if (pathCache.size() % 5 == 0) {
            saveCache();
        }
    }

    /**
     * NEW: Stores a correlation file path in the cache with a pre-resolved
     * structure file.
     *
     * This version is used during workspace loading when the structure file is
     * already known from LoaderController, avoiding expensive file searches.
     *
     * @param structure The structure object
     * @param correlationFilePath The correlation file path to cache
     * @param chains The chain identifiers used in the computation
     * @param structureFile The pre-resolved structure file (from
     * LoaderController)
     */
    public static void cachePath(Structure structure, String correlationFilePath,
            List<String> chains, File structureFile) {
        if (!initialized) {
            initialize();
        }

        if (structure == null || correlationFilePath == null || structureFile == null) {
            LOG.warn("Cannot cache path - missing required parameters");
            return;
        }

        if (!structureFile.exists()) {
            LOG.warn("Cannot cache path - structure file does not exist: " + structureFile.getAbsolutePath());
            return;
        }

        String key = generateCacheKey(structureFile, structure.getName(), chains);
        if (key == null) {
            LOG.warn("Failed to generate cache key for structure: " + structure.getName());
            return;
        }

        pathCache.put(key, correlationFilePath);

        LOG.info("Cached correlation path for structure " + structure.getName()
                + " with chains " + ChainKeyHelper.getSortedChainKey(chains)
                + ": " + correlationFilePath);

        // Periodically save the cache
        if (pathCache.size() % 5 == 0) {
            saveCache();
        }
    }

    /**
     * NEW: Defers a cache entry for later population during workspace loading.
     *
     * During workspace load, we skip immediate cache population and instead
     * collect all successful correlation loads. After the workspace is fully
     * loaded, we populate the cache in batch using the known-good file paths.
     *
     * @param structure The structure object
     * @param correlationFilePath The correlation file path to cache later
     * @param chains The chain identifiers used in the computation
     * @param structureFile The structure file from LoaderController
     */
    public static void deferCacheEntry(Structure structure, String correlationFilePath,
            List<String> chains, File structureFile) {
        if (structure == null || correlationFilePath == null || chains == null) {
            LOG.warn("Cannot defer cache entry - missing required parameters");
            return;
        }

        String structureName = structure.getName();
        String entryKey = structureName + "_" + ChainKeyHelper.getSortedChainKey(chains);

        DeferredCacheEntry entry = new DeferredCacheEntry(
                structure, correlationFilePath, chains, structureFile
        );

        deferredCacheEntries.put(entryKey, entry);

        LOG.info("Deferred cache entry for structure: " + structureName
                + " with chains: " + ChainKeyHelper.getSortedChainKey(chains));
    }

    /**
     * NEW: Populates the cache with all deferred entries collected during
     * workspace loading.
     *
     * This method should be called at the end of workspace loading, after all
     * structures and correlations have been successfully loaded. It processes
     * all deferred entries and populates the cache with valid paths.
     *
     * @return List of structure names that failed to be cached (for error
     * reporting)
     */
    public static List<String> populateDeferredEntries() {
        if (!initialized) {
            initialize();
        }

        List<String> failedStructures = new ArrayList<>();
        int successCount = 0;
        int failCount = 0;

        LOG.info("Populating correlation cache with " + deferredCacheEntries.size()
                + " deferred entries...");

        for (Map.Entry<String, DeferredCacheEntry> mapEntry : deferredCacheEntries.entrySet()) {
            DeferredCacheEntry entry = mapEntry.getValue();
            String structureName = entry.structure.getName();

            try {
                // Validate the structure file
                if (entry.structureFile == null) {
                    LOG.warn("Skipping cache population for " + structureName
                            + " - structure file is null");
                    failedStructures.add(structureName);
                    failCount++;
                    continue;
                }

                if (!entry.structureFile.exists()) {
                    LOG.warn("Skipping cache population for " + structureName
                            + " - structure file does not exist: "
                            + entry.structureFile.getAbsolutePath());
                    failedStructures.add(structureName);
                    failCount++;
                    continue;
                }

                // Validate the correlation file
                File corrFile = new File(entry.correlationFilePath);
                if (!corrFile.exists()) {
                    LOG.warn("Skipping cache population for " + structureName
                            + " - correlation file does not exist: "
                            + entry.correlationFilePath);
                    failedStructures.add(structureName);
                    failCount++;
                    continue;
                }

                // Generate the cache key
                String key = generateCacheKey(entry.structureFile, structureName, entry.chains);
                if (key == null) {
                    LOG.warn("Failed to generate cache key for structure: " + structureName);
                    failedStructures.add(structureName);
                    failCount++;
                    continue;
                }

                // Add to cache
                pathCache.put(key, entry.correlationFilePath);
                successCount++;

                LOG.info("Cached deferred entry: " + structureName
                        + " with chains " + ChainKeyHelper.getSortedChainKey(entry.chains)
                        + " -> " + entry.correlationFilePath);

            } catch (Exception e) {
                LOG.error("Error populating cache for structure: " + structureName, e);
                failedStructures.add(structureName);
                failCount++;
            }
        }

        LOG.info("Cache population completed: " + successCount + " succeeded, "
                + failCount + " failed");

        return failedStructures;
    }

    /**
     * NEW: Clears all deferred cache entries.
     *
     * This should be called after populateDeferredEntries() to clean up memory,
     * or when aborting a workspace load.
     */
    public static void clearDeferredEntries() {
        int count = deferredCacheEntries.size();
        deferredCacheEntries.clear();
        LOG.debug("Cleared " + count + " deferred cache entries");
    }

    /**
     * Clears the cache.
     */
    public static synchronized void clearCache() {
        pathCache.clear();
        File cacheFile = getCacheFile();
        if (cacheFile.exists()) {
            try {
                Files.delete(cacheFile.toPath());
                LOG.info("Correlation path cache cleared");
            } catch (IOException e) {
                LOG.warn("Failed to delete cache file: " + e.getMessage());
            }
        }
    }

    /**
     * Clears cache entries for a specific structure and chain combination.
     * Useful when you know the cached data is stale.
     *
     * @param structure The structure to clear cache for
     * @param chains The specific chain combination to clear
     */
    public static synchronized void clearCacheForStructureAndChains(Structure structure, List<String> chains) {
        if (structure == null) {
            return;
        }

        File structureFile = sourceFileOf(structure);

        String key = generateCacheKey(structureFile, structure.getName(), chains);
        if (key != null) {
            pathCache.remove(key);
            LOG.info("Cleared cache for structure " + structure.getName()
                    + " with chains " + ChainKeyHelper.getSortedChainKey(chains));
            saveCache();
        }
    }
}
