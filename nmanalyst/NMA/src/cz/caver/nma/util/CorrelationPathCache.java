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
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import org.openide.util.Lookup;

/**
 * Cache for storing and retrieving correlation file paths. This helps optimize
 * repeated workspace loading by remembering which correlation files were
 * successfully used previously.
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
     * Generates a cache key for a workspace file and structure name.
     */
    public static String generateCacheKey(File StructureFile, String structureName) {
        if (StructureFile == null || !StructureFile.exists() || structureName == null) {
            return null;
        }

        try {
            // Generate a partial hash of the workspace file for better identification
            byte[] buffer = new byte[8192]; // Read first 8KB for hash
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            try (FileInputStream fis = new FileInputStream(StructureFile)) {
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

            return structureName + "_" + sb.toString();

        } catch (NoSuchAlgorithmException | IOException e) {
            LOG.warn("Failed to generate cache key: " + e.getMessage());
            // Fallback to a simpler key
            return structureName + "_" + StructureFile.getName() + "_" + StructureFile.length();
        }
    }

    /**
     * Gets a cached correlation file path.
     *
     * @param structure The structure object
     * @return The cached correlation file path, or null if not in cache
     */
    public static String getCachedPath(Structure structure) {
        if (!initialized) {
            initialize();
        }

        if (structure == null) {
            return null;
        }

        File structureFile = null;
        if (structureFileCache.get(structure.getName()) == null) {
            structureFile = Lookup.getDefault().lookup(WorkspaceControllerImpl.class).findOriginalPdbFile(structure.getName());
            structureFileCache.put(structure.getName(), structureFile);
        } else {
            structureFile = structureFileCache.get(structure.getName());
        }

        String key = generateCacheKey(structureFile, structure.getName());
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
        }

        return cachedPath;
    }

    /**
     * Stores a correlation file path in the cache.
     *
     * @param structureName The structure name
     * @param correlationFilePath The correlation file path to cache
     */
    public static void cachePath(Structure structure, String correlationFilePath) {
        if (!initialized) {
            initialize();
        }

        File structureFile = null;
        if (structureFileCache.get(structure.getName()) == null) {
            structureFile = Lookup.getDefault().lookup(WorkspaceControllerImpl.class).findOriginalPdbFile(structure.getName());
            structureFileCache.put(structure.getName(), structureFile);
        } else {
            structureFile = structureFileCache.get(structure.getName());
        }
        String key = generateCacheKey(structureFile, structure.getName());
        if (key == null || correlationFilePath == null) {
            return;
        }

        pathCache.put(key, correlationFilePath);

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
}
