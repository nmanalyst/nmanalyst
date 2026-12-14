package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import java.io.*;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;

public class SingleNMAChartExport {

    private static final Log LOG_NMA = new Log(SingleNMAChartExport.class);

    /**
     * Saves the Single Normal Mode Chart data to binary files with improved
     * workspace tracking and precision.
     *
     * @param fileName The name of the output file.
     * @param dataset The NMADataset containing the data.
     * @param description Description of the file format.
     * @return List of all created files that should be included in the
     * workspace
     * @throws IOException If an I/O error occurs.
     */
    public static List<File> saveSingleNMAChart(String fileName, NMADataset dataset, String description) throws IOException {
        List<File> createdFiles = new ArrayList<>();

        // Binary files - main data file and sphere file using the same approach as CombineNMAChartExport
        File mainFile = new File(fileName);
        File sphereFile = new File(fileName + ".sphere");
        // Debug text file for human-readable output
        File debugFile = new File(fileName + ".debug.txt");

        // modes and spheres as the chart holds them, counted: the file is read back as modes x spheres in order
        List<NMADataItem> dataItems = dataset.getDataItems();
        int modeCount = (int) dataItems.stream().map(NMADataItem::getMode).distinct().count();
        int sphereCount = (int) dataItems.stream().map(NMADataItem::getSphere).distinct().count();
        if (dataItems.size() != modeCount * sphereCount) {
            ReasonLog.warn("The SNMV chart " + mainFile.getName() + " of " + structureOf(dataItems, mainFile)
                    + " is not saved: it holds " + dataItems.size() + " items, not " + modeCount + " modes x "
                    + sphereCount + " spheres, and would be read back with its rows shifted. The rest is saved.");
            return createdFiles;
        }

        LOG_NMA.info("Saving SingleNMAChart to: " + mainFile.getAbsolutePath());
        LOG_NMA.info("Saving spheres to: " + sphereFile.getAbsolutePath());
        LOG_NMA.info("Saving debug text file to: " + debugFile.getAbsolutePath());

        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(mainFile)));
                ObjectOutputStream oos = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(sphereFile)));
                PrintWriter debugWriter = new PrintWriter(new BufferedWriter(new FileWriter(debugFile)))) {

            // Write the description header
            String header1 = "# Single Normal Mode Chart from NMAnalyst";
            String header2 = "# Description: " + description;
            String header3 = "# Format: Binary. Each entry corresponds to the sphere data for each normal mode";

            dos.writeUTF(header1);
            dos.writeUTF(header2);
            dos.writeUTF(header3);

            // Write headers to debug file
            debugWriter.println(header1);
            debugWriter.println(header2);
            debugWriter.println(header3);
            debugWriter.println("# Debug file with human-readable content");
            debugWriter.println();

            // Write column headers for debug file
            debugWriter.println("Mode,SphereX,SphereY,SphereZ,SphereW,Overlap,Radius,RadiusChange,Fluctuation");

            // Write the dataset data
            dos.writeInt(modeCount);
            dos.writeInt(sphereCount);

            // Write counts to debug file
            debugWriter.println();
            debugWriter.println("# Total modes: " + modeCount);
            debugWriter.println("# Spheres per mode: " + sphereCount);
            debugWriter.println("# Total items: " + dataItems.size());
            debugWriter.println();

            // Write each data item
            for (NMADataItem item : dataItems) {
                // Mode number
                double modeNumber = item.getModeNumber();
                dos.writeDouble(modeNumber);

                // Using object serialization for spheres like in CombineNMAChartExport
                Vector4f sphere = item.getSphere();
                oos.writeObject(sphere);

                // Write properties to main file
                double overlap = item.getSphereOverlap();
                double radius = item.getSphereRadius();
                double radiusChange = item.getSphereRadiusChange();
                double fluctuation = item.getSphereFluctuation();

                dos.writeDouble(overlap);
                dos.writeDouble(radius);
                dos.writeDouble(radiusChange);
                dos.writeDouble(fluctuation);

                // Write to debug file with fixed precision formatting
                debugWriter.printf(java.util.Locale.ROOT, "%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f%n",
                        (int) modeNumber,
                        sphere.x, sphere.y, sphere.z, sphere.w,
                        overlap, radius, radiusChange, fluctuation);
            }

            LOG_NMA.info("Successfully wrote " + dataItems.size() + " items to chart files");
            debugWriter.println();
            debugWriter.println("# End of file");
        }

        // Add all created files to the return list
        createdFiles.add(mainFile);
        createdFiles.add(sphereFile);
        createdFiles.add(debugFile);

        return createdFiles;
    }

    /** The name of the structure of the chart's modes, or the start of the file's name when no mode has one. */
    private static String structureOf(List<NMADataItem> items, File file) {
        for (NMADataItem item : items) {
            NMA mode = item.getMode();
            if (mode != null && mode.getNmas() != null && mode.getNmas().getNMAResult() != null
                    && mode.getNmas().getNMAResult().getStructure() != null) {
                return mode.getNmas().getNMAResult().getStructure().getName();
            }
        }
        int cut = file.getName().indexOf("_single-nma");
        return cut > 0 ? file.getName().substring(0, cut) : file.getName();
    }

    /**
     * Loads binary data with enhanced validation to ensure data integrity.
     */
    private static boolean loadBinaryDataWithValidationDebug(File mainFile, File sphereFile, double amplitude,
            Map<Double, NMA> modeMap, List<NMADataItem> dataItemsToAdd,
            int tunnelInternalId) throws IOException {

        // Calculate buffer size for optimal performance
        int bufferSize = calculateOptimalBufferSize(mainFile.length());
        LOG_NMA.info("Using buffer size: " + bufferSize / 1024 + "KB for dataset");

        // Create a debug file for the sphere data
        File debugFile = new File(sphereFile.getAbsolutePath() + ".debug.txt");
        PrintWriter debugWriter = null;
        try {
            debugWriter = new PrintWriter(new BufferedWriter(new FileWriter(debugFile)));
            debugWriter.println("# Sphere Debug File - Created at loading time");
            debugWriter.println("# Original sphere file: " + sphereFile.getAbsolutePath());
            debugWriter.println("# File size: " + sphereFile.length() + " bytes");
            debugWriter.println("# Created: " + new Date());
            debugWriter.println();
        } catch (IOException e) {
            LOG_NMA.warn("Could not create debug file: " + e.getMessage());
        }

        // Check if sphere file has content before attempting to read
        List<Vector4f> allSpheres = new ArrayList<>();
        if (sphereFile.exists() && sphereFile.length() > 0) {
            if (debugWriter != null) {
                debugWriter.println("# Attempting to read sphere objects from file");
            }

            // Skip debug reading of sphere file completely - just note file exists
            if (debugWriter != null) {
                debugWriter.println("# Sphere file exists with size: " + sphereFile.length() + " bytes");
                debugWriter.println("# Skipping direct object reading to avoid EOF exceptions");
                debugWriter.println("# Will proceed with normal loading which uses the same file");
                debugWriter.println();
            }
        } else {
            if (debugWriter != null) {
                debugWriter.println("# WARNING: Sphere file is empty or doesn't exist!");
                debugWriter.println();
            }
        }

        // Now proceed with normal data loading
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(mainFile), bufferSize));
                ObjectInputStream ois = new ObjectInputStream(new BufferedInputStream(new FileInputStream(sphereFile), bufferSize))) {

            // Skip headers
            try {
                dis.readUTF(); // Skip header 1
                dis.readUTF(); // Skip header 2 
                dis.readUTF(); // Skip header 3
            } catch (EOFException e) {
                LOG_NMA.warn("Error reading headers (might be older format)");
                // Close streams
                dis.close();
                ois.close();

                // Close debug writer if open
                if (debugWriter != null) {
                    debugWriter.close();
                }

                // Try older format approach with the original files
                return loadBinaryDataWithoutHeaders(
                        new DataInputStream(new BufferedInputStream(new FileInputStream(mainFile))),
                        new ObjectInputStream(new BufferedInputStream(new FileInputStream(sphereFile))),
                        mainFile,
                        sphereFile,
                        amplitude,
                        modeMap,
                        dataItemsToAdd, tunnelInternalId);
            }

            // Read counts
            int modeCount = dis.readInt();
            int sphereCount = dis.readInt();
            LOG_NMA.info("File contains " + modeCount + " modes and " + sphereCount + " spheres");

            // Add counts to debug file
            if (debugWriter != null) {
                debugWriter.println("# Total modes: " + modeCount);
                debugWriter.println("# Spheres per mode: " + sphereCount);
                debugWriter.println("# Total expected objects: " + (modeCount * sphereCount));
                debugWriter.println();
            }

            if (modeCount <= 0 || sphereCount <= 0 || modeCount > 10000 || sphereCount > 10000) {
                LOG_NMA.warn("Invalid mode or sphere count: " + modeCount + " modes, " + sphereCount + " spheres");
                if (debugWriter != null) {
                    debugWriter.println("WARNING: Invalid mode or sphere counts detected");
                    debugWriter.close();
                }
                return false;
            }

            // Verify sphere file has enough objects
            if (sphereFile.length() < 100 * sphereCount) {
                LOG_NMA.warn("Sphere file seems too small for expected object count");
                if (debugWriter != null) {
                    debugWriter.println("WARNING: Sphere file size (" + sphereFile.length()
                            + " bytes) seems too small for expected object count");
                }
            }

            // Process data items with sphere debugging
            boolean result = readDataItemsWithDebug(dis, ois, modeCount, sphereCount, amplitude, tunnelInternalId, modeMap, dataItemsToAdd, debugWriter);

            // Close debug writer
            if (debugWriter != null) {
                debugWriter.close();
            }

            return result;
        } catch (Exception e) {
            LOG_NMA.error("Error loading chart data: " + e.getMessage(), e);
            if (debugWriter != null) {
                debugWriter.println("ERROR: " + e.getMessage());
                debugWriter.close();
            }
            return false;
        }
    }

    /**
     * Reads data items with additional debugging of sphere objects.
     */
    private static boolean readDataItemsWithDebug(DataInputStream dis, ObjectInputStream ois,
            int modeCount, int sphereCount, double amplitude, int tunnelInternalId,
            Map<Double, NMA> modeMap,
            List<NMADataItem> dataItemsToAdd, PrintWriter debugWriter) throws IOException {

        int itemsRead = 0;
        int validItemsAdded = 0;
        List<Vector4f> spheresRead = new ArrayList<>();

        try {
            // Read items until EOF or expected count
            int totalItems = modeCount * sphereCount;

            for (int i = 0; i < totalItems; i++) {
                try {
                    // Read mode number
                    double modeNumber = dis.readDouble();

                    // Read sphere using object deserialization
                    Vector4f sphere = null;
                    try {
                        Object obj = ois.readObject();
                        if (obj instanceof Vector4f) {
                            sphere = (Vector4f) obj;
                            spheresRead.add(sphere);

                            // Log sphere to debug file immediately
                            if (debugWriter != null) {
                                debugWriter.printf(java.util.Locale.ROOT, "Sphere[%d]: %.6f, %.6f, %.6f, %.6f (for mode %.0f)%n",
                                        spheresRead.size() - 1, sphere.x, sphere.y, sphere.z, sphere.w, modeNumber);
                            }
                        } else {
                            LOG_NMA.warn("Expected Vector4f but got: "
                                    + (obj != null ? obj.getClass().getName() : "null"));
                            if (debugWriter != null) {
                                debugWriter.println("WARNING: Expected Vector4f but got: "
                                        + (obj != null ? obj.getClass().getName() : "null")
                                        + " at position " + i);
                            }
                            continue;
                        }
                    } catch (ClassNotFoundException | ClassCastException e) {
                        LOG_NMA.warn("Error reading sphere object: " + e.getMessage());
                        if (debugWriter != null) {
                            debugWriter.println("ERROR reading sphere: " + e.getMessage() + " at position " + i);
                        }
                        continue;
                    }

                    // Read property values
                    double overlap = dis.readDouble();
                    double radius = dis.readDouble();
                    double radiusChange = dis.readDouble();
                    double fluctuation = dis.readDouble();

                    // Validate values
                    if (Double.isNaN(overlap) || Double.isNaN(radius)
                            || Double.isNaN(radiusChange) || Double.isNaN(fluctuation)) {
                        LOG_NMA.warn("Invalid property values (NaN) for mode " + modeNumber);
                        if (debugWriter != null) {
                            debugWriter.println("WARNING: Invalid property values (NaN) for mode " + modeNumber);
                        }
                        continue;
                    }

                    // Create data item
                    NMA mode = modeMap.get(modeNumber);
                    if (mode != null && sphere != null) {
                        NMADataItem item = new NMADataItem(0.0, new HashMap<>(), amplitude, sphere,
                                new HashMap<>(), new HashMap<>());
                        item.setMode(mode);

                        // === CRITICAL FIX: Cache sphere index from file position ===
                        // Items are stored in mode-major order: all spheres for mode 0, then mode 1, etc.
                        int sphereIndex = i % sphereCount;
                        item.setComputedSphereIdentity(sphereIndex, tunnelInternalId);

                        // Store values explicitly
                        if (overlap != 0) {
                            item.setSphereO(new SimpleEntry<>(sphere, overlap));
                        }

                        if (radius != 0) {
                            item.setSphereR(new SimpleEntry<>(sphere, radius));
                        }

                        // RadiusChange can be 0
                        item.setSphereD(new SimpleEntry<>(sphere, radiusChange));

                        if (fluctuation != 0) {
                            item.setSphereF(new SimpleEntry<>(sphere, fluctuation));
                        }

                        dataItemsToAdd.add(item);
                        validItemsAdded++;

                        // Log complete item details every 20 items to keep debug file size reasonable
                        if (debugWriter != null && validItemsAdded % 20 == 0) {
                            debugWriter.printf(java.util.Locale.ROOT, "Added Item[%d]: Mode=%d, Sphere=[%.3f,%.3f,%.3f,%.3f], "
                                    + "Values: O=%.4f, R=%.4f, D=%.4f, F=%.4f%n",
                                    validItemsAdded, mode.getNumber(),
                                    sphere.x, sphere.y, sphere.z, sphere.w,
                                    overlap, radius, radiusChange, fluctuation);
                        }
                    }

                    itemsRead++;
                } catch (EOFException e) {
                    // Reached end of file
                    LOG_NMA.info("Reached end of file after reading " + itemsRead + " items");
                    if (debugWriter != null) {
                        debugWriter.println("INFO: Reached end of file after reading " + itemsRead + " items");
                    }
                    break;
                }
            }

            if (itemsRead < totalItems) {
                LOG_NMA.warn("Expected " + totalItems + " items but read only " + itemsRead);
                if (debugWriter != null) {
                    debugWriter.println("WARNING: Expected " + totalItems + " items but read only " + itemsRead);
                }
            }

            // Summary of all spheres read
            if (debugWriter != null && !spheresRead.isEmpty()) {
                debugWriter.println("\n# Summary of all spheres read from file");
                for (int i = 0; i < spheresRead.size(); i++) {
                    Vector4f sphere = spheresRead.get(i);
                    debugWriter.printf(java.util.Locale.ROOT, "Sphere[%d]: %.6f, %.6f, %.6f, %.6f%n",
                            i, sphere.x, sphere.y, sphere.z, sphere.w);
                }
            }

            LOG_NMA.info("Successfully read " + itemsRead + " items and added " + validItemsAdded + " valid items");
            if (debugWriter != null) {
                debugWriter.println("\n# Loading summary");
                debugWriter.println("# Items read: " + itemsRead);
                debugWriter.println("# Valid items added: " + validItemsAdded);
                debugWriter.println("# Spheres read: " + spheresRead.size());
            }

            return validItemsAdded > 0;
        } catch (Exception e) {
            LOG_NMA.error("Error reading data items: " + e.getMessage(), e);
            if (debugWriter != null) {
                debugWriter.println("ERROR reading data items: " + e.getMessage());
            }
            return false;
        }
    }

    /**
     * Loads the Single Normal Mode Chart data from a binary file into an
     * NMADataset.
     *
     * @param fileName The name of the input file.
     * @param structure The structure for which to load data
     * @param amplitude The amplitude value to use
     * @param nmaController The NMA controller instance
     * @return The NMADataset containing the loaded data.
     * @throws IOException If an I/O error occurs.
     */
    public static NMADataset loadSingleNMAChart(String fileName, Structure structure,
            double amplitude, int tunnelInternalId, NMAController nmaController) throws IOException {
        LOG_NMA.info("Loading SingleNMAChart from file: " + fileName);
        NMADataset dataset = new NMADataset();

        File mainFile = new File(fileName);

        // Check if main file exists
        if (!mainFile.exists() || mainFile.length() == 0) {
            LOG_NMA.error("Main file does not exist or is empty: " + fileName);
            showUserNotification("Missing chart data file",
                    "The file " + fileName + " is missing or empty.\n"
                    + "Please recalculate the sphere chart.", JOptionPane.WARNING_MESSAGE);
            return dataset;
        }

        // STRICT DIRECTORY MATCHING: Only look in the same directory as the main file
        File parentDir = mainFile.getParentFile();
        File strictSphereFile = new File(parentDir, mainFile.getName() + ".sphere");

        if (!strictSphereFile.exists() || strictSphereFile.length() == 0) {
            LOG_NMA.error("Sphere file not found in expected directory: " + strictSphereFile.getAbsolutePath());
            showUserNotification("Missing sphere data file",
                    "The sphere data file was not found in the expected location.\n"
                    + "Please recalculate the sphere chart.", JOptionPane.WARNING_MESSAGE);
            return dataset;
        }

        LOG_NMA.info("Using strictly matched sphere file: " + strictSphereFile.getAbsolutePath());
        File sphereFile = strictSphereFile; // Use only the strict match

        LOG_NMA.info("Sphere file exists: " + sphereFile.exists() + ", size: " + sphereFile.length() + " bytes");
        LOG_NMA.info("Using data file: " + mainFile.getAbsolutePath());
        LOG_NMA.info("Using sphere file: " + sphereFile.getAbsolutePath());

        // Get NMA result for mode mapping
        Optional<NMAResult> optionalNmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (!optionalNmaResult.isPresent()) {
            LOG_NMA.error("No NMA result found for structure: " + structure.getName());
            return dataset;
        }

        List<NMA> listNMA = optionalNmaResult.get().getNMAs().getNMAList();
        Map<Double, NMA> modeMap = new HashMap<>();
        listNMA.forEach(nma -> modeMap.put((double) nma.getNumber(), nma));

        LOG_NMA.info("Prepared mode map with " + modeMap.size() + " modes for structure: " + structure.getName());

        List<NMADataItem> dataItemsToAdd = new ArrayList<>();

        // Call the enhanced loading method with proper validation
        try {
            boolean loadSuccess = loadBinaryDataWithValidationDebug(mainFile, sphereFile, amplitude, modeMap, dataItemsToAdd, tunnelInternalId);

            if (!loadSuccess || dataItemsToAdd.isEmpty()) {
                LOG_NMA.warn("Loading data failed or no data items loaded");
                showUserNotification("Empty Chart Data",
                        "No data items could be loaded for chart.\n"
                        + "Please recalculate the sphere chart.", JOptionPane.WARNING_MESSAGE);
                return dataset;
            }
        } catch (IOException e) {
            LOG_NMA.error("Error loading data files: " + e.getMessage(), e);
            showUserNotification("Data Load Error",
                    "Error loading chart data: " + e.getMessage() + "\n"
                    + "Please recalculate the sphere chart.", JOptionPane.ERROR_MESSAGE);
            return dataset;
        }

        // Pre-validate data items before adding to dataset
        List<NMADataItem> validatedItems = preValidateDataItems(dataItemsToAdd);
        if (!validatedItems.isEmpty()) {
            // Add valid items to dataset
            addWorkspaceLoadedItems(dataset, validatedItems);
            ensureDatasetProperties(nmaController, structure, dataset);

            LOG_NMA.info("Created dataset with " + validatedItems.size() + " validated items");
        } else {
            LOG_NMA.warn("No valid data items after validation");
            showUserNotification("Invalid Chart Data",
                    "No valid data items could be loaded for chart.\n"
                    + "Please recalculate the sphere chart.", JOptionPane.WARNING_MESSAGE);
        }

        return dataset;
    }

    /**
     * Loads binary data with enhanced validation to ensure data integrity.
     */
    private static boolean loadBinaryDataWithValidation(File mainFile, File sphereFile, double amplitude,
            Map<Double, NMA> modeMap, List<NMADataItem> dataItemsToAdd,
            int tunnelInternalId) throws IOException {

        // Calculate buffer size for optimal performance
        int bufferSize = calculateOptimalBufferSize(mainFile.length());
        LOG_NMA.info("Using buffer size: " + bufferSize / 1024 + "KB for dataset");

        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(mainFile), bufferSize));
                ObjectInputStream ois = new ObjectInputStream(new BufferedInputStream(new FileInputStream(sphereFile), bufferSize))) {

            // Skip headers
            try {
                dis.readUTF(); // Skip header 1
                dis.readUTF(); // Skip header 2 
                dis.readUTF(); // Skip header 3
            } catch (EOFException e) {
                LOG_NMA.warn("Error reading headers (might be older format)");
                // Close current streams
                dis.close();
                ois.close();
                // Try older format approach with the original files
                return loadBinaryDataWithoutHeaders(
                        new DataInputStream(new BufferedInputStream(new FileInputStream(mainFile))),
                        new ObjectInputStream(new BufferedInputStream(new FileInputStream(sphereFile))),
                        mainFile,
                        sphereFile,
                        amplitude,
                        modeMap,
                        dataItemsToAdd, tunnelInternalId);
            }

            // Read counts
            int modeCount = dis.readInt();
            int sphereCount = dis.readInt();
            LOG_NMA.info("File contains " + modeCount + " modes and " + sphereCount + " spheres");

            if (modeCount <= 0 || sphereCount <= 0 || modeCount > 10000 || sphereCount > 10000) {
                LOG_NMA.warn("Invalid mode or sphere count: " + modeCount + " modes, " + sphereCount + " spheres");
                return false;
            }

            // Verify sphere file has enough objects
            verifySphereFileObjectCount(sphereFile, modeCount * sphereCount);

            // Process data items
            return readDataItems(dis, ois, modeCount, sphereCount, amplitude, tunnelInternalId, modeMap, dataItemsToAdd);
        }
    }

    /**
     * Loads binary data without headers (for older format files).
     */
    /**
     * Loads binary data without headers (for older format files).
     */
    private static boolean loadBinaryDataWithoutHeaders(DataInputStream dis, ObjectInputStream ois,
            File mainFile, File sphereFile, double amplitude, Map<Double, NMA> modeMap,
            List<NMADataItem> dataItemsToAdd,
            int tunnelInternalId) throws IOException {

        try {
            // Try to guess counts by reading a small sample
            int estimatedModeCount = estimateModesFromContent(dis, ois);

            // Close the current streams
            dis.close();
            ois.close();

            // If we couldn't estimate, use default values
            if (estimatedModeCount <= 0) {
                LOG_NMA.warn("Could not estimate mode count, using default values");
                estimatedModeCount = 20; // Common default
            }

            // Reload streams from the beginning of the files
            DataInputStream newDis = new DataInputStream(new BufferedInputStream(new FileInputStream(mainFile)));
            ObjectInputStream newOis = new ObjectInputStream(new BufferedInputStream(new FileInputStream(sphereFile)));

            // Read until EOF with estimated counts
            LOG_NMA.info("Using estimated mode count: " + estimatedModeCount);
            int estimatedSphereCount = 50; // Common default

            return readDataItems(newDis, newOis, estimatedModeCount, estimatedSphereCount, amplitude, tunnelInternalId, modeMap, dataItemsToAdd);
        } catch (Exception e) {
            LOG_NMA.error("Error reading older format file: " + e.getMessage());
            return false;
        }
    }

    /**
     * Reads data items from the streams.
     */
    private static boolean readDataItems(DataInputStream dis, ObjectInputStream ois,
            int modeCount, int sphereCount, double amplitude, int tunnelInternalId,
            Map<Double, NMA> modeMap,
            List<NMADataItem> dataItemsToAdd) throws IOException {

        int itemsRead = 0;
        int validItemsAdded = 0;

        try {
            int totalItems = modeCount * sphereCount;

            for (int i = 0; i < totalItems; i++) {
                try {
                    // Read mode number
                    double modeNumber = dis.readDouble();

                    // Read sphere using object deserialization
                    Vector4f sphere = null;
                    try {
                        Object obj = ois.readObject();
                        if (obj instanceof Vector4f) {
                            sphere = (Vector4f) obj;
                        } else {
                            LOG_NMA.warn("Expected Vector4f but got: "
                                    + (obj != null ? obj.getClass().getName() : "null"));
                            continue;
                        }
                    } catch (ClassNotFoundException | ClassCastException e) {
                        LOG_NMA.warn("Error reading sphere object: " + e.getMessage());
                        continue;
                    }

                    // Read property values
                    double overlap = dis.readDouble();
                    double radius = dis.readDouble();
                    double radiusChange = dis.readDouble();
                    double fluctuation = dis.readDouble();

                    // Validate values
                    if (Double.isNaN(overlap) || Double.isNaN(radius)
                            || Double.isNaN(radiusChange) || Double.isNaN(fluctuation)) {
                        LOG_NMA.warn("Invalid property values (NaN) for mode " + modeNumber);
                        continue;
                    }

                    // Create data item
                    NMA mode = modeMap.get(modeNumber);
                    if (mode != null && sphere != null) {
                        NMADataItem item = new NMADataItem(0.0, new HashMap<>(), amplitude, sphere,
                                new HashMap<>(), new HashMap<>());
                        item.setMode(mode);

                        // === CRITICAL FIX: Cache sphere index from file position ===
                        // Items are stored in mode-major order, so sphere index = i % sphereCount
                        int sphereIndex = i % sphereCount;
                        item.setComputedSphereIdentity(sphereIndex, tunnelInternalId);

                        if (validItemsAdded < 5) {
                            LOG_NMA.info("DIAGNOSTIC: Set sphereId=" + sphereIndex + " for item " + validItemsAdded
                                    + ", verification: item.getSphereId()=" + item.getSphereId());
                        }

                        // Store values explicitly
                        if (overlap != 0) {
                            item.setSphereO(new SimpleEntry<>(sphere, overlap));
                        }

                        if (radius != 0) {
                            item.setSphereR(new SimpleEntry<>(sphere, radius));
                        }

                        // RadiusChange can be 0
                        item.setSphereD(new SimpleEntry<>(sphere, radiusChange));

                        if (fluctuation != 0) {
                            item.setSphereF(new SimpleEntry<>(sphere, fluctuation));
                        }

                        dataItemsToAdd.add(item);
                        validItemsAdded++;
                    }

                    itemsRead++;
                } catch (EOFException e) {
                    LOG_NMA.info("Reached end of file after reading " + itemsRead + " items");
                    break;
                }
            }

            if (itemsRead < totalItems) {
                LOG_NMA.warn("Expected " + totalItems + " items but read only " + itemsRead);
            }

            LOG_NMA.info("Successfully read " + itemsRead + " items and added " + validItemsAdded
                    + " valid items with cached sphere IDs (0 to " + (sphereCount - 1) + ")");
            return validItemsAdded > 0;
        } catch (Exception e) {
            LOG_NMA.error("Error reading data items: " + e.getMessage(), e);
            return false;
        }
    }

    /**
     * Verifies sphere file has enough serialized objects.
     */
    private static void verifySphereFileObjectCount(File sphereFile, int expectedCount) throws IOException {
        // This is a minimal validation that can optionally be extended
        if (sphereFile.length() < 100 * expectedCount) {
            LOG_NMA.warn("Sphere file seems too small for expected object count");
        }
    }

    /**
     * Estimates mode count from file content.
     */
    private static int estimateModesFromContent(DataInputStream dis, ObjectInputStream ois) {
        // Try to read a sample of data to estimate format
        try {
            // Remember stream positions
            dis.mark(1024 * 1024); // Mark with large buffer

            // Sample first 10 entries to detect patterns
            Map<Double, Integer> modeNumbers = new HashMap<>();
            for (int i = 0; i < 10; i++) {
                try {
                    double modeNumber = dis.readDouble();
                    ois.readObject(); // Skip sphere object
                    dis.readDouble(); // Skip overlap
                    dis.readDouble(); // Skip radius
                    dis.readDouble(); // Skip radius change
                    dis.readDouble(); // Skip fluctuation

                    modeNumbers.put(modeNumber, modeNumbers.getOrDefault(modeNumber, 0) + 1);
                } catch (Exception e) {
                    break;
                }
            }

            // Reset streams
            dis.reset();

            // Return number of unique modes found
            return modeNumbers.size();
        } catch (Exception e) {
            return -1; // Could not estimate
        }
    }

    /**
     * Pre-validates data items to ensure properties are correctly initialized
     */
    private static List<NMADataItem> preValidateDataItems(List<NMADataItem> items) {
        List<NMADataItem> validatedItems = new ArrayList<>();

        for (NMADataItem item : items) {
            if (item == null || item.getMode() == null || item.getSphere() == null) {
                continue;
            }

            // Ensure all property values are present in both string maps and direct fields
            ensurePropertyConsistency(item);

            validatedItems.add(item);
        }

        return validatedItems;
    }

    /**
     * Ensures property values are consistent across all storage mechanisms
     */
    private static void ensurePropertyConsistency(NMADataItem item) {
        Vector4f sphere = item.getSphere();
        if (sphere == null) {
            return;
        }

        // Cross-populate between HashMap and StringMap storage
        double overlapValue = Math.max(
                item.getSphereOverlap(),
                item.getDirectOverlap()
        );
        if (overlapValue > 0) {
            item.setSphereO(new SimpleEntry<>(sphere, overlapValue));
        }

        double radiusValue = Math.max(
                item.getSphereRadius(),
                item.getDirectRadius()
        );
        if (radiusValue > 0) {
            item.setSphereR(new SimpleEntry<>(sphere, radiusValue));
        }

        // For radius change, use the direct value as it can legitimately be 0
        item.setSphereD(new SimpleEntry<>(sphere, item.getDirectRadiusChange()));

        double fluctuationValue = Math.max(
                item.getSphereFluctuation(),
                item.getDirectFluctuation()
        );
        if (fluctuationValue > 0) {
            item.setSphereF(new SimpleEntry<>(sphere, fluctuationValue));
        }
    }

    /**
     * Special method for adding workspace-loaded items
     */
    private static void addWorkspaceLoadedItems(NMADataset dataset, List<NMADataItem> items) {
        // Phase 1: Add items without notifications or lookup table updates
        int refused = 0;
        for (NMADataItem item : items) {
            // Use super.addDataItem to bypass the lookup table population
            if (!dataset.addDataItemWithoutLookup(item)) {
                refused++;
            }
        }
        if (refused > 0) {
            // the dataset refuses an item whose id it already holds: the chart misses these cells
            LOG_NMA.warn("SNMV load: " + refused + " of " + items.size() + " items refused, their ids already held");
        }

        // Phase 2: Rebuild lookup tables explicitly
        dataset.rebuildLookupTables();

        // Phase 3: Update properties and notify
        dataset.updateDatasetProperties();
        dataset.fireDatasetModifiedEvent(items, false);
    }

    /**
     * Validate a sample item for debugging purposes with improved error
     * handling
     */
    private static void validateSampleItem(NMADataItem item) {
        try {
            if (item == null || item.getMode() == null || item.getSphere() == null) {
                LOG_NMA.warn("Cannot validate null item or item with null mode/sphere");
                return;
            }

            // Safe access to mode name and number with appropriate format specifiers
            String modeName = item.getMode().getName();
            int modeNumber = item.getMode().getNumber(); // Assuming this returns an int

            LOG_NMA.info(String.format(
                    "Sample item validation - Mode: %s (Number: %d), Sphere: [%.3f,%.3f,%.3f,%.3f]",
                    modeName,
                    modeNumber, // Using %d for integer
                    item.getSphere().x, item.getSphere().y, item.getSphere().z, item.getSphere().w
            ));

            LOG_NMA.info(String.format(
                    "Sample item properties - Overlap: %.4f, Radius: %.4f, RadiusChange: %.4f, Fluctuation: %.4f",
                    item.getSphereOverlap(),
                    item.getSphereRadius(),
                    item.getSphereRadiusChange(),
                    item.getSphereFluctuation()
            ));
        } catch (Exception ex) {
            // Don't let validation failure affect dataset loading
            LOG_NMA.warn("Error during item validation (non-critical): " + ex.getMessage());
        }
    }

    /**
     * Loads binary data from chart files with enhanced robustness and
     * performance. Handles both legacy and high-precision formats.
     *
     * @param mainFile The main data file
     * @param sphereFile The sphere data file
     * @param amplitude The amplitude value
     * @param modeMap Map of mode numbers to NMA objects
     * @param dataItemsToAdd List to add loaded data items to
     * @return true if data was loaded successfully
     */
    private static boolean loadBinaryData(File mainFile, File sphereFile, double amplitude,
            Map<Double, NMA> modeMap, List<NMADataItem> dataItemsToAdd) {

        // Calculate optimal buffer size for performance
        int bufferSize = calculateOptimalBufferSize(mainFile.length());
        LOG_NMA.info("Using buffer size: " + bufferSize / 1024 + "KB for dataset");

        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(mainFile), bufferSize));
                ObjectInputStream ois = new ObjectInputStream(new BufferedInputStream(new FileInputStream(sphereFile), bufferSize))) {

            // Read headers
            try {
                dis.readUTF(); // Skip header 1
                dis.readUTF(); // Skip header 2
                dis.readUTF(); // Skip header 3
            } catch (Exception e) {
                LOG_NMA.warn("Error reading headers: " + e.getMessage());
                // Continue anyway - headers are optional
            }

            // Read counts
            int modeCount = dis.readInt();
            int sphereCount = dis.readInt();
            LOG_NMA.info("File contains " + modeCount + " modes and " + sphereCount + " spheres");

            if (modeCount <= 0 || sphereCount <= 0 || modeCount > 10000 || sphereCount > 10000) {
                LOG_NMA.warn("Invalid mode or sphere count: " + modeCount + " modes, " + sphereCount + " spheres");
                return false;
            }

            // Process data in batches for better performance
            final int BATCH_SIZE = 1000;
            int totalItems = modeCount * sphereCount;
            int itemsAdded = 0;

            for (int batchStart = 0; batchStart < totalItems; batchStart += BATCH_SIZE) {
                int batchEnd = Math.min(batchStart + BATCH_SIZE, totalItems);
                int batchItemsAdded = 0;

                for (int i = batchStart; i < batchEnd; i++) {
                    try {
                        // Read mode number
                        double modeNumber = dis.readDouble();

                        // Read sphere object using object deserialization
                        Vector4f sphere = null;
                        try {
                            Object obj = ois.readObject();
                            if (obj instanceof Vector4f) {
                                sphere = (Vector4f) obj;
                            } else {
                                LOG_NMA.warn("Expected Vector4f but got: "
                                        + (obj != null ? obj.getClass().getName() : "null"));
                                continue;
                            }
                        } catch (ClassNotFoundException | ClassCastException e) {
                            LOG_NMA.warn("Error reading sphere object: " + e.getMessage());
                            continue;
                        }

                        // Read property values
                        double overlap = dis.readDouble();
                        double radius = dis.readDouble();
                        double radiusChange = dis.readDouble();
                        double fluctuation = dis.readDouble();

                        // Create data item
                        NMA mode = modeMap.get(modeNumber);
                        if (mode != null && sphere != null) {
                            NMADataItem item = new NMADataItem(0.0, new HashMap<>(), amplitude, sphere,
                                    new HashMap<>(), new HashMap<>());
                            item.setMode(mode);

                            // Store values explicitly
                            if (overlap != 0) {
                                item.setSphereO(new SimpleEntry<>(sphere, overlap));
                            }

                            if (radius != 0) {
                                item.setSphereR(new SimpleEntry<>(sphere, radius));
                            }

                            // RadiusChange can be 0
                            item.setSphereD(new SimpleEntry<>(sphere, radiusChange));

                            if (fluctuation != 0) {
                                item.setSphereF(new SimpleEntry<>(sphere, fluctuation));
                            }

                            dataItemsToAdd.add(item);
                            batchItemsAdded++;

                            // Log sample items for debugging
                            if (itemsAdded < 3) {
                                LOG_NMA.info(String.format(
                                        "Sample item %d: mode=%.0f, sphere=[%.6f,%.6f,%.6f,%.6f], values: O=%.4f, R=%.4f, D=%.4f, F=%.4f",
                                        itemsAdded + 1, modeNumber, sphere.x, sphere.y, sphere.z, sphere.w,
                                        overlap, radius, radiusChange, fluctuation));
                            }
                            itemsAdded++;
                        }

                    } catch (EOFException e) {
                        LOG_NMA.info("Reached end of file at batch " + batchStart + "-" + batchEnd);
                        break;
                    } catch (Exception e) {
                        LOG_NMA.warn("Error reading item: " + e.getMessage());
                    }
                }

                LOG_NMA.info("Added " + batchItemsAdded + " items in batch " + batchStart + "-" + batchEnd);

                // Allow GC for very large datasets
                if (totalItems > 50000 && (batchStart / BATCH_SIZE) % 10 == 0) {
                    System.gc();
                }
            }

            LOG_NMA.info("Successfully read and added " + itemsAdded + " items");
            return !dataItemsToAdd.isEmpty();

        } catch (Exception e) {
            LOG_NMA.error("Error loading chart data: " + e.getMessage(), e);
            return false;
        }
    }

    /**
     * Determines optimal buffer size based on available memory and dataset
     * size.
     *
     * @param fileSize Size of the file to read
     * @return Optimal buffer size in bytes
     */
    private static int calculateOptimalBufferSize(long fileSize) {
        // Get available memory
        long maxMemory = Runtime.getRuntime().maxMemory();
        long availableMemory = maxMemory - Runtime.getRuntime().totalMemory() + Runtime.getRuntime().freeMemory();

        // Base buffer size - default is 32KB
        int baseSize = 32 * 1024;

        // For small files, use a smaller buffer
        if (fileSize < 1024 * 1024) { // < 1MB
            return baseSize;
        }

        // For large files, scale up to 10% of available memory but cap at reasonable size
        long scaledSize = Math.min(availableMemory / 10, 8 * 1024 * 1024); // Cap at 8MB

        // Round to nearest power of 2 for best performance
        int powerOf2 = Integer.highestOneBit((int) scaledSize);
        return Math.max(powerOf2, baseSize);
    }

    /**
     * Ensure dataset has all necessary properties for display
     */
    private static void ensureDatasetProperties(NMAController nmaController, Structure structure, NMADataset dataset) {
        if (dataset == null || dataset.getDataItems().isEmpty()) {
            return;
        }

        LOG_NMA.info("Ensuring dataset properties for " + dataset.getDataItems().size() + " items");

        // Get required properties
        GenericProperty propertyOverlap = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);
        GenericProperty propertyRadius = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS);
        GenericProperty propertyRadiusChange = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE);
        GenericProperty propertyFluctuation = PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION);

        // Set default Z property for chart display
        nmaController.setSelGenericPropByStruct(structure, propertyOverlap);

        // Register properties with all data items
        for (NMADataItem item : dataset.getDataItems()) {
            if (!item.getProperties().contains(propertyOverlap)) {
                item.getProperties().add(propertyOverlap);
            }

            if (!item.getProperties().contains(propertyRadius)) {
                item.getProperties().add(propertyRadius);
            }

            if (!item.getProperties().contains(propertyRadiusChange)) {
                item.getProperties().add(propertyRadiusChange);
            }

            if (!item.getProperties().contains(propertyFluctuation)) {
                item.getProperties().add(propertyFluctuation);
            }
        }

        LOG_NMA.info("Dataset properties ensured successfully");
    }

    /**
     * Shows a notification to the user
     */
    private static void showUserNotification(String title, String message, int messageType) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(null, message, title, messageType);
        });
    }
}
