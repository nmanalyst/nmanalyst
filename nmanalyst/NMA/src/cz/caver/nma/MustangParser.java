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
        this.structureList = structureList;
        
        // Initialize the index map for more robust structure lookup
        for (int i = 0; i < structureList.size(); i++) {
            structureIndexMap.put(i + 1, structureList.get(i)); // 1-based indexing
        }
        
        LOG_NMA.info("MustangParser initialized with " + structureList.size() + " structures");
    }

    /**
     * Parses the alignment file to extract rotation, translation, and RMSD data.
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
     * Processes the RMSD matrix section of the alignment file.
     * 
     * @param reader The reader positioned at the start of the RMSD matrix
     * @throws IOException If there's an error reading the file
     */
    private void processRmsdMatrix(BufferedReader reader) throws IOException {
        // Read the first row of the RMSD matrix to determine its size
        String line = reader.readLine();
        if (line == null) {
            LOG_NMA.warn("Unexpected end of file when reading RMSD matrix header");
            return;
        }
        
        String[] columns = line.trim().split("\\s+");
        int rmsdMatrixSize = columns.length;
        LOG_NMA.info("RMSD matrix size: " + rmsdMatrixSize);

        // jump over the column headline -----
        line = reader.readLine();
        if (line == null) {
            LOG_NMA.warn("Unexpected end of file when reading RMSD matrix separator");
            return;
        }

        // Read the entire RMSD matrix
        double[][] rmsdMatrix = readMatrix(reader, rmsdMatrixSize - 1, rmsdMatrixSize + 1);

        // Store the off-diagonal elements of the RMSD matrix with structure pairs as keys
        for (int i = 0; i < rmsdMatrixSize - 1; i++) {
            for (int j = i + 1; j < rmsdMatrixSize; j++) {
                // Get structures with bounds checking
                Structure struct1 = getStructureByIndex(i);
                Structure struct2 = getStructureByIndex(j);
                
                if (struct1 != null && struct2 != null) {
                    rmsds.put(Pair.of(struct1, struct2), rmsdMatrix[i][j + 1]);
                }
            }
        }
    }

    /**
     * Processes a translation vector from the alignment file.
     * 
     * @param reader The reader positioned at the start of the translation vector
     * @param headerLine The header line containing the structure index
     * @throws IOException If there's an error reading the file
     */
    private void processTranslationVector(BufferedReader reader, String headerLine) throws IOException {
        // Extract structure index from the line
        int structIndex = extractStructureIndexFromLine(headerLine);
        LOG_NMA.info("Processing translation vector for structure index: " + structIndex);
        
        if (structIndex <= 0) {
            LOG_NMA.warn("Invalid structure index in translation header: " + headerLine);
            // Skip the data lines
            readMatrix(reader, 1, 3);
            return;
        }
        
        double[][] translationVector = readMatrix(reader, 1, 3);
        Structure struct = getStructureByStructIndex(structIndex);
        
        if (struct != null) {
            translations.put(struct, translationVector);
            LOG_NMA.info("Added translation for structure: " + struct.getName());
        } else {
            LOG_NMA.warn("Structure not found for index: " + structIndex);
        }
    }

    /**
     * Processes a rotation matrix from the alignment file.
     * 
     * @param reader The reader positioned at the start of the rotation matrix
     * @param headerLine The header line containing the structure index
     * @throws IOException If there's an error reading the file
     */
    private void processRotationMatrix(BufferedReader reader, String headerLine) throws IOException {
        // Extract structure index from the line
        int structIndex = extractStructureIndexFromLine(headerLine);
        LOG_NMA.info("Processing rotation matrix for structure index: " + structIndex);
        
        if (structIndex <= 0) {
            LOG_NMA.warn("Invalid structure index in rotation header: " + headerLine);
            // Skip the data lines
            readMatrix(reader, 3, 3);
            return;
        }
        
        double[][] rotationMatrix = readMatrix(reader, 3, 3);
        Structure struct = getStructureByStructIndex(structIndex);
        
        if (struct != null) {
            rotations.put(struct, rotationMatrix);
            LOG_NMA.info("Added rotation for structure: " + struct.getName());
        } else {
            LOG_NMA.warn("Structure not found for index: " + structIndex);
        }
    }

    /**
     * Gets a structure by list index with bounds checking.
     * 
     * @param index The 0-based index
     * @return The structure, or null if index is out of bounds
     */
    private Structure getStructureByIndex(int index) {
        if (index >= 0 && index < structureList.size()) {
            return structureList.get(index);
        }
        LOG_NMA.warn("Structure index out of bounds: " + index + ", list size: " + structureList.size());
        return null;
    }

    /**
     * Gets a structure by its 1-based index from the Mustang file.
     * 
     * @param structIndex The 1-based structure index
     * @return The structure, or null if not found
     */
    private Structure getStructureByStructIndex(int structIndex) {
        // First try the index map
        if (structureIndexMap.containsKey(structIndex)) {
            return structureIndexMap.get(structIndex);
        }
        
        // Fall back to list index if possible
        int listIndex = structIndex - 1;
        return getStructureByIndex(listIndex);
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