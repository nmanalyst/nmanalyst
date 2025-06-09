package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.tuple.Pair;

public class MustangParser {

    private static final Log LOG_NMA = new Log(Functions.class);

    private Map<Pair<Structure, Structure>, Double> rmsds = new HashMap<>();
    private Map<Structure, double[][]> translations = new HashMap<>();
    private Map<Structure, double[][]> rotations = new HashMap<>();

    private List<Structure> structureList; // Maintain the order
    private final Map<Integer, Structure> structureIndexMap = new HashMap<>(); // Map for index-based lookups

    public MustangParser(List<Structure> structureList) {
        if (structureList == null || structureList.isEmpty()) {
            throw new IllegalArgumentException("Structure list cannot be null or empty");
        }

        this.structureList = structureList;

        // Initialize the index map for robust structure lookup
        // CRITICAL: Maintain 1-based indexing that matches Mustang output
        for (int i = 0; i < structureList.size(); i++) {
            Structure struct = structureList.get(i);
            if (struct != null) {
                structureIndexMap.put(i + 1, struct); // 1-based indexing

                // Log if this is the reference structure
                if (i == 0) {
                    LOG_NMA.info("Reference structure at index 1: " + struct.getName());
                }
            }
        }

        LOG_NMA.info("MustangParser initialized with " + structureList.size()
                + " entries (" + structureIndexMap.size() + " non-null structures):");

        // Log the complete ordered list
        for (int i = 0; i < structureList.size(); i++) {
            Structure s = structureList.get(i);
            if (s != null) {
                String marker = (i == 0) ? " [REFERENCE]" : "";
                LOG_NMA.info("  [" + (i + 1) + "] " + s.getName() + marker
                        + (s.getSources().isEmpty() ? "" : " - " + s.getSources().get(0).getName()));
            } else {
                LOG_NMA.info("  [" + (i + 1) + "] <null placeholder>");
            }
        }
    }

    /**
     * Enhanced RMSD matrix processing that correctly handles structure
     * ordering. The RMSD matrix size should match the number of structures in
     * the original alignment.
     */
    private void processRmsdMatrix(BufferedReader reader) throws IOException {
        // Read the first row to determine matrix size
        String line = reader.readLine();
        if (line == null) {
            LOG_NMA.warn("Unexpected end of file when reading RMSD matrix header");
            return;
        }

        String[] columns = line.trim().split("\\s+");
        int rmsdMatrixSize = columns.length;
        LOG_NMA.info("RMSD matrix size: " + rmsdMatrixSize + " (structure list size: " + structureList.size() + ")");

        // Validate matrix size matches our structure list
        if (structureList.size() != rmsdMatrixSize) {
            LOG_NMA.warn("CRITICAL: Structure list size (" + structureList.size()
                    + ") differs from RMSD matrix size (" + rmsdMatrixSize + ")");
            LOG_NMA.warn("This may indicate structures were added/removed after alignment computation");
        }

        // Skip separator line
        line = reader.readLine();
        if (line == null) {
            LOG_NMA.warn("Unexpected end of file when reading RMSD matrix separator");
            return;
        }

        // Read the RMSD matrix
        double[][] rmsdMatrix = readMatrix(reader, rmsdMatrixSize - 1, rmsdMatrixSize + 1);

        // Process RMSD values maintaining the original order
        int validPairs = 0;
        int skippedPairs = 0;

        for (int i = 0; i < Math.min(rmsdMatrixSize - 1, structureList.size()); i++) {
            for (int j = i + 1; j < Math.min(rmsdMatrixSize, structureList.size()); j++) {
                Structure struct1 = getStructureByIndex(i);
                Structure struct2 = getStructureByIndex(j);

                if (struct1 != null && struct2 != null) {
                    double rmsdValue = rmsdMatrix[i][j + 1]; // Offset by 1 due to matrix format
                    rmsds.put(Pair.of(struct1, struct2), rmsdValue);

                    // Log reference structure RMSDs
                    if (i == 0) {
                        LOG_NMA.debug("RMSD[" + struct1.getName() + " (REF), " + struct2.getName() + "] = " + rmsdValue);
                    } else {
                        LOG_NMA.debug("RMSD[" + struct1.getName() + ", " + struct2.getName() + "] = " + rmsdValue);
                    }
                    validPairs++;
                } else {
                    skippedPairs++;
                    String s1Name = (struct1 == null) ? "null" : struct1.getName();
                    String s2Name = (struct2 == null) ? "null" : struct2.getName();
                    LOG_NMA.debug("Skipping RMSD for [" + s1Name + ", " + s2Name + "]");
                }
            }
        }

        LOG_NMA.info("Processed RMSD matrix: " + validPairs + " valid pairs, " + skippedPairs + " skipped");
    }

