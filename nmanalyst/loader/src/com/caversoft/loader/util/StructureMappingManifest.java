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
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.io.Serializable;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Container for all structure mappings in a workspace. Provides efficient
 * lookup mechanisms for cross-platform loading.
 */
public class StructureMappingManifest implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final String CURRENT_VERSION = "1.0";

    private String version;
    private List<StructureMapping> mappings;
    private long timestamp;

    // Transient lookup maps
    private transient Map<String, StructureMapping> structureNameMap;
    private transient Map<String, StructureMapping> fileNameMap;

    public StructureMappingManifest() {
        this.version = CURRENT_VERSION;
        this.mappings = new ArrayList<>();
        this.timestamp = System.currentTimeMillis();
    }

    public void addMapping(StructureMapping mapping) {
        mappings.add(mapping);
        // Invalidate lookup maps
        structureNameMap = null;
        fileNameMap = null;
    }

    /**
     * Get mapping by structure name with case-insensitive fallback
     */
    public Optional<StructureMapping> getMappingByStructureName(String structureName) {
        if (structureName == null) {
            return Optional.empty();
        }

        if (structureNameMap == null) {
            buildLookupMaps();
        }

        // Try exact match first
        StructureMapping mapping = structureNameMap.get(structureName);
        if (mapping != null) {
            return Optional.of(mapping);
        }

        // Try case variations
        mapping = structureNameMap.get(structureName.toUpperCase());
        if (mapping == null) {
            mapping = structureNameMap.get(structureName.toLowerCase());
        }

        return Optional.ofNullable(mapping);
    }

    /**
     * Get mapping by original filename
     */
    public Optional<StructureMapping> getMappingByFileName(String fileName) {
        if (fileName == null) {
            return Optional.empty();
        }

        if (fileNameMap == null) {
            buildLookupMaps();
        }

        // Try with full filename
        StructureMapping mapping = fileNameMap.get(fileName);
        if (mapping != null) {
            return Optional.of(mapping);
        }

        // Try lowercase
        mapping = fileNameMap.get(fileName.toLowerCase());
        if (mapping != null) {
            return Optional.of(mapping);
        }

        // Try without extension
        String baseName = removeExtension(fileName);
        if (!baseName.equals(fileName)) {
            mapping = fileNameMap.get(baseName);
            if (mapping == null) {
                mapping = fileNameMap.get(baseName.toLowerCase());
            }
        }

        return Optional.ofNullable(mapping);
    }

    private String removeExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        return lastDot > 0 ? filename.substring(0, lastDot) : filename;
    }

    /**
     * Build lookup maps for efficient access
     */
    private synchronized void buildLookupMaps() {
        structureNameMap = new HashMap<>();
        fileNameMap = new HashMap<>();

        for (StructureMapping mapping : mappings) {
            // Structure name map
            structureNameMap.put(mapping.getStructureName(), mapping);
            structureNameMap.put(mapping.getStructureName().toLowerCase(), mapping);
            structureNameMap.put(mapping.getStructureName().toUpperCase(), mapping);

            // File name map
            String fileName = mapping.getOriginalFileName();
            fileNameMap.put(fileName, mapping);
            fileNameMap.put(fileName.toLowerCase(), mapping);

            String baseName = removeExtension(fileName);
            if (!baseName.equals(fileName)) {
                fileNameMap.put(baseName, mapping);
                fileNameMap.put(baseName.toLowerCase(), mapping);
            }
        }
    }

    public List<StructureMapping> getMappings() {
        return Collections.unmodifiableList(mappings);
    }

    /**
     * Get sorted mappings - this is a derived property, not stored
     */
    @JsonIgnore
    public List<StructureMapping> getMappingsSortedByOrder() {
        return mappings.stream()
                .sorted(Comparator.comparingInt(StructureMapping::getLoadOrder))
                .collect(Collectors.toList());
    }

    // Getters
    public String getVersion() {
        return version;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public void setMappings(List<StructureMapping> mappings) {
        this.mappings = mappings;
    }

}
