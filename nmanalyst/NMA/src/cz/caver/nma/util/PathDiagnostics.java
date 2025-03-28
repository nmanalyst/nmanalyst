package cz.caver.nma.util;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Utility class for diagnosing and reporting path resolution problems. This
 * helps with debugging cross-platform issues and provides recovery suggestions.
 */
public class PathDiagnostics {

    private static final Log LOG = new Log(Functions.class);
    private static final Map<String, List<PathResolutionAttempt>> resolutionHistory = new ConcurrentHashMap<>();

    /**
     * Records a path resolution attempt for diagnostics.
     *
     * @param originalPath The original path
     * @param resolvedPath The resolved path (if successful)
     * @param successful Whether the resolution was successful
     * @param structureName The structure name for context
     * @param strategy The strategy used for resolution
     */
    public static void recordAttempt(
            String originalPath,
            Optional<File> resolvedPath,
            boolean successful,
            String structureName,
            String strategy) {

        if (originalPath == null) {
            return;
        }

        PathResolutionAttempt attempt = new PathResolutionAttempt(
                originalPath,
                resolvedPath.map(File::getAbsolutePath).orElse(null),
                successful,
                System.currentTimeMillis(),
                strategy
        );

        resolutionHistory.computeIfAbsent(structureName, k -> new ArrayList<>()).add(attempt);

        // Log the attempt
        if (successful) {
            LOG.info("Path resolution successful for structure " + structureName
                    + ": " + originalPath + " -> " + resolvedPath.get().getAbsolutePath()
                    + " using strategy: " + strategy);
        } else {
            LOG.warn("Path resolution failed for structure " + structureName
                    + ": " + originalPath + " using strategy: " + strategy);
        }
    }

    /**
     * Gets diagnostics information for path resolution failures.
     *
     * @param structureName The structure name
     * @return Diagnostic information as a string
     */
    public static String getDiagnostics(String structureName) {
        List<PathResolutionAttempt> attempts = resolutionHistory.getOrDefault(structureName, Collections.EMPTY_LIST);

        StringBuilder sb = new StringBuilder();
        sb.append("Path Resolution Diagnostics for structure: ").append(structureName).append("\n\n");

        if (attempts.isEmpty()) {
            sb.append("No resolution attempts recorded.");
            return sb.toString();
        }

        // Count success/failure
        long successCount = attempts.stream().filter(a -> a.successful).count();
        long failureCount = attempts.size() - successCount;

        sb.append("Summary: ").append(successCount).append(" successful, ")
                .append(failureCount).append(" failed attempts\n\n");

        // List attempts
        sb.append("Resolution History:\n");
        for (int i = 0; i < attempts.size(); i++) {
            PathResolutionAttempt attempt = attempts.get(i);
            sb.append(i + 1).append(". ").append(attempt.strategy)
                    .append(" [").append(attempt.successful ? "SUCCESS" : "FAILURE").append("]\n")
                    .append("   Original: ").append(attempt.originalPath).append("\n");

            if (attempt.resolvedPath != null) {
                sb.append("   Resolved: ").append(attempt.resolvedPath).append("\n");
            }
            sb.append("\n");
        }

        // Add system information
        sb.append("System Information:\n")
                .append("OS: ").append(System.getProperty("os.name")).append(" ")
                .append(System.getProperty("os.version")).append("\n")
                .append("Java: ").append(System.getProperty("java.version")).append("\n")
                .append("User Home: ").append(System.getProperty("user.home")).append("\n");

        return sb.toString();
    }

