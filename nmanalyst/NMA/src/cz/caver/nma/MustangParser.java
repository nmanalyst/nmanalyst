/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

/**
 *
 * @author Pierre
 */
import com.caversoft.structure.Structure;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.tuple.Pair;

public class MustangParser {

    Map<Pair<Structure, Structure>, Double> rmsds = new HashMap<>();
    Map<Structure, double[][]> translations = new HashMap<>();
    Map<Structure, double[][]> rotations = new HashMap<>();
    private Map<UUID, Structure> structureMap; // Pass this map from MustangWrapper
    private List<Structure> structureList; // Maintain the order

    public MustangParser(Map<UUID, Structure> structureMap) {
        this.structureMap = structureMap;
        this.structureList = new ArrayList<>(structureMap.values());
    }

    public void parse(String filename) {
        try {
            parseFile(filename);
        } catch (IOException e) {
            System.err.println("Error reading file: " + e.getMessage());
        }
    }

    public void parseFile(String filePath) throws IOException {

        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            int rmsdMatrixSize = 0;

            while ((line = reader.readLine()) != null) {
                if (rmsdPattern.matcher(line).matches()) {
                    // Read the first row of the RMSD matrix to determine its size
                    line = reader.readLine();
                    String[] columns = line.trim().split("\\s+");
                    rmsdMatrixSize = columns.length;

                    // jump over the column headline -----
                    line = reader.readLine();

                    // Read the entire RMSD matrix
                    double[][] rmsdMatrix = readMatrix(reader, rmsdMatrixSize - 1, rmsdMatrixSize + 1);

                    // Store the off-diagonal elements of the RMSD matrix with structure pairs as keys
                    for (int i = 0; i < rmsdMatrixSize - 1; i++) {
                        for (int j = i + 1; j < rmsdMatrixSize; j++) {
                            Structure struct1 = structureList.get(i);
                            Structure struct2 = structureList.get(j);
                            rmsds.put(Pair.of(struct1, struct2), rmsdMatrix[i][j + 1]);
                        }
                    }
                } else if (translationPattern.matcher(line).matches()) {
                    // Extract structure index from the line
                    int structIndex = extractStructureIndexFromLine(line);
                    double[][] translationVector = readMatrix(reader, 1, 3);
                    Structure struct = structureList.get(structIndex - 1); // Assuming indices start from 1
                    translations.put(struct, translationVector);
                } else if (rotationPattern.matcher(line).matches()) {
                    // Extract structure index from the line
                    int structIndex = extractStructureIndexFromLine(line);
                    double[][] rotationMatrix = readMatrix(reader, 3, 3);
                    Structure struct = structureList.get(structIndex - 1);
                    rotations.put(struct, rotationMatrix);
                }
            }
        }

        // Optional: Print the extracted data for debugging
        // System.out.println("RMSDs: " + rmsds);
        // System.out.println("Translations: " + translations);
        // System.out.println("Rotations: " + rotations);
    }

    private int extractStructureIndexFromLine(String line) {
        // Example line: "Traslation vector for struct 1 (filename.pdb):"
        Pattern indexPattern = Pattern.compile("struct\\s+(\\d+)");
        Matcher matcher = indexPattern.matcher(line);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        return -1; // Handle error case appropriately
    }

    private final Pattern rmsdPattern = Pattern.compile("^RMSD\\s+matrix.*");
    private final Pattern translationPattern = Pattern.compile("^Traslation\\s+vector\\s+for\\s+struct\\s+\\d+\\s+\\(.*\\.pdb\\):");
    private final Pattern rotationPattern = Pattern.compile("^Rotation\\s+matrix\\s+for\\s+struct\\s+\\d+\\s+\\(.*\\.pdb\\):");

    private double[][] readMatrix(BufferedReader reader, int numRows, int numColumns) throws IOException {
        double[][] matrix = new double[numRows][numColumns];
        Pattern pattern = Pattern.compile("(-?\\d+\\.\\d+)");

        for (int i = 0; i < numRows; i++) {
            String line = reader.readLine();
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