    /**
     * Process transformation matrices ensuring the reference structure is
     * handled correctly.
     */
    private void processTranslationVector(BufferedReader reader, String headerLine) throws IOException {
        int structIndex = extractStructureIndexFromLine(headerLine);
        LOG_NMA.info("Processing translation vector for structure index: " + structIndex);

        if (structIndex <= 0) {
            LOG_NMA.warn("Invalid structure index in translation header: " + headerLine);
            readMatrix(reader, 1, 3); // Still read to advance the file
            return;
        }

        double[][] translationVector = readMatrix(reader, 1, 3);
        Structure struct = getStructureByStructIndex(structIndex);

        if (struct != null) {
            translations.put(struct, translationVector);

            // Check if this is the reference structure
            if (structIndex == 1) {
                // Verify it's zero translation
                boolean isZero = Math.abs(translationVector[0][0]) < 1e-6
                        && Math.abs(translationVector[0][1]) < 1e-6
                        && Math.abs(translationVector[0][2]) < 1e-6;

                if (isZero) {
                    LOG_NMA.info("Reference structure " + struct.getName() + " has zero translation (correct)");
                } else {
                    LOG_NMA.error("WARNING: Reference structure " + struct.getName() + " has non-zero translation!");
                    LOG_NMA.error("  Translation: [" + translationVector[0][0] + ", "
                            + translationVector[0][1] + ", " + translationVector[0][2] + "]");
                }
            } else {
                LOG_NMA.info("Added translation for structure: " + struct.getName() + " (index " + structIndex + ")");
            }
        } else {
            LOG_NMA.info("Skipping translation for index " + structIndex + " (structure not in current workspace)");
        }
    }

    private void processRotationMatrix(BufferedReader reader, String headerLine) throws IOException {
        int structIndex = extractStructureIndexFromLine(headerLine);
        LOG_NMA.info("Processing rotation matrix for structure index: " + structIndex);

        if (structIndex <= 0) {
            LOG_NMA.warn("Invalid structure index in rotation header: " + headerLine);
            readMatrix(reader, 3, 3); // Still read to advance the file
            return;
        }

        double[][] rotationMatrix = readMatrix(reader, 3, 3);
        Structure struct = getStructureByStructIndex(structIndex);

        if (struct != null) {
            rotations.put(struct, rotationMatrix);

            // Check if this is the reference structure
            if (structIndex == 1) {
                // Verify it's identity matrix
                boolean isIdentity = isIdentityMatrix(rotationMatrix);

                if (isIdentity) {
                    LOG_NMA.info("Reference structure " + struct.getName() + " has identity rotation (correct)");
                } else {
                    LOG_NMA.error("WARNING: Reference structure " + struct.getName() + " has non-identity rotation!");
                    // Log the actual matrix for debugging
                    for (int i = 0; i < 3; i++) {
                        LOG_NMA.error("  [" + rotationMatrix[i][0] + ", "
                                + rotationMatrix[i][1] + ", " + rotationMatrix[i][2] + "]");
                    }
                }
            } else {
                LOG_NMA.info("Added rotation for structure: " + struct.getName() + " (index " + structIndex + ")");
            }
        } else {
            LOG_NMA.info("Skipping rotation for index " + structIndex + " (structure not in current workspace)");
        }
    }

