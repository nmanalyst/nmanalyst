/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openide.NotifyDescriptor;

/**
 *
 * @author pierrebedoucha
 */
public class MustangWrapper {

    private String[] absolutPathPdbs;

    private File outputFile; // path to output file for alignment results

    private List<String> error = new ArrayList<>(); // error stream from stderr

    private static final Log LOG_NMA = new Log(Functions.class);

    private Map<UUID, Structure> structureMap; // Map of UUID to Structure
    private Map<Structure, List<String>> alignmentData; // Map of Structure to alignment data

    public MustangWrapper(String[] inputAbsolutPathPdbs, List<Structure> structures, File outputFile) {
        this.absolutPathPdbs = inputAbsolutPathPdbs;
        this.outputFile = outputFile;
        this.structureMap = new HashMap<>();
        for (Structure structure : structures) {
            UUID uuid = structure.getUuid();
            structureMap.put(uuid, structure);
        }
    }

        // Getter for the structureMap
    public Map<UUID, Structure> getStructureMap() {
        return structureMap;
    }
    
    private String constructMustangPath(String osName) {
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
        return mustangPathMacOs == null ? mustangPathWin : mustangPathMacOs;
    }

    private List<String> constructCommand(String mustangExecutablePath) {
        List<String> command = new ArrayList<>();

        command.add(mustangExecutablePath);
        command.add("-i");
        for (String inputFile : absolutPathPdbs) {
            addToPdbFileEndIfNeeded(inputFile);
            fixPdbFileSpacing(inputFile);
            command.add(inputFile);
        }
        // RMSD
        command.add("-r");
        command.add("ON");
        // Format
        command.add("-F");
        command.add("fasta");
        // Output
        command.add("-o");
        command.add(outputFile.getAbsolutePath());

        return command;
    }

    private List<String> readProcessStreams(Process process) throws IOException {
        List<String> output = new ArrayList<>();
        BufferedReader stdout = new BufferedReader(new InputStreamReader(process.getInputStream()));
        BufferedReader stderr = new BufferedReader(new InputStreamReader(process.getErrorStream()));
        String line;
        while ((line = stdout.readLine()) != null) {
            output.add(line);
        }
        while ((line = stderr.readLine()) != null) {
            error.add(line);
            LOG_NMA.error("Mustang STDERR: " + line);
        }
        return output;
    }

