package com.caversoft.loader;

import com.caversoft.log.Log;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry for tracking trajectory placeholder files and source patterns
 */
public class TrajectoryPlaceholderRegistry {

    public static final String PLACEHOLDER_MARKER = "TRAJECTORY_PLACEHOLDER";
    private static final Log LOG = new Log(TrajectoryPlaceholderRegistry.class);

    private static TrajectoryPlaceholderRegistry instance;

    private final Map<String, String> sourcePatternsByStructureName = new ConcurrentHashMap<>();
    private final Set<String> placeholderPaths = Collections.synchronizedSet(new HashSet<>());

    private final Map<String, Float> amplitudesByStructureName = new ConcurrentHashMap<>();
    
    private final Map<String, Map<String, String>> externalProperties = new ConcurrentHashMap<>();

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
     * Register a source pattern for a structure's trajectory
     */
    public void registerSourcePattern(String structureName, String sourcePattern) {
        LOG.debug("Registering source pattern for " + structureName + ": " + sourcePattern);
        sourcePatternsByStructureName.put(structureName, sourcePattern);
    }

    /**
     * Register the PDB file for a structure's trajectory
     */
    public void registerPdbFile(String structureName, File pdbFile) {
        if (pdbFile != null && pdbFile.exists()) {
            String pdbPath = pdbFile.getAbsolutePath();
            LOG.debug("Registering original PDB file for " + structureName + ": " + pdbPath);

            // Store this as a special type of source pattern
            Map<String, String> properties = new HashMap<>();
            properties.put("ORIGINAL_PDB_PATH", pdbPath);

            // Store in main registry
            externalProperties.put(structureName, properties);
        }
    }

    /**
     * Get the original PDB file for a structure
     */
    public File getOriginalPdbFile(String structureName) {
        Map<String, String> properties = externalProperties.get(structureName);
        if (properties != null) {
            String path = properties.get("ORIGINAL_PDB_PATH");
            if (path != null && !path.isEmpty()) {
                File file = new File(path);
                if (file.exists()) {
                    return file;
                }
            }
        }

        // Try to derive from source pattern
        String sourcePattern = getSourcePattern(structureName);
        if (sourcePattern != null && !sourcePattern.isEmpty()) {
            // Try to extract base PDB path
            int suffixIndex = sourcePattern.lastIndexOf("-");
            if (suffixIndex > 0) {
                String basePath = sourcePattern.substring(0, suffixIndex);
                if (basePath.endsWith(".pdb")) {
                    File file = new File(basePath);
                    if (file.exists()) {
                        return file;
                    }
                }
            }
        }

        return null;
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
        // Check registry first (faster)
        if (placeholderPaths.contains(normalizePath(file.getAbsolutePath()))) {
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
                        placeholderPaths.add(normalizePath(file.getAbsolutePath()));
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
     * Clear all registry data
     */
    public void clear() {
        sourcePatternsByStructureName.clear();
        placeholderPaths.clear();
        LOG.info("Cleared trajectory placeholder registry");
    }

    /**
     * Normalize file path for consistent comparison
     */
    private String normalizePath(String path) {
        if (path == null) {
            return null;
        }

        // Convert backslashes to forward slashes for consistency
        return path.replace('\\', '/');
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
