/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 *
 * @author pierrebedoucha
 */
public class MustangWrapper {

    private String[] absolutPathPdbs;

    private String outputFile; // path to output file for alignment results

    public MustangWrapper(String[] inputAbsolutPathPdbs, String outputFile) {
        this.absolutPathPdbs = inputAbsolutPathPdbs;
        this.outputFile = outputFile;
    }

    public List<List<String>> runAlignment() throws IOException, InterruptedException {
        List<String> output = new ArrayList<>();

        // Create Mustang path
        File currentDirectory = new File("");
        String myPath = currentDirectory.getAbsolutePath();
        List<String> myPathList = new LinkedList<>(Arrays.asList(myPath.split(Pattern.quote(File.separator))));
        if (!myPathList.get(myPathList.size() - 1).equals("caver_analyst")) {
            myPathList.remove(myPathList.size() - 1);
        }
        myPathList.add("cz.caver.nma");
        myPath = String.join(File.separator, myPathList);
        String mainMustangFolderAbs = myPath + File.separator + "lib" + File.separator + "mustang";
        File dir = new File(mainMustangFolderAbs);
        File[] directoryListing = dir.listFiles();
        int fileCpt = 0;
        int i = 0;

        String osName = System.getProperty("os.name").toLowerCase();
        String mustangPathMacOs = null;
        String mustangPathWin = null;
        if (directoryListing != null) {
            if (osName.contains("win")) {
                File subDir = new File(mainMustangFolderAbs + File.separator + "windows");
                for (File subChild : subDir.listFiles()) {
                    if (subChild.getName().contains("mustang")) {
                        mustangPathWin = subChild.getPath();
                        break;
                    }
                }
            } else {
                for (File child : directoryListing) {
                    mustangPathMacOs = child.getPath();
                    break;
                }
            }
        }

        // Construct the Mustang command-line
        //mustang -i 1cqw.pdb 1t3r.pdb -o testMustang -F fasta
        // Be carefull here: Only one chain is handled. If you want more than one
        //chain, just edit the PDB by removing the TER. The chains will then be treated as contiguous
        //mustang -i 1cqw.pdb 1bn6.pdb -o testMustang -F fasta ====> WORKED
        List<String> command = new ArrayList<>();
        if (mustangPathMacOs != null || mustangPathWin
                != null) {
            if (osName.contains("win")) {
                command.add(mustangPathWin);
            } else {
                command.add(mustangPathMacOs);
            }
            command.add("-i");
            for (String inputFile : absolutPathPdbs) {
                command.add(inputFile);
            }
            // RMSD
            command.add("-r");
            command.add("ON");
            // Format
            command.add("-F");
            command.add("fasta");
            //command.add("-F");
            //command.add("html");
            // Output
            command.add("-o");
            command.add(outputFile);
        }

        // Create a ProcessBuilder object to run Mustang as a subprocess
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        //Map<String, String> env = processBuilder.environment();
        //String path = "C:\\cygwin64\\bin;" + env.get("PATH");
        //processBuilder.environment().put("PATH", path);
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
        List<List<String>> alignment = readAlignmentFromFile(outputFile + ".afasta");

        String outputPrefix = "profile/visualization/str";
        splitMustangResultPdb(outputPrefix, "testMustang.pdb");

        replaceEndSeparator(outputPrefix);
        //renameToPdb("testMustang");
        return alignment;
    }

    private List<List<String>> readAlignmentFromFile(String filepath) throws IOException {
        List<List<String>> alignment = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(filepath)))) {
            String line;
            boolean readingAlignment = false;
            List<String> newAlignmnt = new ArrayList<>();
            while ((line = reader.readLine()) != null) {
                readingAlignment = !line.contains(".pdb") && !line.contains(System.lineSeparator()) && !line.equals("");
                if (readingAlignment) {
                    newAlignmnt.add(line);
                } else if (!newAlignmnt.isEmpty()) {
                    alignment.add(newAlignmnt);
                    newAlignmnt = new ArrayList<>();
                }
                if (!reader.ready()) {
                    alignment.add(newAlignmnt);
                }
            }
        }
        return alignment;
    }

    /**
     * Split of testMustang.pdb file containing all results as chains
     */
    public void splitMustangResultPdb(String outputPrefix, String inputFile) throws FileNotFoundException, IOException {
        int numChunks = absolutPathPdbs.length;

        Pattern pattern = Pattern.compile("^TER");
        BufferedReader reader = new BufferedReader(new FileReader(inputFile));
        String line = reader.readLine();
        int chunkNumber = 0;
        BufferedWriter writer = null;

        while (line != null) {
            if (chunkNumber == numChunks) {
                if (writer != null) {
                    writer.write(line);
                    writer.newLine();
                }
                break;
            }
            if (writer == null) {
                File directory = new File(outputPrefix);
                if (!directory.exists()) {
                    directory.mkdirs();
                }
                File splitFile = directory.toPath().resolve(String.format("%02d", chunkNumber)).toFile();
                writer = new BufferedWriter(new FileWriter(splitFile));
            }

            writer.write(line);
            writer.newLine();

            Matcher matcher = pattern.matcher(line);
            if (matcher.find()) {
                writer.close();
                writer = null;
                chunkNumber++;
            }
            line = reader.readLine();
        }

        reader.close();
    }

    /**
     * This code reads in a PDB file (identifier + ".pdb") and replaces any line
     * starting with "TER" with that line followed by "END". The output file is
     * named "identifier_END_sep.pdb".
     *
     * @throws IOException
     */
    public void replaceEndSeparator(String identifier) throws IOException {
        // input files from previous steps
        File dir = new File(identifier);
        File[] directoryListing = dir.listFiles();

        if (directoryListing != null) {
            for (File subChild : directoryListing) {
                String outputFileWithEnd = identifier + File.separator + subChild.getName() + "_END_sep.pdb";

                BufferedReader reader = new BufferedReader(new FileReader(subChild));
                BufferedWriter writer = new BufferedWriter(new FileWriter(outputFileWithEnd));

                String line = reader.readLine();
                while (line != null) {
                    if (line.startsWith("TER")) {
                        writer.write(line);
                        writer.newLine();
                        writer.write("END");
                        writer.newLine();
                    } else {
                        writer.write(line);
                        writer.newLine();
                    }
                    line = reader.readLine();
                }

                reader.close();
                writer.close();
            }
        }
    }

    /**
     * This command simply renames the file "identifier_END_sep.pdb" to
     * "identifier.pdb".
     */
    public void renameToPdb(String identifier) {
        String oldFilename = identifier + "_END_sep.pdb";
        String newFilename = identifier + ".pdb";

        File oldFile = new File(oldFilename);
        File newFile = new File(newFilename);

        boolean success = oldFile.renameTo(newFile);

        if (success) {
            System.out.println("File renamed successfully.");
        } else {
            System.out.println("Failed to rename file.");
        }
    }

    /**
     * filename = outputFile name default: testMustang+".rms_rot" pdbs= absolute
     * path list for all the pdbs
     */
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