    /**
     * Helper to check if a matrix is identity (within tolerance).
     */
    private boolean isIdentityMatrix(double[][] matrix) {
        if (matrix == null || matrix.length != 3 || matrix[0].length != 3) {
            return false;
        }

        double tolerance = 1e-6;
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                double expected = (i == j) ? 1.0 : 0.0;
                if (Math.abs(matrix[i][j] - expected) > tolerance) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Gets a structure by list index with bounds checking. Handles null entries
     * in the structure list.
     *
     * @param index The 0-based index
     * @return The structure, or null if index is out of bounds or entry is null
     */
    private Structure getStructureByIndex(int index) {
        if (index >= 0 && index < structureList.size()) {
            Structure struct = structureList.get(index);
            if (struct == null) {
                LOG_NMA.debug("Structure at index " + index + " is null (placeholder)");
            }
            return struct;
        }
        LOG_NMA.warn("Structure index out of bounds: " + index + ", list size: " + structureList.size());
        return null;
    }

    /**
     * Gets a structure by its 1-based index from the Mustang file. Enhanced to
     * handle null placeholders properly.
     *
     * @param structIndex The 1-based structure index
     * @return The structure, or null if not found or is a placeholder
     */
    private Structure getStructureByStructIndex(int structIndex) {
        // First try the index map
        if (structureIndexMap.containsKey(structIndex)) {
            Structure struct = structureIndexMap.get(structIndex);
            LOG_NMA.debug("Found structure for index " + structIndex + ": "
                    + (struct != null ? struct.getName() : "<null>"));
            return struct;
        }

        // Fall back to direct list access
        int listIndex = structIndex - 1;
        if (listIndex >= 0 && listIndex < structureList.size()) {
            Structure struct = structureList.get(listIndex);
            if (struct == null) {
                LOG_NMA.debug("Structure at Mustang index " + structIndex + " is a null placeholder");
            } else {
                LOG_NMA.debug("Found structure for index " + structIndex + " via list: " + struct.getName());
            }
            return struct;
        }

        LOG_NMA.warn("Structure not found for Mustang index: " + structIndex
                + ". Valid indices in map: " + structureIndexMap.keySet());
        return null;
    }

    /**
     * Parses the alignment file to extract rotation, translation, and RMSD
     * data.
     *
     * @param filename The path to the alignment file
     */
    public void parse(String filename) {
        try {
            LOG_NMA.info("Parsing alignment file: " + filename);
            parseFile(filename);
            LOG_NMA.info("Successfully parsed alignment file");
            LOG_NMA.info("  - RMSD entries: " + rmsds.size());
            LOG_NMA.info("  - Translation entries: " + translations.size());
            LOG_NMA.info("  - Rotation entries: " + rotations.size());
        } catch (IOException e) {
            LOG_NMA.error("Error reading alignment file: " + filename, e);
        } catch (Exception e) {
            LOG_NMA.error("Unexpected error parsing alignment file: " + filename, e);
        }
    }

    /**
     * Parses the alignment file and extracts structural alignment data.
     * Enhanced with robust error handling and bounds checking.
     *
     * @param filePath Path to the alignment file
     * @throws IOException If there's an error reading the file
     */
    public void parseFile(String filePath) throws IOException {
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;

            while ((line = reader.readLine()) != null) {
                try {
                    if (rmsdPattern.matcher(line).matches()) {
                        // Process RMSD matrix
                        processRmsdMatrix(reader);
                    } else if (translationPattern.matcher(line).matches()) {
                        // Process translation vector
                        processTranslationVector(reader, line);
                    } else if (rotationPattern.matcher(line).matches()) {
                        // Process rotation matrix
                        processRotationMatrix(reader, line);
                    }
                } catch (Exception e) {
                    LOG_NMA.error("Error processing line: " + line, e);
                    // Continue processing other sections even if one fails
                }
            }
        }
    }

    /**
     * Extracts the structure index from a header line.
     *
     * @param line The header line
     * @return The structure index, or -1 if not found
     */
    private int extractStructureIndexFromLine(String line) {
        // Example line: "Traslation vector for struct 1 (filename.pdb):"
        Pattern indexPattern = Pattern.compile("struct\\s+(\\d+)");
        Matcher matcher = indexPattern.matcher(line);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        LOG_NMA.warn("Failed to extract structure index from line: " + line);
        return -1;
    }

    private final Pattern rmsdPattern = Pattern.compile("^RMSD\\s+matrix.*");
    private final Pattern translationPattern = Pattern.compile("^Traslation\\s+vector\\s+for\\s+struct\\s+\\d+\\s+\\(.*\\.pdb\\):");
    private final Pattern rotationPattern = Pattern.compile("^Rotation\\s+matrix\\s+for\\s+struct\\s+\\d+\\s+\\(.*\\.pdb\\):");

    /**
     * Reads a matrix of the specified dimensions from the reader.
     *
     * @param reader The reader positioned at the start of the matrix
     * @param numRows The number of rows to read
     * @param numColumns The number of columns to read
     * @return The matrix of values
     * @throws IOException If there's an error reading the file
     */
    private double[][] readMatrix(BufferedReader reader, int numRows, int numColumns) throws IOException {
        double[][] matrix = new double[numRows][numColumns];
        Pattern pattern = Pattern.compile("(-?\\d+\\.\\d+)");

        for (int i = 0; i < numRows; i++) {
            String line = reader.readLine();
            if (line == null) {
                LOG_NMA.warn("Unexpected end of file when reading matrix row " + i);
                break;
            }

            Matcher matcher = pattern.matcher(line);
            int j = 0;

            while (matcher.find() && j < numColumns) {
                matrix[i][j] = Double.parseDouble(matcher.group());
                j++;
            }
        }

        return matrix;
    }

    public Map<Pair<Structure, Structure>, Double> getRmsds() {
        return rmsds;
    }

    public Map<Structure, double[][]> getTranslations() {
        return translations;
    }

    public Map<Structure, double[][]> getRotations() {
        return rotations;
    }

}
