package cz.caver.nma.util;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manager for platform-agnostic resource storage.
 * This provides an alternative approach for storing and retrieving resources
 * by using a centralized, platform-independent storage location.
 */
public class ResourceManager {
    
    private static final Log LOG = new Log(Functions.class);
    private static final String RESOURCE_DIR_NAME = "nmanalyst_resources";
    
    /**
     * Gets the resource storage directory.
     * 
     * @return The resource storage directory
     */
    public static File getResourceDirectory() {
        File userHome = new File(System.getProperty("user.home"));
        File resourceDir = new File(userHome, RESOURCE_DIR_NAME);
        
        if (!resourceDir.exists()) {
            if (!resourceDir.mkdirs()) {
                LOG.error("Failed to create resource directory: " + resourceDir.getAbsolutePath());
            }
        }
        
        return resourceDir;
    }
    
    /**
     * Stores a resource file in the centralized storage.
     * 
     * @param sourceFile The source file to store
     * @param structureName The structure name for context
     * @param resourceType The type of resource (e.g., "nma", "corr")
     * @return The stored resource identifier
     */
    public static String storeResource(File sourceFile, String structureName, String resourceType) {
        if (sourceFile == null || !sourceFile.exists() || !sourceFile.isFile()) {
            LOG.error("Invalid source file for resource storage");
            return null;
        }
        
        try {
            // Generate a unique identifier for this resource
            String resourceId = generateResourceId(structureName, resourceType);
            
            // Create structure-specific directory
            File structureDir = new File(getResourceDirectory(), sanitizeName(structureName));
            if (!structureDir.exists()) {
                if (!structureDir.mkdirs()) {
                    LOG.error("Failed to create structure directory: " + structureDir.getAbsolutePath());
                    return null;
                }
            }
            
            // Copy the file to the resource directory
            File destFile = new File(structureDir, resourceId + "_" + resourceType + ".dat");
            Files.copy(sourceFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            
            LOG.info("Stored resource: " + sourceFile.getAbsolutePath() + " as " + destFile.getAbsolutePath());
            return resourceId;
        } catch (IOException e) {
            LOG.error("Failed to store resource: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Retrieves a resource file from the centralized storage.
     * 
     * @param resourceId The resource identifier
     * @param structureName The structure name for context
     * @param resourceType The type of resource
     * @return The resource file, or empty if not found
     */
    public static Optional<File> getResource(String resourceId, String structureName, String resourceType) {
        if (resourceId == null || resourceId.isEmpty()) {
            return Optional.empty();
        }
        
        File structureDir = new File(getResourceDirectory(), sanitizeName(structureName));
        if (!structureDir.exists()) {
            return Optional.empty();
        }
        
        File resourceFile = new File(structureDir, resourceId + "_" + resourceType + ".dat");
        if (resourceFile.exists() && resourceFile.isFile()) {
            return Optional.of(resourceFile);
        }
        
        return Optional.empty();
    }
    
    /**
     * Finds a resource file by structure name and type.
     * 
     * @param structureName The structure name
     * @param resourceType The resource type
     * @return The found resource file, or empty if not found
     */
    public static Optional<File> findResourceByType(String structureName, String resourceType) {
        File structureDir = new File(getResourceDirectory(), sanitizeName(structureName));
        if (!structureDir.exists()) {
            return Optional.empty();
        }
        
        // Look for files matching the pattern "*_resourceType.dat"
        File[] files = structureDir.listFiles((dir, name) -> 
                name.endsWith("_" + resourceType + ".dat"));
        
        if (files != null && files.length > 0) {
            // Return the most recently modified file
            return Optional.of(files[0]);
        }
        
        return Optional.empty();
    }
    
    /**
     * Generates a resource identifier.
     * 
     * @param structureName The structure name
     * @param resourceType The resource type
     * @return The generated resource identifier
     */
    private static String generateResourceId(String structureName, String resourceType) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String uniquePart = UUID.randomUUID().toString().substring(0, 8);
        
        return sanitizeName(structureName) + "_" + resourceType + "_" + timestamp + "_" + uniquePart;
    }
    
    /**
     * Sanitizes a name for use in filenames.
     * 
     * @param name The name to sanitize
     * @return The sanitized name
     */
    private static String sanitizeName(String name) {
        if (name == null || name.isEmpty()) {
            return "unknown";
        }
        
        // Replace characters that are unsafe for filenames
        return name.replaceAll("[^a-zA-Z0-9_-]", "_");
    }
}