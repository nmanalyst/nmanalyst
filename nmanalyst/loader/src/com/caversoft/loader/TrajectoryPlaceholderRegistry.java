package com.caversoft.loader;

import com.caversoft.loader.util.CrossPlatformPathResolver;
import com.caversoft.loader.util.PathResolverFactory;
import com.caversoft.loader.util.PathSanitizer;
import com.caversoft.log.Log;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry for tracking trajectory placeholder files and source patterns with
 * cross-platform support
 */
public class TrajectoryPlaceholderRegistry {

    public static final String PLACEHOLDER_MARKER = "TRAJECTORY_PLACEHOLDER";
    private static final Log LOG = new Log(TrajectoryPlaceholderRegistry.class);

    private static TrajectoryPlaceholderRegistry instance;

    private final Map<String, String> sourcePatternsByStructureName = new ConcurrentHashMap<>();
    private final Set<String> placeholderPaths = Collections.synchronizedSet(new HashSet<>());

    private final Map<String, Float> amplitudesByStructureName = new ConcurrentHashMap<>();

    private final Map<String, Map<String, String>> externalProperties = new ConcurrentHashMap<>();

    private final Map<String, List<File>> placeholderFilesByStructureName = new ConcurrentHashMap<>();
    private final Set<String> registeredStructureNames = Collections.synchronizedSet(new HashSet<>());
    private final Map<String, Object> loadedStructures = new ConcurrentHashMap<>();

    // New fields for cross-platform support
    private final Map<String, String> platformIndependentSourcePatterns = new ConcurrentHashMap<>();

    private TrajectoryPlaceholderRegistry() {
        // Private constructor
    }

    public static synchronized TrajectoryPlaceholderRegistry getInstance() {
        if (instance == null) {
            instance = new TrajectoryPlaceholderRegistry();
        }
        return instance;
    }

    /**
     * Check if a structure is registered in the registry
     */
    public boolean hasRegisteredStructure(String structureName) {
        return structureName != null
                && (registeredStructureNames.contains(structureName)
                || sourcePatternsByStructureName.containsKey(structureName));
    }

    /**
     * Register placeholder files for a structure
     */
    public void registerPlaceholderFiles(String structureName, List<File> placeholderFiles) {
        if (structureName == null || placeholderFiles == null) {
            return;
        }

        // Store files in registry
        placeholderFilesByStructureName.put(structureName, new ArrayList<>(placeholderFiles));

        // Mark each file as a placeholder in the registry
        for (File file : placeholderFiles) {
            String normalizedPath = normalizePath(file.getAbsolutePath());
            placeholderPaths.add(normalizedPath);
            LOG.debug("Registering placeholder file: " + normalizedPath);
        }

        // Mark structure as registered
        registeredStructureNames.add(structureName);

        LOG.debug("Registering " + placeholderFiles.size() + " placeholder files for " + structureName);
    }

     public boolean isPlaceholderStructure(String structureName) {
    return placeholderFilesByStructureName.containsKey(structureName);
 }
    
    /**
     * Get placeholder files for a structure
     */
    public List<File> getPlaceholderFiles(String structureName) {
        List<File> files = placeholderFilesByStructureName.get(structureName);
        if (files != null) {
            return new ArrayList<>(files);  // Return a copy to prevent modification
        }
        return null;
    }

    /**
     * Mark a structure as loaded
     */
    public void markStructureLoaded(String structureName, Object structure) {
        if (structureName != null && structure != null) {
            loadedStructures.put(structureName, structure);
            LOG.debug("Marked structure as loaded: " + structureName);
        }
    }

    /**
     * Clear the registry
     */
    public void clear() {
        sourcePatternsByStructureName.clear();
        placeholderPaths.clear();
        placeholderFilesByStructureName.clear();
        registeredStructureNames.clear();
        loadedStructures.clear();
        platformIndependentSourcePatterns.clear();
        LOG.info("Cleared trajectory placeholder registry");
    }

