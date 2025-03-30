package com.caversoft.loader.util;

import java.io.File;
import java.util.Optional;

/**
 * Interface for resolving file paths across different platforms.
 * Implementations should handle platform-specific path transformations and
 * provide robust fallback mechanisms.
 */
public interface PathResolver {

    /**
     * Attempts to resolve a file path across platforms with multiple
     * strategies.
     *
     * @param originalPath The original file path (possibly from another OS)
     * @param relativePath The relative path (if available) for fallback
     * @param fileType The type of file being resolved (e.g., "nma", "corr")
     * @param structureName The name of the structure for context
     * @return An Optional containing the resolved File if successful, empty
     * otherwise
     */
    Optional<File> resolveFilePath(File originalPath, String relativePath, String fileType, String structureName);

    /**
     * Resolves a computation directory across platforms.
     *
     * @param originalDirectory The original directory path
     * @param relativePath The relative directory path (if available)
     * @param structureName The name of the structure
     * @return An Optional containing the resolved directory if successful,
     * empty otherwise
     */
    Optional<File> resolveComputationDirectory(File originalDirectory, String relativePath, String structureName);

    /**
     * Creates a relative path from a given file to a base directory.
     *
     * @param file The file or directory for which to create a relative path
     * @return The relative path string, or null if it couldn't be calculated
     */
    String createRelativePath(File file);

    /**
     * Gets the appropriate path separator for the current platform.
     *
     * @return The path separator character
     */
    String getPathSeparator();

    /**
     * Identifies if the given path is in Windows format.
     *
     * @param path The path to check
     * @return true if the path is in Windows format
     */
    boolean isWindowsPath(String path);

    /**
     * Identifies if the given path is in macOS/Unix format.
     *
     * @param path The path to check
     * @return true if the path is in macOS/Unix format
     */
    boolean isMacOSPath(String path);
}
