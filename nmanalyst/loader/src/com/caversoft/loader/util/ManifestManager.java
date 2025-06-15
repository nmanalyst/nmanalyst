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
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.*;
import java.util.*;

/**
 * Manages structure mapping manifests with support for multiple formats and
 * cross-platform compatibility
 */
public class ManifestManager {

    private static final Logger LOG = LoggerFactory.getLogger(ManifestManager.class);

    private static final String MANIFEST_FILENAME = "structure_mapping.json";
    private static final String LEGACY_MANIFEST_FILENAME = "structure_mapping.ser";

    private final ObjectMapper objectMapper;

    public ManifestManager() {
        this.objectMapper = new ObjectMapper();
        // Configure for lenient deserialization
        objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        objectMapper.configure(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, false);
    }

    /**
     * Load manifest from directory, trying multiple strategies
     */
    public StructureMappingManifest loadManifest(File directory) {
        if (directory == null || !directory.exists() || !directory.isDirectory()) {
            LOG.warn("Invalid directory for manifest loading: {}", directory);
            return null;
        }

        // Try JSON first (preferred format)
        File jsonFile = new File(directory, MANIFEST_FILENAME);
        if (jsonFile.exists()) {
            StructureMappingManifest manifest = loadJSONManifest(jsonFile);
            if (manifest != null) {
                LOG.info("Successfully loaded JSON manifest from {}", jsonFile);
                return manifest;
            }
        }

        // Try legacy Java serialization
        File serFile = new File(directory, LEGACY_MANIFEST_FILENAME);
        if (serFile.exists()) {
            StructureMappingManifest manifest = loadSerializedManifest(serFile);
            if (manifest != null) {
                LOG.info("Successfully loaded serialized manifest from {}", serFile);
                return manifest;
            }
        }

        // Try to reconstruct from directory structure
        LOG.warn("No manifest found, attempting reconstruction from directory structure");
        return reconstructManifest(directory);
    }

    /**
     * Load JSON manifest
     */
    private StructureMappingManifest loadJSONManifest(File file) {
        try (Reader reader = new BufferedReader(new FileReader(file))) {
            StructureMappingManifest manifest = objectMapper.readValue(reader, StructureMappingManifest.class);

            // Post-process for cross-platform compatibility
            if (manifest.getMappings() != null) {
                for (StructureMapping mapping : manifest.getMappings()) {
                    // Ensure all path variations are populated
                    if (mapping.getNormalizedPath() == null && mapping.getOriginalPath() != null) {
                        mapping.setNormalizedPath(mapping.getOriginalPath().replace('\\', '/'));
                    }
                }
            }

            return manifest;
        } catch (Exception e) {
            LOG.error("Failed to load JSON manifest from {}: {}", file, e.getMessage());
            LOG.debug("JSON loading error details:", e);
            return null;
        }
    }

    /**
     * Load legacy serialized manifest
     */
    private StructureMappingManifest loadSerializedManifest(File file) {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            return (StructureMappingManifest) ois.readObject();
        } catch (Exception e) {
            LOG.error("Failed to load serialized manifest from {}: {}", file, e.getMessage());
            return null;
        }
    }

    /**
     * Reconstruct manifest from directory structure
     */
    private StructureMappingManifest reconstructManifest(File directory) {
        StructureMappingManifest manifest = new StructureMappingManifest();
        manifest.setVersion("1.0-reconstructed");
        manifest.setTimestamp(System.currentTimeMillis());

        List<StructureMapping> mappings = new ArrayList<>();

        // Look for numbered subdirectories
        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs != null) {
            Arrays.sort(subdirs, (a, b) -> {
                try {
                    int numA = Integer.parseInt(a.getName());
                    int numB = Integer.parseInt(b.getName());
                    return Integer.compare(numA, numB);
                } catch (NumberFormatException e) {
                    return a.getName().compareTo(b.getName());
                }
            });

            int loadOrder = 0;
            for (File subdir : subdirs) {
                // Look for PDB files in each subdirectory
                File[] pdbFiles = subdir.listFiles((dir, name)
                        -> name != null && name.toLowerCase().endsWith(".pdb"));

                if (pdbFiles != null && pdbFiles.length > 0) {
                    File pdbFile = pdbFiles[0];  // Take first PDB file

                    StructureMapping mapping = new StructureMapping();
                    mapping.setLoadOrder(loadOrder++);
                    mapping.setOriginalFileName(pdbFile.getName());

                    // Try to extract structure name from filename
                    String structureName = extractStructureName(pdbFile.getName());
                    mapping.setStructureName(structureName);

                    // Set workspace-relative path
                    mapping.setWorkspaceRelativePath(
                            subdir.getName() + "/" + pdbFile.getName());

                    mappings.add(mapping);
                    LOG.info("Reconstructed mapping: {} -> {}",
                            structureName, pdbFile.getName());
                }
            }
        }

        manifest.setMappings(mappings);
        return mappings.isEmpty() ? null : manifest;
    }

    /**
     * Extract structure name from filename
     */
    private String extractStructureName(String filename) {
        if (filename == null) {
            return "UNKNOWN";
        }

        // Remove extension
        int dotIndex = filename.lastIndexOf('.');
        String baseName = dotIndex > 0 ? filename.substring(0, dotIndex) : filename;

        // Common patterns: 1ABC_A.pdb -> 1ABC, 1abc.pdb -> 1ABC
        String upperBase = baseName.toUpperCase();

        // Remove chain identifier if present
        int underscoreIndex = upperBase.indexOf('_');
        if (underscoreIndex > 0) {
            upperBase = upperBase.substring(0, underscoreIndex);
        }

        return upperBase;
    }

    /**
     * Save manifest in JSON format
     */
    public void saveManifest(StructureMappingManifest manifest, File directory) throws IOException {
        File jsonFile = new File(directory, MANIFEST_FILENAME);
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(jsonFile, manifest);
        LOG.info("Saved manifest to {}", jsonFile);
    }
}
