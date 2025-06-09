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
import java.util.LinkedHashMap;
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

    // In MustangWrapper.java - Enhanced version that preserves order
    /**
     * Reads the alignment data from a file and maps it to the corresponding
     * structures. CRITICAL: This method now returns alignment data in the EXACT
     * order from the file, which is essential for correct transformation
     * application.
     *
     * @param filepath Path to the alignment file (.afasta format)
     * @return Map of structures to their alignment data
     * @throws IOException If there's an error reading the file
     */
    public Map<Structure, List<String>> readAlignmentFromFile(String filepath) throws IOException {
        Map<Structure, List<String>> alignmentMap = new LinkedHashMap<>(); // Use LinkedHashMap to preserve order

        // When loading from workspace, we need to match structures based on the order in the file
        boolean isFromWorkspace = nmaController.isGlobalLoadingFromWorkspace();

        LOG_NMA.info("Reading alignment file: " + filepath + " (from workspace: " + isFromWorkspace + ")");
        LOG_NMA.info("Available structures for matching: " + getStructures().size());

        // Build comprehensive mapping for structure matching
        Map<String, Structure> pathToStructureMap = createStructurePathMap();

        // Also track the order of structures as they appear in the file
        List<Structure> orderedStructures = new ArrayList<>();
        List<String> pathsInOrder = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(filepath)))) {
            String line;
            Structure currentStructure = null;
            List<String> currentAlignment = new ArrayList<>();

            while ((line = reader.readLine()) != null) {
                if (line.startsWith(">")) {
                    // Save previous alignment if exists
                    if (currentStructure != null && !currentAlignment.isEmpty()) {
                        alignmentMap.put(currentStructure, new ArrayList<>(currentAlignment));
                    }

                    // Reset for new structure
                    currentAlignment = new ArrayList<>();

                    // Extract path and find matching structure
                    String structurePath = line.substring(1).trim();
                    pathsInOrder.add(structurePath);
                    LOG_NMA.info("Processing alignment entry " + pathsInOrder.size() + ": " + structurePath);

                    // Find matching structure
                    currentStructure = findStructureByPath(structurePath, pathToStructureMap);
                    if (currentStructure == null) {
                        currentStructure = findStructureByFlexibleMatching(structurePath);
                    }

                    if (currentStructure != null) {
                        orderedStructures.add(currentStructure);
                        LOG_NMA.info("  -> Matched to structure: " + currentStructure.getName());

                        // Verify this is the expected structure if loading from workspace
                        if (isFromWorkspace && pathsInOrder.size() == 1) {
                            LOG_NMA.info("  -> This is the REFERENCE structure (first in alignment)");
                        }
                    } else {
                        LOG_NMA.warn("  -> No match found for: " + structurePath);
                        // Still track the position for order preservation
                        orderedStructures.add(null);
                    }

                } else if (!line.trim().isEmpty() && currentStructure != null) {
                    // Alignment sequence data
                    currentAlignment.add(line.trim());
                }
            }

            // Add the last alignment
            if (currentStructure != null && !currentAlignment.isEmpty()) {
                alignmentMap.put(currentStructure, currentAlignment);
            }
        }

        // Log summary of alignment order
        LOG_NMA.info("=== Alignment Order Summary ===");
        LOG_NMA.info("Total entries in file: " + pathsInOrder.size());
        LOG_NMA.info("Successfully matched: " + alignmentMap.size());
        for (int i = 0; i < orderedStructures.size(); i++) {
            Structure s = orderedStructures.get(i);
            String path = pathsInOrder.get(i);
            if (s != null) {
                LOG_NMA.info("  Position " + (i + 1) + ": " + s.getName()
                        + (i == 0 ? " [REFERENCE]" : "") + " <- " + path);
            } else {
                LOG_NMA.info("  Position " + (i + 1) + ": <not found> <- " + path);
            }
        }
        LOG_NMA.info("==============================");

        return alignmentMap;
    }

    /**
     * Enhanced structure path mapping that handles more variations. This is
     * critical for matching structures when paths differ between save and load.
     */
    private Map<String, Structure> createStructurePathMap() {
        Map<String, Structure> pathMap = new HashMap<>();

        for (Structure structure : getStructures()) {
            // Add structure name variations
            pathMap.put(structure.getName(), structure);
            pathMap.put(structure.getName().toLowerCase(), structure);
            pathMap.put(structure.getName().toUpperCase(), structure);

            // Add path-based mappings
            if (!structure.getSources().isEmpty()) {
                String fullPath = structure.getSources().get(0).getAbsolutePath();
                File file = new File(fullPath);

                // Full path
                pathMap.put(fullPath, structure);

                // Normalized path (forward slashes)
                pathMap.put(fullPath.replace('\\', '/'), structure);

                // Filename variations
                String filename = file.getName();
                pathMap.put(filename, structure);
                pathMap.put(filename.toLowerCase(), structure);
                pathMap.put(filename.toUpperCase(), structure);

                // Without extension
                String nameNoExt = filename.replaceFirst("[.][^.]+$", "");
                pathMap.put(nameNoExt, structure);
                pathMap.put(nameNoExt.toLowerCase(), structure);
                pathMap.put(nameNoExt.toUpperCase(), structure);

                // PDB code extraction (e.g., "1z8o" from "1z8o_A.pdb")
                String[] parts = nameNoExt.split("_");
                if (parts.length > 0) {
                    String pdbCode = parts[0];
                    pathMap.put(pdbCode, structure);
                    pathMap.put(pdbCode.toLowerCase(), structure);
                    pathMap.put(pdbCode.toUpperCase(), structure);
                }

                // Try matching just the PDB directory structure
                String pathLower = fullPath.toLowerCase();
                if (pathLower.contains("pdb") || pathLower.contains("pymol")) {
                    // Extract the final meaningful part of the path
                    String[] pathParts = fullPath.split("[/\\\\]");
                    if (pathParts.length >= 2) {
                        String lastTwo = pathParts[pathParts.length - 2] + "/" + pathParts[pathParts.length - 1];
                        pathMap.put(lastTwo, structure);
                    }
                }
            }
        }

        LOG_NMA.debug("Created path map with " + pathMap.size() + " entries for " + getStructures().size() + " structures");
        return pathMap;
    }

    /**
     * Flexible structure matching that tries multiple strategies. This handles
     * cases where paths might not match exactly.
     *
     * @param structurePath The path from the alignment file
     * @return The matched Structure or null if not found
     */
    private Structure findStructureByFlexibleMatching(String structurePath) {
        // Extract filename from path
        File file = new File(structurePath);
        String filename = file.getName();
        String filenameNoExt = filename.replaceFirst("[.][^.]+$", "");
        String pdbCode = filenameNoExt.split("_")[0];

        LOG_NMA.debug("Flexible matching for: " + structurePath);
        LOG_NMA.debug("  Filename: " + filename);
        LOG_NMA.debug("  PDB code: " + pdbCode);

        // Try each available structure
        for (Structure s : getStructures()) {
            // Match by structure name (case insensitive)
            if (s.getName().equalsIgnoreCase(pdbCode)
                    || s.getName().equalsIgnoreCase(filenameNoExt)) {
                LOG_NMA.debug("  Matched by name: " + s.getName());
                return s;
            }

            // Match by source file
            if (!s.getSources().isEmpty()) {
                String sourcePath = s.getSources().get(0).getAbsolutePath();
                File sourceFile = new File(sourcePath);
                String sourceFilename = sourceFile.getName();

                // Check if filenames match
                if (sourceFilename.equalsIgnoreCase(filename)) {
                    LOG_NMA.debug("  Matched by filename: " + sourceFilename);
                    return s;
                }

                // Check if PDB codes match
                String sourcePdbCode = sourceFilename.replaceFirst("[.][^.]+$", "").split("_")[0];
                if (sourcePdbCode.equalsIgnoreCase(pdbCode)) {
                    LOG_NMA.debug("  Matched by PDB code: " + sourcePdbCode);
                    return s;
                }
            }
        }

        return null;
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