    /**
     * Exports diagnostics information to a file.
     *
     * @param outputFile The file to write diagnostics to
     * @return True if successful, false otherwise
     */
    public static boolean exportDiagnostics(File outputFile) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(outputFile))) {
            writer.println("NMAnalyst Path Resolution Diagnostics");
            writer.println("=====================================");
            writer.println();

            for (String structureName : resolutionHistory.keySet()) {
                writer.println(getDiagnostics(structureName));
                writer.println("\n-----------------------------------\n");
            }

            return true;
        } catch (IOException e) {
            LOG.error("Error exporting diagnostics: " + e.getMessage());
            return false;
        }
    }

    /**
     * Suggests recovery options for failed path resolutions.
     *
     * @param structureName The structure name
     * @return List of recovery suggestions
     */
    public static List<RecoverySuggestion> getSuggestions(String structureName) {
        List<PathResolutionAttempt> attempts = resolutionHistory.getOrDefault(structureName, Collections.EMPTY_LIST);
        List<RecoverySuggestion> suggestions = new ArrayList<>();

        // If we have no attempts or all attempts were successful, no need for suggestions
        if (attempts.isEmpty() || attempts.stream().allMatch(a -> a.successful)) {
            return suggestions;
        }

        // Filter to just failed attempts
        List<PathResolutionAttempt> failedAttempts = attempts.stream()
                .filter(a -> !a.successful)
                .collect(Collectors.toList());

        // Check what strategies were attempted
        boolean triedOriginalPath = failedAttempts.stream()
                .anyMatch(a -> a.strategy.equals("Original Path"));
        boolean triedTransformation = failedAttempts.stream()
                .anyMatch(a -> a.strategy.equals("Path Transformation"));
        boolean triedRelative = failedAttempts.stream()
                .anyMatch(a -> a.strategy.equals("Relative Path"));
        boolean triedStandard = failedAttempts.stream()
                .anyMatch(a -> a.strategy.equals("Standard Locations"));

        // Get an example of the original path
        String examplePath = failedAttempts.stream()
                .map(a -> a.originalPath)
                .findFirst()
                .orElse("");

        // Generate suggestions based on what was tried
        if (triedOriginalPath && !examplePath.isEmpty()) {
            // Check if path exists but isn't accessible
            File file = new File(examplePath);
            if (file.exists() && !file.canRead()) {
                suggestions.add(new RecoverySuggestion(
                        "Check file permissions",
                        "The path exists but may not be readable: " + examplePath,
                        "Ensure the user has read permissions on the file and all parent directories."
                ));
            } else {
                suggestions.add(new RecoverySuggestion(
                        "Create missing directory",
                        "The path does not exist: " + examplePath,
                        "Create the missing directory structure manually in the expected location."
                ));
            }
        }

        if (triedTransformation) {
            suggestions.add(new RecoverySuggestion(
                    "Configure path mappings",
                    "Path transformation failed between operating systems",
                    "Configure platform-specific path mappings in the configuration file: "
                    + System.getProperty("user.home") + File.separator + "nmanalyst_path_mappings.properties"
            ));
        }

        if (triedRelative) {
            suggestions.add(new RecoverySuggestion(
                    "Check base directories",
                    "Relative path resolution failed",
                    "Ensure the base directories exist. Standard base directories include: "
                    + System.getProperty("user.home") + "/nmanalyst, /Users/username/nmanalyst, C:\\nmanalyst, etc."
            ));
        }

        if (triedStandard) {
            suggestions.add(new RecoverySuggestion(
                    "Manual file placement",
                    "Could not find files in standard locations",
                    "Manually create the directory structure: " + structureName + " in one of the standard locations "
                    + "and copy the data files there."
            ));
        }

        // General suggestion
        suggestions.add(new RecoverySuggestion(
                "Re-export workspace on this system",
                "Cross-platform path resolution failed",
                "If you have the original data, reload it on this system and export a new workspace file."
        ));

        return suggestions;
    }

    /**
     * Creates a recovery file with a directory structure for a given structure.
     *
     * @param structureName The structure name
     * @return The created directory for recovery
     */
    public static Optional<File> createRecoveryStructure(String structureName) {
        try {
            // Create a recovery directory in the user's home
            File recoveryBase = new File(System.getProperty("user.home"), "nmanalyst_recovery");
            File structureDir = new File(recoveryBase, structureName);

            // Create the directory structure
            Files.createDirectories(structureDir.toPath());

            // Create a README file with instructions
            File readmeFile = new File(structureDir, "README.txt");
            try (PrintWriter writer = new PrintWriter(new FileWriter(readmeFile))) {
                writer.println("NMAnalyst Recovery Structure for " + structureName);
                writer.println("============================================");
                writer.println();
                writer.println("Place the following files in this directory to recover workspace data:");
                writer.println("1. " + structureName + "_nma.dat - Normal modes data");
                writer.println("2. " + structureName + "_corr.dat - Correlation data (if available)");
                writer.println("3. " + structureName + "_single-nma.dat - Single NMA chart data (if available)");
                writer.println("4. " + structureName + "_combine-nma.dat - Combined NMA chart data (if available)");
                writer.println();
                writer.println("After placing these files, restart the application and reload the workspace.");
            }

            return Optional.of(structureDir);
        } catch (IOException e) {
            LOG.error("Error creating recovery structure: " + e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Class representing a path resolution attempt.
     */
    private static class PathResolutionAttempt {

        final String originalPath;
        final String resolvedPath;
        final boolean successful;
        final long timestamp;
        final String strategy;

        PathResolutionAttempt(String originalPath, String resolvedPath, boolean successful, long timestamp, String strategy) {
            this.originalPath = originalPath;
            this.resolvedPath = resolvedPath;
            this.successful = successful;
            this.timestamp = timestamp;
            this.strategy = strategy;
        }
    }

    /**
     * Class representing a recovery suggestion.
     */
    public static class RecoverySuggestion {

        private final String title;
        private final String description;
        private final String action;

        public RecoverySuggestion(String title, String description, String action) {
            this.title = title;
            this.description = description;
            this.action = action;
        }

        public String getTitle() {
            return title;
        }

        public String getDescription() {
            return description;
        }

        public String getAction() {
            return action;
        }
    }
}
