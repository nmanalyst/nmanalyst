package cz.caver.nma.util;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import cz.caver.workspace.impl.WorkspaceControllerImpl;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import org.openide.util.Lookup;

/**
 * Cache for storing and retrieving correlation file paths. This helps optimize
 * repeated workspace loading by remembering which correlation files were
 * successfully used previously.
 *
 * IMPORTANT: Cache keys now include chain information to ensure correct cache
 * behavior when computing correlations for different chain selections of the
 * same structure.
 */
public class CorrelationPathCache {

    private static final Log LOG = new Log(Functions.class);
    private static final String CACHE_FILENAME = "correlation_path_cache.properties";

    // In-memory cache
    private static final Map<String, String> pathCache = new ConcurrentHashMap<>();
    private static boolean initialized = false;

    private static final Map<String, File> structureFileCache = new ConcurrentHashMap<>();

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
            // Generate a partial hash of the workspace file for better identification
            byte[] buffer = new byte[8192]; // Read first 8KB for hash
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            try (FileInputStream fis = new FileInputStream(structureFile)) {
                int bytesRead = fis.read(buffer);
                if (bytesRead > 0) {
                    digest.update(buffer, 0, bytesRead);
                }
            }

            byte[] hashBytes = digest.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }

            // Build cache key with chain information
            String baseKey = structureName + "_" + sb.toString();
            String chainSuffix = ChainKeyHelper.getSortedChainKeySuffix(chains);

            String finalKey = baseKey + chainSuffix;

            // Log for debugging
            LOG.debug("Generated cache key: " + finalKey
                    + " (structure: " + structureName
                    + ", chains: " + ChainKeyHelper.getSortedChainKey(chains) + ")");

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
     * Gets a cached correlation file path.
     *
     * CRITICAL CHANGE: Now requires chain information to generate the correct
     * cache key.
     *
     * @param structure The structure object
     * @param chains The chain identifiers used in the computation
     * @return The cached correlation file path, or null if not in cache
     */
    public static String getCachedPath(Structure structure, List<String> chains) {
        if (!initialized) {
            initialize();
        }

        if (structure == null) {
            return null;
        }

        File structureFile = null;
        if (structureFileCache.get(structure.getName()) == null) {
            structureFile = Lookup.getDefault().lookup(WorkspaceControllerImpl.class)
                    .findOriginalPdbFile(structure.getName());
            structureFileCache.put(structure.getName(), structureFile);
        } else {
            structureFile = structureFileCache.get(structure.getName());
        }

        String key = generateCacheKey(structureFile, structure.getName(), chains);
        if (key == null) {
            return null;
        }

        String cachedPath = pathCache.get(key);
        if (cachedPath != null) {
            // Verify that the file still exists
            File cachedFile = new File(cachedPath);
            if (!cachedFile.exists()) {
                LOG.info("Cached correlation file no longer exists: " + cachedPath);
                pathCache.remove(key);
                return null;
            }

            LOG.info("Cache HIT for structure " + structure.getName()
                    + " with chains " + ChainKeyHelper.getSortedChainKey(chains));
        } else {
            LOG.info("Cache MISS for structure " + structure.getName()
                    + " with chains " + ChainKeyHelper.getSortedChainKey(chains));
        }

        return cachedPath;
    }

    /**
     * Stores a correlation file path in the cache.
     *
     * CRITICAL CHANGE: Now requires chain information to generate the correct
     * cache key.
     *
     * @param structure The structure object
     * @param correlationFilePath The correlation file path to cache
     * @param chains The chain identifiers used in the computation
     */
    public static void cachePath(Structure structure, String correlationFilePath, List<String> chains) {
        if (!initialized) {
            initialize();
        }

        File structureFile = null;
        if (structureFileCache.get(structure.getName()) == null) {
            structureFile = Lookup.getDefault().lookup(WorkspaceControllerImpl.class)
                    .findOriginalPdbFile(structure.getName());
            structureFileCache.put(structure.getName(), structureFile);
        } else {
            structureFile = structureFileCache.get(structure.getName());
        }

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

        File structureFile = structureFileCache.get(structure.getName());
        if (structureFile == null) {
            structureFile = Lookup.getDefault().lookup(WorkspaceControllerImpl.class)
                    .findOriginalPdbFile(structure.getName());
        }

        String key = generateCacheKey(structureFile, structure.getName(), chains);
        if (key != null) {
            pathCache.remove(key);
            LOG.info("Cleared cache for structure " + structure.getName()
                    + " with chains " + ChainKeyHelper.getSortedChainKey(chains));
            saveCache();
        }
    }
}
