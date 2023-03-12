/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.regex.Pattern;

/**
 *
 * @author pierrebedoucha
 */
public class MustangWrapper {

    private String inputFile1; // path to input structure 1
    private String inputFile2; // path to input structure 2
    private String outputFile; // path to output file for alignment results

    public MustangWrapper(String inputFile1, String inputFile2, String outputFile) {
        this.inputFile1 = inputFile1;
        this.inputFile2 = inputFile2;
        this.outputFile = outputFile;
    }

    public List<String> runAlignment() throws IOException, InterruptedException {
        List<String> output = new ArrayList<String>();

        // Create Mustang path
        File currentDirectory = new File("");
        String myPath = currentDirectory.getAbsolutePath();
        List<String> myPathList = new LinkedList<>(Arrays.asList(myPath.split(Pattern.quote(File.separator))));
        if (!myPathList.get(myPathList.size() - 1).equals("caver_analyst")) {
            myPathList.remove(myPathList.size() - 1);
        }
        myPathList.add("cz.caver.nma");
        myPath = String.join(File.separator, myPathList);
        File dir = new File(myPath + File.separator + "lib" + File.separator + "mustang");
        File[] directoryListing = dir.listFiles();
        int fileCpt = 0;
        int i = 0;

        String mustangPath = null;
        if (directoryListing != null) {
            for (File child : directoryListing) {
                mustangPath = child.getPath();
                break;
            }
        }

        // Construct the Mustang command-line
        //mustang -i 1cqw.pdb 1t3r.pdb -o testMustang -F fasta
        // Be carefull here: Only one chain is handled. If you want more than one
        //chain, just edit the PDB by removing the TER. The chains will then be treated as contiguous
        //mustang -i 1cqw.pdb 1bn6.pdb -o testMustang -F fasta ====> WORKED
        List<String> command = new ArrayList<>();
        if (mustangPath != null) {
            command.add(mustangPath);
            command.add("-i");
            command.add(inputFile1);
            command.add(inputFile2);
            // RMSD
            command.add("-R");
            command.add("ON");
            // Format
            command.add("-F");
            command.add("fasta");
            command.add("-F");
            command.add("html");
            // Output
            command.add("-o");
            command.add(outputFile);
        }

        // Create a ProcessBuilder object to run Mustang as a subprocess
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        Process process = processBuilder.start();

        // Read Mustang output and error streams
        BufferedReader stdout = new BufferedReader(new InputStreamReader(process.getInputStream()));
        BufferedReader stderr = new BufferedReader(new InputStreamReader(process.getErrorStream()));
        String line;
        while ((line = stdout.readLine()) != null) {
            output.add(line);
        }
        while ((line = stderr.readLine()) != null) {
            System.err.println(line);
        }

        // Wait for the subprocess to complete and check exit status
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new RuntimeException("Mustang alignment failed with exit code " + exitCode);
        }

        // Read the alignment results from the output file
        List<String> alignment = readAlignmentFromFile(outputFile);
        return alignment;
    }

    private List<String> readAlignmentFromFile(String filepath) throws IOException {
        List<String> alignment = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(filepath)))) {
            String line;
            boolean readingAlignment = false;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("# Sequence alignment:")) {
                    readingAlignment = true;
                    continue;
                }
                if (readingAlignment) {
                    alignment.add(line);
                }
            }
        }
        return alignment;
    }

    public static void rmsdCluster(String filename, String[] pdbs) throws IOException {
        List<String> pdbList = new ArrayList<>(Arrays.asList(pdbs));
        pdbList.replaceAll(p -> p.endsWith(".ent") || p.endsWith(".pdb") || p.endsWith(".cif") ? p.substring(0, p.length() - 4) : p);

        List<List<Double>> matData = new ArrayList<>();
        BufferedReader br = new BufferedReader(new FileReader(filename));
        String line;
        int numPdbs = pdbList.size();
        for (int i = 0; i < numPdbs; i++) {
            line = br.readLine();
            String[] matString = line.substring(4).split(" ");
            List<Double> row = new ArrayList<>();
            for (String s : matString) {
                if (s.equals("---")) {
                    row.add(.0);
                } else {
                    row.add(Double.parseDouble(s));
                }
            }
            matData.add(row);
        }
        br.close();

        double[][] matArray = new double[numPdbs][numPdbs];
        for (int i = 0; i < numPdbs; i++) {
            List<Double> row = matData.get(i);
            for (int j = 0; j < numPdbs; j++) {
                matArray[i][j] = row.get(j);
            }
        }

        // Create a HierarchicalClustering instance
        AgglomerativeHierarchicalClustering hc = new AgglomerativeHierarchicalClustering(matArray);
        // Cluster the structures
        hc.cluster();
        // Get the sorted indices of the structures after clustering
        int[] sortedIndices = hc.getSortedIndices();

        List<String> reorderedPdbs = new ArrayList<>();
        for (int i = 0; i < numPdbs; i++) {
            reorderedPdbs.add(pdbList.get(sortedIndices[i]));
        }

        try (FileWriter writer = new FileWriter("rmsd_clustered.txt")) {
            writer.write(String.join("\t", reorderedPdbs) + "\n");
            for (int i = 0; i < numPdbs; i++) {
                List<Double> row = matData.get(sortedIndices[i]);
                writer.write(row.get(sortedIndices[0]).toString());
                for (int j = 1; j < numPdbs; j++) {
                    writer.write("\t" + row.get(sortedIndices[j]).toString());
                }
                writer.write("\n");
            }
        }
    }

}
