package cz.caver.nma;

import cz.caver.nma.util.PathResolver;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.util.PathSanitizer;
import cz.caver.workspace.annotation.WorkspaceType;
import org.openide.util.Lookup;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Enhanced version of StorableNMAResult with cross-platform support. Adds
 * relative path information for better cross-platform compatibility.
 *
 * @author Pierre
 */
@WorkspaceType(uuid = "7b7d6c85-d338-4a92-b41d-990c26014299",
        fieldOrder = {"id", "name", "type", "storableNmas",
            "computationDirectory", "relativeComputationPath", "originatingOS",
            "filenames", "isComputed", "sliderNmaRangeMin",
            "sliderNmaRangeMax"})
public class StorableNMAResult {

    @XStreamAlias("id")
    public int id;

    @XStreamAlias("name")
    public String name;

    @XStreamAlias("type")
    public String type;

    @XStreamAlias("storableNmas")
    public StorableNMAs storableNmas;

    @XStreamAlias("computationDirectory")
    public File computationDirectory;

    @XStreamAlias("relativeComputationPath")
    public String relativeComputationPath;

    @XStreamAlias("originatingOS")
    public String originatingOS;

    @XStreamAlias("filenames")
    public Map<Integer, String> filenames = new HashMap<>();

    @XStreamAlias("isComputed")
    public Boolean isComputed;

    @XStreamAlias("sliderNmaRangeMin")
    public Integer sliderNmaRangeMin;

    @XStreamAlias("sliderNmaRangeMax")
    public Integer sliderNmaRangeMax;

    /**
     * Default constructor for deserialization.
     */
    public StorableNMAResult() {
        // For deserialization
    }

    /**
     * Creates a new StorableNMAResult from an NMAResult.
     *
     * @param nmaResult The NMAResult to store
     */
    public StorableNMAResult(NMAResult nmaResult) {
        id = nmaResult.getId();
        name = nmaResult.getName();
        type = nmaResult.getType();
        computationDirectory = nmaResult.getComputationDirectory();
        filenames = nmaResult.getFilenames();
        isComputed = nmaResult.getIsComputed();

        // Set the originating OS
        originatingOS = System.getProperty("os.name");

        // Calculate relative path if possible
        if (computationDirectory != null) {
            PathResolver pathResolver = Lookup.getDefault().lookup(PathResolver.class);
            if (pathResolver != null) {
                relativeComputationPath = pathResolver.createRelativePath(computationDirectory);
            }
        }
    }

    /**
     * Gets the computation directory, handling cross-platform path resolution
     * if needed.
     *
     * @param structureName The name of the structure for context
     * @return The resolved computation directory
     */
    public File getResolvedComputationDirectory(String structureName) {
        // Skip resolution if no directory is set
        if (computationDirectory == null) {
            return null;
        }

        // Sanitize the directory path first
        String sanitizedPath = PathSanitizer.sanitizePath(computationDirectory.getAbsolutePath());
        File sanitizedDir = new File(sanitizedPath);

        // If the sanitized path exists directly, use it
        if (sanitizedDir.exists()) {
            return sanitizedDir;
        }

        // Use PathResolver for more advanced resolution
        PathResolver pathResolver = Lookup.getDefault().lookup(PathResolver.class);
        if (pathResolver != null) {
            return pathResolver.resolveComputationDirectory(
                    computationDirectory,
                    relativeComputationPath,
                    structureName
            ).orElse(sanitizedDir); // Fall back to sanitized path if resolution fails
        }

        return sanitizedDir;
    }

    /**
     * Gets a specific file from the computation directory by type.
     *
     * @param fileType The type of file to get (e.g., "nma", "corr")
     * @param structureName The name of the structure for context
     * @return The resolved file, or null if not found
     */
    public File getFileByType(String fileType, String structureName) {
        // Sanitize the structure name and file type
        String cleanStructureName = PathSanitizer.sanitizeFilename(structureName);
        String cleanFileType = PathSanitizer.sanitizeFilename(fileType);

        // Create expected filename
        String expectedFilename = cleanStructureName + "_" + cleanFileType + ".dat";

        // Get resolved computation directory
        File resolvedDir = getResolvedComputationDirectory(structureName);
        if (resolvedDir == null) {
            return null;
        }

        // Check if file exists directly in the resolved directory
        File expectedFile = new File(resolvedDir, expectedFilename);
        if (expectedFile.exists()) {
            return expectedFile;
        }

        // Use PathResolver for more advanced resolution
        PathResolver pathResolver = Lookup.getDefault().lookup(PathResolver.class);
        if (pathResolver != null) {
            return pathResolver.resolveFilePath(
                    new File(resolvedDir, expectedFilename),
                    relativeComputationPath,
                    fileType,
                    structureName
            ).orElse(null);
        }

        return null;
    }
}
