/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.loader.util;

/**
 *
 * @author Pierre
 */
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central component for resolving structure file paths in a cross-platform,
 * workspace-aware manner. This engine prioritizes workspace-extracted files and
 * provides fallback mechanisms for missing files.
 */
public class PathResolutionEngine {

    private static final Logger LOG = LoggerFactory.getLogger(PathResolutionEngine.class);

    // Singleton instance
    private static final PathResolutionEngine INSTANCE = new PathResolutionEngine();

    // Structure name to resolved path mapping
    private final Map<String, Path> resolvedPaths = new ConcurrentHashMap<>();

    // Workspace root directories by timestamp
    private final Map<String, Path> workspaceRoots = new ConcurrentHashMap<>();

    // Current workspace timestamp
    private String currentWorkspaceTimestamp;

    // File extension patterns for structure files
    private static final String[] STRUCTURE_EXTENSIONS = {".pdb", ".PDB", ".pqr", ".PQR"};

    private PathResolutionEngine() {
        // Private constructor for singleton
    }

    public static PathResolutionEngine getInstance() {
        return INSTANCE;
    }

    /**
     * Register a workspace root directory
     */
    public void registerWorkspaceRoot(String timestamp, Path rootPath) {
        LOG.info("Registering workspace root: " + timestamp + " -> " + rootPath);
        workspaceRoots.put(timestamp, rootPath);
        currentWorkspaceTimestamp = timestamp;
    }

    /**
     * Main entry point for path resolution
     *
     * @param structureName The name of the structure
     * @param originalPath The original file path (might be from different OS)
     * @param extraDataPath Path to extracted extra data
     * @return Resolved path to the structure file
     */
    public Path resolveStructurePath(String structureName, String originalPath, Path extraDataPath) {
        LOG.debug("Resolving path for structure: " + structureName
                + ", original: " + originalPath + ", extra: " + extraDataPath);

        Path cached = resolvedPaths.get(structureName);
        if (cached != null && Files.exists(cached)) {
            LOG.debug("Using cached path for " + structureName + ": " + cached);
            return cached;
        }

        // Resolution strategy order:
        // 1. Check extra data directory
        // 2. Check workspace data directory
        // 3. Check original path (if accessible)
        // 4. Search by filename pattern
        Path resolved = null;

        // Strategy 1: Extra data directory
        if (extraDataPath != null) {
            resolved = searchInExtraData(structureName, originalPath, extraDataPath);
            if (resolved != null) {
                LOG.info("Resolved {} from extra data: {}", structureName, resolved);
                resolvedPaths.put(structureName, resolved);
                return resolved;
            }
        }

        // Strategy 2: Workspace data directory
        resolved = searchInWorkspaceData(structureName, originalPath);
        if (resolved != null) {
            LOG.info("Resolved {} from workspace data: {}", structureName, resolved);
            resolvedPaths.put(structureName, resolved);
            return resolved;
        }

        // Strategy 3: Original path (with platform adaptation)
        resolved = tryOriginalPath(originalPath);
        if (resolved != null) {
            LOG.info("Resolved {} from original path: {}", structureName, resolved);
            resolvedPaths.put(structureName, resolved);
            return resolved;
        }

        // Strategy 4: Filename search
        String filename = extractFilename(originalPath);
        resolved = searchByFilename(structureName, filename);
        if (resolved != null) {
            LOG.info("Resolved {} by filename search: {}", structureName, resolved);
            resolvedPaths.put(structureName, resolved);
            return resolved;
        }

        LOG.error("Failed to resolve path for structure: {}", structureName);
        return null;
    }

    /**
     * Search for structure file in extra data
     */
    private Path searchInExtraData(String structureName, String originalPath, Path extraDataPath) {
        try {
            // Look for numbered directories (0, 1, 2, etc.)
            if (Files.exists(extraDataPath) && Files.isDirectory(extraDataPath)) {
                return Files.walk(extraDataPath, 2) // Max depth 2
                        .filter(Files::isRegularFile)
                        .filter(p -> isStructureFile(p))
                        .filter(p -> matchesStructure(p, structureName, originalPath))
                        .findFirst()
                        .orElse(null);
            }
        } catch (IOException e) {
            LOG.error("Error searching extra data for {}: {}", structureName, e.getMessage());
        }
        return null;
    }

