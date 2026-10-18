package com.caversoft.loader.util;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;

/**
 * Enhanced StructureMapping with proper JSON support and cross-platform path
 * handling
 */
public class StructureMapping implements Serializable {

    private static final long serialVersionUID = 2L; // Increment for backwards compatibility

    private String structureName;
    private String originalFileName;
    private String originalPath;
    private String normalizedPath;
    private int loadOrder;

    // Platform-specific paths for better cross-platform support
    private String windowsPath;
    private String unixPath;

    // Workspace-relative path (new field)
    private String workspaceRelativePath;

    // The record of the structure's file (StructureRecord), absent from manifests saved before it was written
    private Integer atomCount;
    private String residueNamesSha256;
    private String coordinatesSha256;

    /**
     * Default constructor required for Jackson deserialization
     */
    public StructureMapping() {
        // Default constructor for JSON deserialization
    }

    /**
     * Full constructor with Jackson annotations for proper deserialization
     */
    @JsonCreator
    public StructureMapping(
            @JsonProperty("structureName") String structureName,
            @JsonProperty("originalFileName") String originalFileName,
            @JsonProperty("originalPath") String originalPath,
            @JsonProperty("loadOrder") int loadOrder) {
        this.structureName = structureName;
        this.originalFileName = originalFileName;
        this.originalPath = originalPath;
        // Normalize path by converting to forward slashes
        this.normalizedPath = originalPath != null
                ? originalPath.replace('\\', '/') : null;
        this.loadOrder = loadOrder;

        // Generate platform-specific paths
        this.windowsPath = toWindowsPath(originalPath != null
                ? originalPath.replace('\\', '/') : null);
        this.unixPath = toUnixPath(originalPath != null
                ? originalPath.replace('\\', '/') : null);
    }

    /**
     * Convert path to Windows format
     */
    private String toWindowsPath(String path) {
        if (path == null) {
            return null;
        }
        // Handle Unix absolute paths
        if (path.startsWith("/")) {
            // Convert /Users/... to C:/Users/... as a reasonable default
            path = "C:" + path;
        }
        return path.replace("/", "\\");
    }

    /**
     * Convert path to Unix format
     */
    private String toUnixPath(String path) {
        if (path == null) {
            return null;
        }
        // Remove Windows drive letter if present
        if (path.length() > 2 && path.charAt(1) == ':') {
            path = path.substring(2);
        }
        return path.replace("\\", "/");
    }

    // Getters and setters with null safety
    public String getStructureName() {
        return structureName;
    }

    public void setStructureName(String structureName) {
        this.structureName = structureName;
    }

    public String getOriginalFileName() {
        return originalFileName;
    }

    public void setOriginalFileName(String originalFileName) {
        this.originalFileName = originalFileName;
    }

    public String getOriginalPath() {
        return originalPath;
    }

    public void setOriginalPath(String originalPath) {
        this.originalPath = originalPath;
    }

    public String getNormalizedPath() {
        return normalizedPath;
    }

    public void setNormalizedPath(String normalizedPath) {
        this.normalizedPath = normalizedPath;
    }

    public int getLoadOrder() {
        return loadOrder;
    }

    public void setLoadOrder(int loadOrder) {
        this.loadOrder = loadOrder;
    }

    public String getWorkspaceRelativePath() {
        return workspaceRelativePath;
    }

    public void setWorkspaceRelativePath(String path) {
        this.workspaceRelativePath = path;
    }

    public Integer getAtomCount() {
        return atomCount;
    }

    public void setAtomCount(Integer atomCount) {
        this.atomCount = atomCount;
    }

    public String getResidueNamesSha256() {
        return residueNamesSha256;
    }

    public void setResidueNamesSha256(String residueNamesSha256) {
        this.residueNamesSha256 = residueNamesSha256;
    }

    public String getCoordinatesSha256() {
        return coordinatesSha256;
    }

    public void setCoordinatesSha256(String coordinatesSha256) {
        this.coordinatesSha256 = coordinatesSha256;
    }

    /**
     * Get platform-appropriate path
     */
    public String getPlatformPath() {
        String os = System.getProperty("os.name").toLowerCase();
        if (os.startsWith("windows")) {
            return windowsPath != null ? windowsPath : normalizedPath;
        } else {
            return unixPath != null ? unixPath : normalizedPath;
        }
    }
}