    /**
     * Register a source pattern for a structure's trajectory with
     * cross-platform support
     */
    public void registerSourcePattern(String structureName, String sourcePattern) {
        if (sourcePattern == null) {
            return;
        }

        LOG.debug("Registering source pattern for " + structureName + ": " + sourcePattern);

        // Store the original pattern
        sourcePatternsByStructureName.put(structureName, sourcePattern);

        // Also store a platform-independent version
        String normalized = normalizePath(sourcePattern);
        platformIndependentSourcePatterns.put(structureName, normalized);

        LOG.debug("Normalized source pattern: " + normalized);
    }

    /**
     * Register the PDB file for a structure's trajectory
     */
    public void registerPdbFile(String structureName, File pdbFile) {
        if (pdbFile != null && pdbFile.exists()) {
            String pdbPath = pdbFile.getAbsolutePath();
            LOG.debug("Registering original PDB file for " + structureName + ": " + pdbPath);

            // Store this as a special type of source pattern
            Map<String, String> properties = externalProperties.computeIfAbsent(
                    structureName, k -> new HashMap<>());

            // Store both original and normalized path
            properties.put("ORIGINAL_PDB_PATH", pdbPath);
            properties.put("NORMALIZED_PDB_PATH", normalizePath(pdbPath));
        }
    }

    /**
     * Get the original PDB file for a structure with cross-platform support
     */
    public File getOriginalPdbFile(String structureName) {
        // Try getting from properties first
        Map<String, String> properties = externalProperties.get(structureName);
        if (properties != null) {
            // Try current platform path first
            String path = properties.get("ORIGINAL_PDB_PATH");
            if (path != null && !path.isEmpty()) {
                File file = new File(path);
                if (file.exists()) {
                    return file;
                }
            }

            // Try normalized path next
            String normalizedPath = properties.get("NORMALIZED_PDB_PATH");
            if (normalizedPath != null && !normalizedPath.isEmpty()) {
                // Try to convert to current platform path
                String platformPath = convertToPlatformPath(normalizedPath);
                if (platformPath != null) {
                    File file = new File(platformPath);
                    if (file.exists()) {
                        return file;
                    }
                }
            }
        }

        // Try to derive from source pattern
        File file = findPdbFromSourcePattern(structureName);
        if (file != null && file.exists()) {
            return file;
        }

        // Use CrossPlatformPathResolver as a last resort
        try {
            String baseFileName = structureName + ".pdb";
            CrossPlatformPathResolver resolver
                    = (CrossPlatformPathResolver) PathResolverFactory.getInstance();

            return resolver.findFileByName(baseFileName, structureName)
                    .orElse(null);
        } catch (Exception e) {
            LOG.warn("Error using CrossPlatformPathResolver: " + e.getMessage());
        }

        return null;
    }

    /**
     * Attempts to find a PDB file based on the source pattern
     */
    private File findPdbFromSourcePattern(String structureName) {
        // Try both original and normalized patterns
        List<String> patterns = new ArrayList<>();

        String sourcePattern = getSourcePattern(structureName);
        if (sourcePattern != null && !sourcePattern.isEmpty()) {
            patterns.add(sourcePattern);
        }

        String normalizedPattern = platformIndependentSourcePatterns.get(structureName);
        if (normalizedPattern != null && !normalizedPattern.isEmpty()
                && !normalizedPattern.equals(sourcePattern)) {
            patterns.add(normalizedPattern);
        }

        for (String pattern : patterns) {
            // Handle concatenated paths
            if (PathSanitizer.containsConcatenatedPath(pattern)) {
                pattern = PathSanitizer.extractDominantPath(pattern);
            }

            // Try to extract base PDB path
            int suffixIndex = pattern.lastIndexOf("-");
            if (suffixIndex > 0) {
                String basePath = pattern.substring(0, suffixIndex);

                // Check if this seems to be a PDB path
                if (basePath.toLowerCase().endsWith(".pdb")) {
                    // Try with this path
                    File file = new File(basePath);
                    if (file.exists()) {
                        return file;
                    }

                    // Try with converted path
                    String convertedPath = convertToPlatformPath(basePath);
                    if (convertedPath != null && !convertedPath.equals(basePath)) {
                        file = new File(convertedPath);
                        if (file.exists()) {
                            return file;
                        }
                    }

                    // Try just the filename in standard locations
                    String fileName = new File(basePath).getName();
                    List<File> standardDirs = getStandardSearchDirectories();
                    for (File dir : standardDirs) {
                        if (dir.exists() && dir.isDirectory()) {
                            file = new File(dir, fileName);
                            if (file.exists()) {
                                return file;
                            }
                        }
                    }
                }
            }
        }

        return null;
    }

