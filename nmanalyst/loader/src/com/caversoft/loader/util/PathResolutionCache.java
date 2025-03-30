package com.caversoft.loader.util;

import java.io.File;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cache for path resolution results to improve performance for repeated
 * lookups. This is particularly important during workspace loading where the
 * same paths may be resolved multiple times.
 */
public class PathResolutionCache {

    // Path resolution cache map: originalPath -> resolvedPath
    private final Map<String, Optional<File>> filePathCache = new ConcurrentHashMap<>();

    // Directory resolution cache map: originalDir -> resolvedDir
    private final Map<String, Optional<File>> directoryCache = new ConcurrentHashMap<>();

    // Cache for files by type: directory+fileType+structureName -> file
    private final Map<String, Optional<File>> fileByTypeCache = new ConcurrentHashMap<>();

    /**
     * Gets a cached file path resolution result.
     *
     * @param originalPath The original path
     * @param fileType The file type
     * @param structureName The structure name
     * @return The cached resolution result, or empty if not in cache
     */
    public Optional<Optional<File>> getCachedFilePath(String originalPath, String fileType, String structureName) {
        String cacheKey = createFilePathCacheKey(originalPath, fileType, structureName);
        return Optional.ofNullable(filePathCache.get(cacheKey));
    }

    /**
     * Caches a file path resolution result.
     *
     * @param originalPath The original path
     * @param fileType The file type
     * @param structureName The structure name
     * @param resolvedPath The resolved path
     */
    public void cacheFilePath(String originalPath, String fileType, String structureName, Optional<File> resolvedPath) {
        String cacheKey = createFilePathCacheKey(originalPath, fileType, structureName);
        filePathCache.put(cacheKey, resolvedPath);
    }

    /**
     * Gets a cached directory resolution result.
     *
     * @param originalDirectory The original directory
     * @param structureName The structure name
     * @return The cached resolution result, or empty if not in cache
     */
    public Optional<Optional<File>> getCachedDirectory(String originalDirectory, String structureName) {
        String cacheKey = createDirectoryCacheKey(originalDirectory, structureName);
        return Optional.ofNullable(directoryCache.get(cacheKey));
    }

    /**
     * Caches a directory resolution result.
     *
     * @param originalDirectory The original directory
     * @param structureName The structure name
     * @param resolvedDirectory The resolved directory
     */
    public void cacheDirectory(String originalDirectory, String structureName, Optional<File> resolvedDirectory) {
        String cacheKey = createDirectoryCacheKey(originalDirectory, structureName);
        directoryCache.put(cacheKey, resolvedDirectory);
    }

    /**
     * Gets a cached file-by-type lookup result.
     *
     * @param directory The directory
     * @param fileType The file type
     * @param structureName The structure name
     * @return The cached lookup result, or empty if not in cache
     */
    public Optional<Optional<File>> getCachedFileByType(String directory, String fileType, String structureName) {
        String cacheKey = createFileByTypeCacheKey(directory, fileType, structureName);
        return Optional.ofNullable(fileByTypeCache.get(cacheKey));
    }

    /**
     * Caches a file-by-type lookup result.
     *
     * @param directory The directory
     * @param fileType The file type
     * @param structureName The structure name
     * @param file The found file
     */
    public void cacheFileByType(String directory, String fileType, String structureName, Optional<File> file) {
        String cacheKey = createFileByTypeCacheKey(directory, fileType, structureName);
        fileByTypeCache.put(cacheKey, file);
    }

    /**
     * Clears all caches.
     */
    public void clearAll() {
        filePathCache.clear();
        directoryCache.clear();
        fileByTypeCache.clear();
    }

    /**
     * Creates a cache key for file path resolution.
     */
    private String createFilePathCacheKey(String originalPath, String fileType, String structureName) {
        return "file:" + originalPath + ":" + fileType + ":" + structureName;
    }

    /**
     * Creates a cache key for directory resolution.
     */
    private String createDirectoryCacheKey(String originalDirectory, String structureName) {
        return "dir:" + originalDirectory + ":" + structureName;
    }

    /**
     * Creates a cache key for file-by-type lookups.
     */
    private String createFileByTypeCacheKey(String directory, String fileType, String structureName) {
        return "fileByType:" + directory + ":" + fileType + ":" + structureName;
    }
}
