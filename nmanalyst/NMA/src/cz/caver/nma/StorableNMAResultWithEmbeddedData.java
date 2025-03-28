package cz.caver.nma;

import com.caversoft.log.Log;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.util.PathResolver;
import cz.caver.workspace.annotation.WorkspaceType;
import org.openide.util.Lookup;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterOutputStream;

/**
 * Enhanced version of StorableNMAResult with embedded data support.
 * This class can optionally store the actual file data within the workspace file.
 */
@WorkspaceType(uuid = "7b7d6c85-d338-4a92-b41d-990c26014299",
        fieldOrder = {"id", "name", "type", "storableNmas",
            "computationDirectory", "relativeComputationPath", "originatingOS",
            "embeddedData", "embeddedDataEnabled",
            "filenames", "isComputed", "sliderNmaRangeMin",
            "sliderNmaRangeMax" })
public class StorableNMAResultWithEmbeddedData extends StorableNMAResult {
    
    private static final Log LOG = new Log(Functions.class);
    private static final int MAX_EMBEDDED_SIZE = 10 * 1024 * 1024; // 10MB limit
    
    @XStreamAlias("embeddedData")
    public Map<String, String> embeddedData = new HashMap<>();
    
    @XStreamAlias("embeddedDataEnabled")
    public boolean embeddedDataEnabled = false;
    
    /**
     * Default constructor for deserialization.
     */
    public StorableNMAResultWithEmbeddedData() {
        super();
    }
    
    /**
     * Creates a new StorableNMAResultWithEmbeddedData from an NMAResult.
     * 
     * @param nmaResult The NMAResult to store
     * @param embedData Whether to embed data in the workspace
     */
    public StorableNMAResultWithEmbeddedData(NMAResult nmaResult, boolean embedData) {
        super(nmaResult);
        
        this.embeddedDataEnabled = embedData;
        
        if (embedData) {
            embeddData(nmaResult);
        }
    }
    
    /**
     * Embeds data from the NMAResult into the workspace file.
     * 
     * @param nmaResult The NMAResult to embed
     */
    private void embeddData(NMAResult nmaResult) {
        if (nmaResult == null || nmaResult.getComputationDirectory() == null) {
            return;
        }
        
        File directory = nmaResult.getComputationDirectory();
        if (!directory.exists() || !directory.isDirectory()) {
            return;
        }
        
        try {
            // Find all relevant data files in the directory
            File[] dataFiles = directory.listFiles((dir, name) -> name.endsWith(".dat"));
            
            if (dataFiles == null || dataFiles.length == 0) {
                return;
            }
            
            // Embed each file
            for (File file : dataFiles) {
                if (file.length() > MAX_EMBEDDED_SIZE) {
                    LOG.warn("File too large to embed: " + file.getAbsolutePath());
                    continue;
                }
                
                String fileName = file.getName();
                String fileType = fileName.substring(fileName.lastIndexOf('_') + 1, fileName.lastIndexOf('.'));
                
                byte[] fileData = readFileData(file);
                if (fileData != null) {
                    String compressedData = compressAndEncode(fileData);
                    embeddedData.put(fileType, compressedData);
                    LOG_NMA.info("Embedded data for " + fileType + " from " + file.getAbsolutePath());
                }
            }
        } catch (Exception e) {
            LOG.error("Error embedding data: " + e.getMessage());
        }
    }
    
    /**
     * Reads data from a file.
     * 
     * @param file The file to read
     * @return The file data as bytes
     */
    private byte[] readFileData(File file) {
        if (file == null || !file.exists()) {
            return null;
        }
        
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            fis.read(data);
            return data;
        } catch (IOException e) {
            LOG.error("Error reading file data: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Compresses and encodes file data.
     * 
     * @param data The data to compress and encode
     * @return The compressed and encoded data
     */
    private String compressAndEncode(byte[] data) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DeflaterOutputStream dos = new DeflaterOutputStream(baos, new Deflater(Deflater.BEST_COMPRESSION));
            dos.write(data);
            dos.close();
            
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (IOException e) {
            LOG.error("Error compressing data: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Extracts embedded data to files.
     * 
     * @param outputDirectory The directory to extract to
     * @param structureName The structure name
     * @return True if extraction was successful
     */
    public boolean extractEmbeddedData(File outputDirectory, String structureName) {
        if (!embeddedDataEnabled || embeddedData.isEmpty()) {
            return false;
        }
        
        if (outputDirectory == null || !outputDirectory.exists() || !outputDirectory.isDirectory()) {
            if (outputDirectory != null) {
                if (!outputDirectory.mkdirs()) {
                    LOG.error("Failed to create output directory: " + outputDirectory.getAbsolutePath());
                    return false;
                }
            } else {
                return false;
            }
        }
        
        boolean success = true;
        
        for (Map.Entry<String, String> entry : embeddedData.entrySet()) {
            String fileType = entry.getKey();
            String encodedData = entry.getValue();
            
            if (encodedData == null || encodedData.isEmpty()) {
                continue;
            }
            
            try {
                byte[] compressedData = Base64.getDecoder().decode(encodedData);
                byte[] decompressedData = decompressData(compressedData);
                
                if (decompressedData != null) {
                    File outputFile = new File(outputDirectory, structureName + "_" + fileType + ".dat");
                    
                    try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                        fos.write(decompressedData);
                        LOG_NMA.info("Extracted embedded data for " + fileType + " to " + outputFile.getAbsolutePath());
                    }
                } else {
                    success = false;
                }
            } catch (Exception e) {
                LOG.error("Error extracting embedded data for " + fileType + ": " + e.getMessage());
                success = false;
            }
        }
        
        return success;
    }
    
    /**
     * Decompresses data.
     * 
     * @param compressedData The compressed data
     * @return The decompressed data
     */
    private byte[] decompressData(byte[] compressedData) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            InflaterOutputStream ios = new InflaterOutputStream(baos, new Inflater());
            ios.write(compressedData);
            ios.close();
            
            return baos.toByteArray();
        } catch (IOException e) {
            LOG.error("Error decompressing data: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Checks if this result has embedded data.
     */
    public boolean hasEmbeddedData() {
        return embeddedDataEnabled && !embeddedData.isEmpty();
    }
    
    /**
     * Checks if this result has embedded data for a specific type.
     */
    public boolean hasEmbeddedDataType(String fileType) {
        return embeddedDataEnabled && embeddedData.containsKey(fileType);
    }
    
    private static final Log LOG_NMA = new Log(StorableNMAResultWithEmbeddedData.class);
}