    /**
     * Get standard directories to search for files
     */
    private List<File> getStandardSearchDirectories() {
        List<File> dirs = new ArrayList<>();

        // User home and nmanalyst directories
        File userHome = new File(System.getProperty("user.home"));
        dirs.add(userHome);
        dirs.add(new File(userHome, "nmanalyst"));
        dirs.add(new File(userHome, "nmanalyst/caver3"));

        // Platform-specific directories
        if (PathSanitizer.isWindowsOS()) {
            dirs.add(new File("C:\\nmanalyst"));
            dirs.add(new File("C:\\nmanalyst\\caver3"));
        } else {
            dirs.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
        }

        return dirs;
    }

    /**
     * Mark a file as a trajectory placeholder
     */
    public void markAsPlaceholder(File file) {
        try {
            // Create parent directories if needed
            if (file.getParentFile() != null && !file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }

            // Create or overwrite file with marker
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
                writer.write(PLACEHOLDER_MARKER);
            }

            // Track this path
            placeholderPaths.add(normalizePath(file.getAbsolutePath()));
            LOG.debug("Marked file as placeholder: " + file.getAbsolutePath());

        } catch (IOException e) {
            LOG.error("Failed to mark file as placeholder: " + file.getAbsolutePath(), e);
        }
    }

    /**
     * Check if a file is a trajectory placeholder
     */
    public boolean isPlaceholder(File file) {
        if (file == null) {
            return false;
        }

        // Check registry first (faster)
        String normalizedPath = normalizePath(file.getAbsolutePath());
        if (placeholderPaths.contains(normalizedPath)) {
            return true;
        }

        // Check file content directly
        try {
            if (file.exists() && file.isFile() && file.length() < 100) {
                try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                    String content = reader.readLine();
                    boolean isPlaceholder = content != null && content.trim().equals(PLACEHOLDER_MARKER);

                    // Add to registry if it is a placeholder but wasn't registered
                    if (isPlaceholder) {
                        placeholderPaths.add(normalizedPath);
                    }

                    return isPlaceholder;
                }
            }
        } catch (IOException e) {
            LOG.warn("Error checking if file is placeholder: " + file.getAbsolutePath(), e);
        }

        return false;
    }

    /**
     * Get source pattern for a structure
     */
    public String getSourcePattern(String structureName) {
        return sourcePatternsByStructureName.get(structureName);
    }

    /**
     * Normalize file path for consistent comparison
     */
    private String normalizePath(String path) {
        if (path == null) {
            return null;
        }

        // Handle concatenated paths
        if (PathSanitizer.containsConcatenatedPath(path)) {
            path = PathSanitizer.extractDominantPath(path);
        }

        // Convert backslashes to forward slashes for platform-independent storage
        return path.replace('\\', '/');
    }

    /**
     * Convert a normalized path to the current platform's path format
     */
    private String convertToPlatformPath(String normalizedPath) {
        if (normalizedPath == null || normalizedPath.isEmpty()) {
            return normalizedPath;
        }

        // If we're on Windows, convert forward slashes to backslashes
        if (PathSanitizer.isWindowsOS()) {
            return normalizedPath.replace('/', '\\');
        }

        // For macOS/Unix, the normalized path (with forward slashes) is already correct
        return normalizedPath;
    }

    /**
     * Register amplitude for a structure's trajectory
     */
    public void registerAmplitude(String structureName, float amplitude) {
        LOG.debug("Registering amplitude for " + structureName + ": " + amplitude);
        amplitudesByStructureName.put(structureName, amplitude);
    }

    /**
     * Get amplitude for a structure
     */
    public Float getAmplitude(String structureName) {
        return amplitudesByStructureName.get(structureName);
    }
}