    public Map<Structure, List<String>> runAlignmentReloaded() throws IOException {
        List<String> output = new ArrayList<>();

        String osName = System.getProperty("os.name").toLowerCase();

        // Create Mustang path
        String mustangExecutablePath = constructMustangPath(osName);

        // Find Mustang executable
        // Construct the Mustang command-line
        List<String> command = constructCommand(mustangExecutablePath);

        // Create a ProcessBuilder object to run Mustang as a subprocess
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        //Map<String, String> env = processBuilder.environment();
        //String path = "C:\\cygwin64\\bin;" + env.get("PATH");
        //processBuilder.environment().put("PATH", path);
        Process process;
        try {
            process = processBuilder.start();
        } catch (IOException e) {
            LOG_NMA.error("Failed to start Mustang process", e);
            Dialogs.showMessageDialog("<html><body>Failed to start Mustang process.</body></html>",
                    "NMA Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        // Read Mustang output and error streams
        try {
            output = readProcessStreams(process);
        } catch (IOException e) {
            LOG_NMA.error("Failed to read Mustang output", e);
            Dialogs.showMessageDialog("<html><body>Failed to read Mustang output.</body></html>",
                    "NMA Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        // Wait for the subprocess to complete and check exit status
        int exitCode;
        try {
            exitCode = process.waitFor();
        } catch (InterruptedException e) {
            LOG_NMA.error("Mustang process was interrupted", e);
            Dialogs.showMessageDialog("<html><body>Mustang process was interrupted.</body></html>",
                    "NMA Mustang Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        if (exitCode != 0) {
            LOG_NMA.error("Mustang alignment failed with exit code " + exitCode);
            if (!error.isEmpty()) {
                StringBuilder messageBuilder = new StringBuilder("<html><body>");
                messageBuilder.append("Mustang alignment failed.<br><br>");

                // Iterate over each error message and append it to the messageBuilder
                for (String errorMessage : error) {
                    // Directly append the errorMessage including the empty ones for visual spacing
                    messageBuilder.append(errorMessage).append("<br>");
                }

                messageBuilder.append("</body></html>");

                Dialogs.showMessageDialog(messageBuilder.toString(),
                        "NMA Mustang Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
            } else {
                Dialogs.showMessageDialog("<html><body>Mustang alignment failed.</body></html>",
                        "NMA Mustang Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
            }
            return null;
        } else {
            LOG_NMA.info("Mustang alignment completed successfully.");
            Dialogs.showMessageDialog("<html><body>Mustang alignment completed successfully.</body></html>",
                    "NMA Mustang Computation",
                    NotifyDescriptor.INFORMATION_MESSAGE);
        }

           // Post-process the alignment file to add UUIDs
    String alignmentFilePath = outputFile.getAbsolutePath() + ".afasta";
    addUUIDsToAlignmentFile(alignmentFilePath);
        
        // Read the alignment results from the modified output file
    Map<Structure, List<String>> alignment = readAlignmentFromFile(alignmentFilePath);

        return alignment;
    }

    public static void fixPdbFileSpacing(String inputFilePath) {
        Path path = Paths.get(inputFilePath);
        List<String> outputLines = new ArrayList<>();
        Pattern pattern = Pattern.compile("^ATOM\\s+(\\d+)\\s+(\\w+)"); // Regular expression to match ATOM lines

        try {
            List<String> lines = Files.readAllLines(path);

            String atomFormat = "";
            for (String line : lines) {
                if (line.startsWith("ATOM")) {
                    atomFormat = line.substring(67, 77);

                    Matcher matcher = pattern.matcher(line);

                    if (matcher.find()) {
                        String atomNumber = matcher.group(1);
                        String atomName = matcher.group(2);

                        if (line.charAt(matcher.start(2) - matcher.end(1)) != ' ' || line.charAt(matcher.start(2) - matcher.end(1) - 1) != ' ') {
                            line = line.substring(0, matcher.end(1)) + "  " + atomName + line.substring(matcher.end(2));
                        }
                    }

                    outputLines.add(line);
                } else if (line.startsWith("HETATM")) {
                    String hetatmFormat = line.substring(67, 77);
                    if (!hetatmFormat.equals(atomFormat)) {
                        String prefix = line.substring(0, 54);
                        String occupancy = line.substring(54, 60)/*.trim()*/;
                        String tempFactor = line.substring(60, 66)/*.trim()*/;
                        String extraChain = line.substring(72, 73)/*.trim()*/;
                        String elementSymbol = line.substring(76, 78)/*.trim()*/;
                        String chargeOnAtom = line.substring(78, 80)/*.trim()*/;
                        line = String.format("%s%s%s      %s    %s%s", prefix, occupancy, tempFactor, extraChain, elementSymbol, chargeOnAtom);
                    }
                    outputLines.add(line);
                } else {
                    outputLines.add(line);
                }
            }

            Files.write(path, outputLines, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void addToPdbFileEndIfNeeded(String filePath) {
        Path path = Paths.get(filePath);
        try {
            List<String> lines = Files.readAllLines(path);
            if (lines.isEmpty()) {
                System.out.println("The file is empty.");
                return;
            }

            String lastLine = lines.get(lines.size() - 1).trim();
            if (!lastLine.equalsIgnoreCase("END")) {
                try (RandomAccessFile raf = new RandomAccessFile(filePath, "rw")) {
                    long fileLength = raf.length();
                    raf.seek(fileLength);

                    // Check if the last character is a newline character
                    if (fileLength > 0) {
                        raf.seek(fileLength - 1);
                        int lastChar = raf.read();
                        if (lastChar != '\n' && lastChar != '\r') {
                            raf.writeBytes(System.lineSeparator());
                        }
                    }

                    raf.writeBytes("END");
                } catch (IOException e) {
                    System.err.println("Error writing to the file: " + e.getMessage());
                }
                System.out.println("Added 'END' to the file.");
            } else {
                System.out.println(String.format("The file %s already ends with 'END'.", filePath));
            }
        } catch (IOException e) {
            System.err.println("Error reading the file: " + e.getMessage());
        }
    }

    public void addUUIDsToAlignmentFile(String alignmentFilePath) throws IOException {
    // Mapping from file paths to UUIDs
    Map<String, UUID> filePathToUUIDMap = new HashMap<>();
    for (Structure structure : structureMap.values()) {
        String absolutePath = structure.getSources().get(0).getAbsolutePath();
        filePathToUUIDMap.put(absolutePath, structure.getUuid());
    }

    // Temporary file to write the modified alignment
    File tempFile = new File(alignmentFilePath + "_temp");
    try (BufferedReader reader = new BufferedReader(new FileReader(alignmentFilePath));
         BufferedWriter writer = new BufferedWriter(new FileWriter(tempFile))) {

        String line;
        while ((line = reader.readLine()) != null) {
            writer.write(line);
            writer.newLine();

            if (line.startsWith(">")) {
                // Extract the file path from the line
                String filePath = line.substring(1).trim(); // Remove '>' and trim

                // Get the UUID for this file path
                UUID uuid = filePathToUUIDMap.get(filePath);

                if (uuid != null) {
                    // Write the UUID in the next line with a clear separator
                    writer.write("#UUID:" + uuid.toString());
                    writer.newLine();
                } else {
                    // Handle the case where the file path is not found
                    System.err.println("UUID not found for file path: " + filePath);
                }
            }
        }
    }

    // Replace the original alignment file with the modified one
    Files.move(tempFile.toPath(), Paths.get(alignmentFilePath), StandardCopyOption.REPLACE_EXISTING);
}
    
public Map<Structure, List<String>> readAlignmentFromFile(String filepath) throws IOException {
    Map<Structure, List<String>> alignmentMap = new HashMap<>();
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(filepath)))) {
        String line;
        Structure currentStructure = null;
        List<String> currentAlignment = new ArrayList<>();
        while ((line = reader.readLine()) != null) {
            if (line.startsWith(">")) {
                // When we reach a new sequence, save the previous one
                if (currentStructure != null && !currentAlignment.isEmpty()) {
                    alignmentMap.put(currentStructure, currentAlignment);
                }
                currentAlignment = new ArrayList<>();
                currentStructure = null; // Reset currentStructure

                // The next line should be the UUID
                String uuidLine = reader.readLine();
                if (uuidLine != null && uuidLine.startsWith("#UUID:")) {
                    String uuidStr = uuidLine.substring(6).trim(); // Remove '#UUID:' prefix
                    UUID uuid = UUID.fromString(uuidStr);
                    currentStructure = structureMap.get(uuid);

                    if (currentStructure == null) {
                        System.err.println("Structure not found for UUID: " + uuidStr);
                        // Handle this case as needed (e.g., skip this alignment)
                    }
                } else {
                    System.err.println("UUID line missing or malformed after sequence identifier.");
                    // Handle this case as needed
                }
            } else if (!line.trim().isEmpty()) {
                // Alignment data
                currentAlignment.add(line.trim());
            }
        }
        // Add the last alignment
        if (currentStructure != null && !currentAlignment.isEmpty()) {
            alignmentMap.put(currentStructure, currentAlignment);
        }
    }
    return alignmentMap;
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
                if (!subChild.getName().contains("_END_sep.pdb")) {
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

    public File getOutputFile() {
        return outputFile;
    }

    public void setOutputFile(File outputFile) {
        this.outputFile = outputFile;
    }

}
