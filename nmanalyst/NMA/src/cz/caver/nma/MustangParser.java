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
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javafx.util.Pair;

public class MustangParser {

    Map<Pair<Integer, Integer>, Double> rmsds = new HashMap<>();
    List<double[][]> translations = new ArrayList<>();
    List<double[][]> rotations = new ArrayList<>();

    private final Pattern rmsdPattern = Pattern.compile("^RMSD\\s+matrix.*");
    private final Pattern translationPattern = Pattern.compile("^Traslation\\s+vector\\s+for\\s+struct\\s+\\d+\\s+\\(.*\\.pdb\\):");
    private final Pattern rotationPattern = Pattern.compile("^Rotation\\s+matrix\\s+for\\s+struct\\s+\\d+\\s+\\(.*\\.pdb\\):");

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
                            rmsds.put(new Pair<>(i + 1, j + 1), rmsdMatrix[i][j + 1]);
                        }
                    }
                } else if (translationPattern.matcher(line).matches()) {
                    double[][] translationVector = readMatrix(reader, 1, 3);
                    translations.add(translationVector);
                } else if (rotationPattern.matcher(line).matches()) {
                    // Read the next 3 lines containing the rotation matrix values
                    double[][] rotationMatrix = readMatrix(reader, 3, 3);
                    rotations.add(rotationMatrix);
                }
            }
        }

        // Print the extracted data
        System.out.println("RMSDs: " + rmsds);
        System.out.println("Translations: " + translations);
        System.out.println("Rotations: " + rotations);
    }

    private double[][] readMatrix(BufferedReader reader, int numRows, int numColumns) throws IOException {
        double[][] matrix = new double[numRows][numColumns];

        for (int i = 0; i < numRows; i++) {
            String line = reader.readLine();
            String[] values = line.trim().split("\\s+");

            for (int j = 0; j < numColumns; j++) {
                String value = values[j].replaceAll("[^0-9.-]", ""); // Remove non-numeric characters
                if (!value.isEmpty() && !value.equals("---")) {
                    matrix[i][j] = Double.parseDouble(value);
                } else {
                    matrix[i][j] = 0.0;
                }
            }
        }

        return matrix;
    }

    public Map<Pair<Integer, Integer>, Double> getRmsds() {
        return rmsds;
    }

    public List<double[][]> getTranslations() {
        return translations;
    }

    public List<double[][]> getRotations() {
        return rotations;
    }

}
