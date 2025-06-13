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

import java.io.Serializable;
import java.util.Objects;

/**
 * Represents the mapping between a structure's display name and its original
 * source file. Integrates with existing PathSanitizer for cross-platform
 * compatibility.
 */
public class StructureMapping implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String structureName;      // e.g., "1BVY"
    private final String originalFileName;   // e.g., "1bvy_A.pdb"
    private final String originalPath;       // e.g., "C:\Users\Pierre\...\1bvy_A.pdb"
    private final String normalizedPath;     // Platform-independent path
    private final int loadOrder;            // Preserves original loading sequence

    public StructureMapping(String structureName, String originalFileName, 
                          String originalPath, int loadOrder) {
        this.structureName = Objects.requireNonNull(structureName, "Structure name cannot be null");
        this.originalFileName = Objects.requireNonNull(originalFileName, "Original filename cannot be null");
        this.originalPath = originalPath;
        // Normalize path by converting to forward slashes
        this.normalizedPath = originalPath != null ? 
            originalPath.replace('\\', '/') : null;
        this.loadOrder = loadOrder;
    }
    
    /**
     * Get platform-specific path for current system
     */
    public String getPlatformPath() {
        if (normalizedPath == null) return null;
        // Convert based on current OS
        if (System.getProperty("os.name").toLowerCase().contains("windows")) {
            return normalizedPath.replace('/', '\\');
        }
        return normalizedPath; // Unix-style paths use forward slashes
    }

    // Getters
    public String getStructureName() {
        return structureName;
    }

    public String getOriginalFileName() {
        return originalFileName;
    }

    public String getOriginalPath() {
        return originalPath;
    }

    public String getNormalizedPath() {
        return normalizedPath;
    }

    public int getLoadOrder() {
        return loadOrder;
    }

    @Override
    public String toString() {
        return String.format("StructureMapping[%s -> %s, order=%d]",
                structureName, originalFileName, loadOrder);
    }
}