    /**
     * Search in workspace data directory
     */
    private Path searchInWorkspaceData(String structureName, String originalPath) {
        if (currentWorkspaceTimestamp == null) {
            return null;
        }

        Path workspaceRoot = workspaceRoots.get(currentWorkspaceTimestamp);
        if (workspaceRoot == null) {
            return null;
        }

        // Check structure-specific directory
        Path structureDir = workspaceRoot.resolve(structureName + "_" + currentWorkspaceTimestamp);
        if (Files.exists(structureDir)) {
            LOG.debug("Found structure directory: {}", structureDir);

            // Look for structure files in this directory
            try {
                return Files.list(structureDir)
                        .filter(Files::isRegularFile)
                        .filter(p -> isStructureFile(p))
                        .findFirst()
                        .orElse(null);
            } catch (IOException e) {
                LOG.error("Error listing structure directory: {}", e.getMessage());
            }
        }

        return null;
    }

    /**
     * Try to use the original path with platform adaptations
     */
    private Path tryOriginalPath(String originalPath) {
        if (originalPath == null || originalPath.isEmpty()) {
            return null;
        }

        // Clean up the path
        String cleaned = PathSanitizer.sanitizePath(originalPath);

        try {
            Path path = Paths.get(cleaned);
            if (Files.exists(path) && Files.isRegularFile(path)) {
                return path;
            }
        } catch (InvalidPathException e) {
            LOG.debug("Invalid path: {}", cleaned);
        }

        return null;
    }

    /**
     * Search by filename in common locations
     */
    private Path searchByFilename(String structureName, String filename) {
        if (filename == null || filename.isEmpty()) {
            return null;
        }

        // Search in all registered workspace roots
        for (Path root : workspaceRoots.values()) {
            try {
                Optional<Path> found = Files.walk(root, 3) // Max depth 3
                        .filter(Files::isRegularFile)
                        .filter(p -> {
                            String name = p.getFileName().toString();
                            return name.equalsIgnoreCase(filename)
                                    || name.equalsIgnoreCase(structureName + ".pdb")
                                    || name.equalsIgnoreCase(structureName + ".PDB");
                        })
                        .findFirst();

                if (found.isPresent()) {
                    return found.get();
                }
            } catch (IOException e) {
                LOG.error("Error searching in workspace root {}: {}", root, e.getMessage());
            }
        }

        return null;
    }

    /**
     * Check if file has structure file extension
     */
    private boolean isStructureFile(Path path) {
        String filename = path.getFileName().toString().toLowerCase();
        for (String ext : STRUCTURE_EXTENSIONS) {
            if (filename.endsWith(ext.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Check if path matches structure based on name or original path
     */
    private boolean matchesStructure(Path path, String structureName, String originalPath) {
        String filename = path.getFileName().toString();
        String filenameLower = filename.toLowerCase();
        String structureNameLower = structureName.toLowerCase();

        // Check if filename contains structure name
        if (filenameLower.contains(structureNameLower)) {
            return true;
        }

        // Check if filename matches original filename
        if (originalPath != null) {
            String originalFilename = extractFilename(originalPath);
            if (originalFilename != null
                    && filename.equalsIgnoreCase(originalFilename)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Extract filename from path
     */
    private String extractFilename(String path) {
        if (path == null) {
            return null;
        }

        // Handle both Unix and Windows separators
        int lastSlash = path.lastIndexOf('/');
        int lastBackslash = path.lastIndexOf('\\');
        int lastSeparator = Math.max(lastSlash, lastBackslash);

        if (lastSeparator >= 0 && lastSeparator < path.length() - 1) {
            return path.substring(lastSeparator + 1);
        }

        return path;
    }

    /**
     * Clear cache for a specific structure
     */
    public void clearCache(String structureName) {
        resolvedPaths.remove(structureName);
    }

    /**
     * Clear all caches
     */
    public void clearAllCaches() {
        resolvedPaths.clear();
        workspaceRoots.clear();
        currentWorkspaceTimestamp = null;
    }
}
