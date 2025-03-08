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
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openide.NotifyDescriptor;
import org.openide.util.Lookup;

/**
 *
 * @author pierrebedoucha
 */
public class MustangWrapper {

    private String[] absolutPathPdbs;

    private File outputFile; // path to output file for alignment results

    private List<String> error = new ArrayList<>(); // error stream from stderr

    private static final Log LOG_NMA = new Log(Functions.class);

    private Map<Structure, List<String>> alignmentData; // Map of Structure to alignment data

    private final NMAController nmaController;

    List<Structure> structures;

    public MustangWrapper(String[] inputAbsolutPathPdbs, List<Structure> structures, File outputFile) {
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        this.absolutPathPdbs = inputAbsolutPathPdbs;
        this.outputFile = outputFile;
        this.structures = structures;
    }

    public List<Structure> getStructures() {
        return structures;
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

    /**
     * Reads the alignment data from a file and maps it to the corresponding
     * structures. This method now uses path-based structure matching instead of
     * relying on array indices.
     *
     * @param filepath Path to the alignment file (.afasta format)
     * @return Map of structures to their alignment data
     * @throws IOException If there's an error reading the file
     */
    public Map<Structure, List<String>> readAlignmentFromFile(String filepath) throws IOException {
        Map<Structure, List<String>> alignmentMap = new HashMap<>();
        Map<String, Structure> structurePathMap = createStructurePathMap();
        boolean isFromWorkspace = nmaController.isGlobalLoadingFromWorkspace();

        // Debug logging
        LOG_NMA.info("Reading alignment file: " + filepath);
        LOG_NMA.info("Available structures: " + getStructures().size());
        for (Structure s : getStructures()) {
            LOG_NMA.info("  Structure: " + s.getName() + ", Path: " + getStructurePath(s));
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(filepath)))) {
            String line;
            Structure currentStructure = null;
            int structureCpt = 0;
            List<String> currentAlignment = new ArrayList<>();
            List<String> pathEntries = new ArrayList<>();

            while ((line = reader.readLine()) != null) {
                if (line.startsWith(">")) {
                    // When we reach a new sequence, save the previous one
                    if (currentStructure != null && !currentAlignment.isEmpty()) {
                        alignmentMap.put(currentStructure, currentAlignment);
                    }
                    currentAlignment = new ArrayList<>();
                    currentStructure = null; // Reset currentStructure

                    // Extract the path from the header line (remove '>' and trim)
                    String structurePath = line.substring(1).trim();
                    pathEntries.add(structurePath);
                    LOG_NMA.info("Found alignment entry for: " + structurePath);

                    // Find matching structure - try different strategies
                    if (isFromWorkspace) {
                        // Strategy 1: Try to get by index from workspace structure indices
                        Map<Integer, Structure> structureIndices = nmaController.getStructureIndicesFromWorkspace();
                        if (structureIndices != null && structureIndices.containsKey(structureCpt)) {
                            currentStructure = structureIndices.get(structureCpt);
                            LOG_NMA.info("Matched structure by workspace index: " + currentStructure.getName());
                        }
                    }

                    // Strategy 2: If not found by index or not from workspace, try path matching
                    if (currentStructure == null) {
                        currentStructure = findStructureByPath(structurePath, structurePathMap);
                        if (currentStructure != null) {
                            LOG_NMA.info("Matched structure by path: " + currentStructure.getName());
                        }
                    }

                    // Strategy 3: Try to find by index in the structures list, but with bounds checking
                    if (currentStructure == null && structureCpt < getStructures().size()) {
                        currentStructure = getStructures().get(structureCpt);
                        LOG_NMA.info("Matched structure by list index: " + currentStructure.getName());
                    }

                    // Log if we couldn't match a structure
                    if (currentStructure == null) {
                        LOG_NMA.warn("Could not find structure for path: " + structurePath + " at index: " + structureCpt);
                    }

                    structureCpt++;
                } else if (!line.trim().isEmpty() && currentStructure != null) {
                    // Alignment data - only add if we have a valid structure
                    currentAlignment.add(line.trim());
                }
            }

            // Add the last alignment
            if (currentStructure != null && !currentAlignment.isEmpty()) {
                alignmentMap.put(currentStructure, currentAlignment);
            }

            // Log summary
            LOG_NMA.info("Read " + pathEntries.size() + " alignment entries, matched " + alignmentMap.size() + " structures");
            if (pathEntries.size() > alignmentMap.size()) {
                LOG_NMA.warn("Some alignment entries could not be matched to loaded structures.");
            }
        }

        return alignmentMap;
    }

    /**
     * Creates a map of structure paths to structure objects for quick lookup.
     *
     * @return Map with structure paths as keys and structures as values
     */
    private Map<String, Structure> createStructurePathMap() {
        Map<String, Structure> pathMap = new HashMap<>();
        for (Structure structure : getStructures()) {
            String path = getStructurePath(structure);
            if (path != null) {
                pathMap.put(path, structure);
                // Also add the filename without directory for more flexible matching
                File file = new File(path);
                pathMap.put(file.getName(), structure);
            }
        }
        return pathMap;
    }

    /**
     * Gets the primary file path for a structure.
     *
     * @param structure The structure
     * @return The file path, or null if not available
     */
    private String getStructurePath(Structure structure) {
        if (structure != null && !structure.getSources().isEmpty()) {
            return structure.getSources().get(0).getAbsolutePath();
        }
        return null;
    }

    /**
     * Finds a structure by its path using multiple matching strategies.
     *
     * @param path The path to search for
     * @param structurePathMap Map of paths to structures
     * @return The matching structure, or null if not found
     */
    private Structure findStructureByPath(String path, Map<String, Structure> structurePathMap) {
        // Try exact match first
        if (structurePathMap.containsKey(path)) {
            return structurePathMap.get(path);
        }

        // Try just the filename
        File file = new File(path);
        String fileName = file.getName();
        if (structurePathMap.containsKey(fileName)) {
            return structurePathMap.get(fileName);
        }

        // Try more flexible matching - the path might be different but contain the same filename
        for (Map.Entry<String, Structure> entry : structurePathMap.entrySet()) {
            if (entry.getKey().endsWith(fileName)) {
                return entry.getValue();
            }
        }

        return null;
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
