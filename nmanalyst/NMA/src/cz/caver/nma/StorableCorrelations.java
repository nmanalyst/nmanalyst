/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.nma.util.CrossPlatformWorkspaceManager;
import cz.caver.nma.util.PathSanitizer;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.openide.util.Lookup;

/**
 *
 * @author Pierre
 */
@WorkspaceType(uuid = StorableCorrelations.UUID,
        fieldOrder = {"computationDirectory", "relativeComputationPath", "originatingOS",
            "correlationThresholdNeg", "correlationThresholdPos",
            "correlationStrategyButton1State", "correlationFilterDistanceSelectionSlider",
            "matrixSelectionFilterJButtonState"})
public class StorableCorrelations {

    public static final String UUID = "ad7ffdab-bd76-4c43-ad89-ea2d19903504";

    @XStreamAlias("computationDirectory")
    public File computationDirectory;

    // Add these two new fields
    @XStreamAlias("relativeComputationPath")
    public String relativeComputationPath;

    @XStreamAlias("originatingOS")
    public String originatingOS;

    /**
     * Correlation Threshold
     */
    @XStreamAlias("correlationThresholdNeg")
    public float correlationThresholdNeg;

    @XStreamAlias("correlationThresholdPos")
    public float correlationThresholdPos;

    @XStreamAlias("correlationStrategyButton1State")
    public Boolean correlationStrategyButton1State;

    @XStreamAlias("correlationFilterDistanceSelectionSlider")
    public int correlationFilterDistanceSelectionSlider;

    @XStreamAlias("matrixSelectionFilterJButtonState")
    public Boolean matrixSelectionFilterJButtonState;

    /**
     * Creates a platform-independent relative path for better cross-platform
     * compatibility.
     *
     * @param directory The directory to create a relative path for
     */
    public void createRelativePath(File directory) {
        if (directory == null) {
            relativeComputationPath = null;
            return;
        }

        try {
            // Store the originating OS information
            originatingOS = System.getProperty("os.name");

            // Get standard base directories to try
            List<File> baseDirs = new ArrayList<>();

            // Add CAVER_HOME and nmanalyst directories
            Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
            if (cfg != null) {
                String caverHomeStr = (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
                if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
                    baseDirs.add(new File(caverHomeStr));
                    baseDirs.add(new File(caverHomeStr, CrossPlatformWorkspaceManager.CAVER_3_DIR));
                }
            }

            // Add user home and nmanalyst directories
            File userHome = new File(System.getProperty("user.home"));
            baseDirs.add(userHome);
            baseDirs.add(new File(userHome, "nmanalyst"));
            baseDirs.add(new File(userHome, "nmanalyst/caver3"));

            // Platform-specific standards
            if (PathSanitizer.isWindowsOS()) {
                baseDirs.add(new File("C:\\nmanalyst"));
                baseDirs.add(new File("C:\\nmanalyst\\caver3"));
            } else {
                baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
                baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Library/Application Support/nmanalyst"));
            }

            // Try to create relative path from each base directory
            Path directoryPath = directory.toPath();
            for (File baseDir : baseDirs) {
                if (!baseDir.exists()) {
                    continue;
                }

                Path basePath = baseDir.toPath();
                if (directoryPath.startsWith(basePath)) {
                    // Found a valid base path, create relative path using platform-independent format
                    String relativePath = basePath.relativize(directoryPath).toString();

                    // Store using forward slashes for platform independence
                    relativeComputationPath = relativePath.replace('\\', '/');
                    return;
                }
            }

            // If we couldn't create a relative path, store a marker to indicate this
            relativeComputationPath = "__ABSOLUTE_PATH__";

        } catch (Exception e) {
            relativeComputationPath = null;
        }
    }
}
