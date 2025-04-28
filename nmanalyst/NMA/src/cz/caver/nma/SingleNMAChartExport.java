package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import java.io.*;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;

public class SingleNMAChartExport {

    private static final Log LOG_NMA = new Log(Functions.class);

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

        // Binary files - main data file and precise sphere file
        File mainFile = new File(fileName);
        File sphereFile = new File(fileName + ".sphere");

        LOG_NMA.info("Saving SingleNMAChart to: " + mainFile.getAbsolutePath());
        LOG_NMA.info("Saving spheres to: " + sphereFile.getAbsolutePath());

        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(mainFile), 8192));
                DataOutputStream sphereDos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(sphereFile), 8192))) {

            // Write the description header
            String header1 = "# Single Normal Mode Chart from NMAnalyst";
            String header2 = "# Description: " + description;
            String header3 = "# Format: Binary V2. High precision sphere coordinates";

            dos.writeUTF(header1);
            dos.writeUTF(header2);
            dos.writeUTF(header3);

            // Write similar headers to sphere file for validation
            sphereDos.writeUTF(header1);
            sphereDos.writeUTF(header2);
            sphereDos.writeUTF(header3);

            // Write the dataset data
            List<NMADataItem> dataItems = dataset.getDataItems();
            int modeCount = (int) dataItems.stream().map(NMADataItem::getMode).distinct().count();
            int sphereCount = dataItems.size() / modeCount;

            dos.writeInt(modeCount);
            dos.writeInt(sphereCount);
            sphereDos.writeInt(modeCount);
            sphereDos.writeInt(sphereCount);

            // Write format version marker
            dos.writeInt(2); // Version 2 format
            sphereDos.writeInt(2);

            // Write each data item
            for (NMADataItem item : dataItems) {
                // Mode number
                double modeNumber = item.getModeNumber();
                dos.writeDouble(modeNumber);
                sphereDos.writeDouble(modeNumber);

                // Write sphere with high precision to sphere file
                Vector4f sphere = item.getSphere();
                sphereDos.writeDouble(sphere.x); // Store as double for maximum precision
                sphereDos.writeDouble(sphere.y);
                sphereDos.writeDouble(sphere.z);
                sphereDos.writeDouble(sphere.w);

                // Write data to main file
                dos.writeDouble(item.getSphereOverlap());
                dos.writeDouble(item.getSphereRadius());
                dos.writeDouble(item.getSphereRadiusChange());
                dos.writeDouble(item.getSphereFluctuation());
            }

            LOG_NMA.info("Successfully wrote " + dataItems.size() + " items to chart files with high precision");
        }

        // Add all created files to the return list
        createdFiles.add(mainFile);
        createdFiles.add(sphereFile);

        return createdFiles;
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
            double amplitude, NMAController nmaController) throws IOException {
        LOG_NMA.info("Loading SingleNMAChart from file: " + fileName);
        NMADataset dataset = new NMADataset();

        File mainFile = new File(fileName);
        File sphereFile = new File(fileName + ".sphere");

        // Log the existence of key files
        LOG_NMA.info("Main file exists: " + mainFile.exists()
                + ", size: " + (mainFile.exists() ? mainFile.length() : 0) + " bytes");
        LOG_NMA.info("Sphere file exists: " + sphereFile.exists()
                + ", size: " + (sphereFile.exists() ? sphereFile.length() : 0) + " bytes");

        // Check if main file exists
        if (!mainFile.exists() || mainFile.length() == 0) {
            LOG_NMA.error("Main file does not exist or is empty: " + fileName);
            showUserNotification("Missing chart data file",
                    "The file " + fileName + " is missing or empty.\n"
                    + "Please recalculate the sphere chart.", JOptionPane.WARNING_MESSAGE);
            return dataset;
        }

        // Check if sphere file exists - if not, try to find it
        if (!sphereFile.exists() || sphereFile.length() == 0) {
            LOG_NMA.warn("Sphere file not found at expected location: " + sphereFile.getAbsolutePath());
            sphereFile = findSphereFile(fileName);

            if (sphereFile == null) {
                LOG_NMA.error("Could not find sphere file for: " + fileName);
                showUserNotification("Missing sphere data file",
                        "The sphere data file for " + fileName + " is missing.\n"
                        + "Please recalculate the sphere chart.", JOptionPane.WARNING_MESSAGE);
                return dataset;
            }
        }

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

        // Call the main loading method
        boolean loadSuccess = loadBinaryData(mainFile, sphereFile, amplitude, modeMap, dataItemsToAdd);

        // Pre-validation phase before adding to dataset
        if (!dataItemsToAdd.isEmpty()) {
            LOG_NMA.info("Pre-validating " + dataItemsToAdd.size() + " data items");
            List<NMADataItem> validatedItems = preValidateDataItems(dataItemsToAdd);

            // Add items using the special two-phase method for workspace loading
            if (!validatedItems.isEmpty()) {
                addWorkspaceLoadedItems(dataset, validatedItems);
                ensureDatasetProperties(nmaController, structure, dataset);

                // Validate a sample item for debugging
                if (validatedItems.size() > 0) {
                    validateSampleItem(validatedItems.get(0));
                }

                LOG_NMA.info("Created dataset with " + validatedItems.size() + " validated items");
            } else {
                LOG_NMA.warn("No validated items available after pre-validation");
            }
        } else {
            LOG_NMA.warn("No data items could be loaded");
            showUserNotification("Empty Chart Data",
                    "No data items could be loaded for chart.\n"
                    + "Please recalculate the sphere chart.", JOptionPane.WARNING_MESSAGE);
        }

        return dataset;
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
        for (NMADataItem item : items) {
            // Use super.addDataItem to bypass the lookup table population
            dataset.addDataItemWithoutLookup(item);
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

        // Open files with larger buffer for performance
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(mainFile), 32768))) {

            // Read headers
            String header1, header2, header3;
            try {
                header1 = dis.readUTF();
                header2 = dis.readUTF();
                header3 = dis.readUTF();
                LOG_NMA.info("Read headers: " + header1);
            } catch (Exception e) {
                LOG_NMA.warn("Error reading headers: " + e.getMessage());
                // Continue anyway - headers are optional
                header1 = header2 = header3 = "";
            }

            // Detect format version
            boolean isVersion2 = header3.contains("V2") || header3.contains("v2") || header3.contains("High precision");

            // Read counts
            int modeCount = 0, sphereCount = 0;
            boolean countsValid = false;

            try {
                modeCount = dis.readInt();
                sphereCount = dis.readInt();

                // Validate counts - be more permissive for scientific data
                countsValid = modeCount > 0 && modeCount < 10000
                        && sphereCount > 0 && sphereCount < 10000;

                LOG_NMA.info("File contains " + modeCount + " modes and " + sphereCount + " spheres. Valid: " + countsValid);
            } catch (Exception e) {
                LOG_NMA.warn("Error reading mode/sphere counts: " + e.getMessage());
                countsValid = false;
            }

            // Check for version marker in v2 format
            int formatVersion = 1;
            if (isVersion2) {
                try {
                    formatVersion = dis.readInt();
                    isVersion2 = (formatVersion == 2);
                    LOG_NMA.info("Format version marker: " + formatVersion);
                } catch (Exception e) {
                    LOG_NMA.warn("Error reading version marker: " + e.getMessage());
                    isVersion2 = false;
                }
            }

            // Determine which loader to use
            if (isVersion2) {
                LOG_NMA.info("Using V2 high-precision format loader");
                return loadV2Format(dis, sphereFile, modeCount, sphereCount, amplitude, modeMap, dataItemsToAdd);
            } else if (countsValid) {
                LOG_NMA.info("Using standard format loader with valid counts");
                return loadStandardFormat(dis, sphereFile, modeCount, sphereCount, amplitude, modeMap, dataItemsToAdd);
            } else {
                LOG_NMA.info("Using robust adaptive loader (counts invalid or missing)");
                return loadRobustFormat(dis, sphereFile, amplitude, modeMap, dataItemsToAdd);
            }

        } catch (Exception e) {
            LOG_NMA.error("Error initializing chart data loader: " + e.getMessage(), e);
            return false;
        }
    }

    /**
     * Loads data in V2 high-precision format.
     */
    private static boolean loadV2Format(DataInputStream dis, File sphereFile,
            int modeCount, int sphereCount, double amplitude,
            Map<Double, NMA> modeMap, List<NMADataItem> dataItemsToAdd) {

        try (DataInputStream sphereDis = new DataInputStream(
                new BufferedInputStream(new FileInputStream(sphereFile), 32768))) {

            // Skip headers in sphere file
            try {
                sphereDis.readUTF(); // header1
                sphereDis.readUTF(); // header2
                sphereDis.readUTF(); // header3
                sphereDis.readInt(); // modeCount
                sphereDis.readInt(); // sphereCount
                sphereDis.readInt(); // version
            } catch (Exception e) {
                LOG_NMA.warn("Error skipping sphere file headers: " + e.getMessage());
                // Continue anyway - we'll try to read the data
            }

            int itemsRead = 0;
            int itemsAdded = 0;

            // Read data items efficiently
            for (int i = 0; i < modeCount * sphereCount; i++) {
                try {
                    // Read mode number from both files (should match)
                    double modeNumber = dis.readDouble();
                    double sphereModeNumber = sphereDis.readDouble();

                    if (Math.abs(modeNumber - sphereModeNumber) > 0.1) {
                        LOG_NMA.warn("Mode number mismatch: " + modeNumber + " vs " + sphereModeNumber);
                    }

                    // Read high-precision sphere coordinates
                    double x = sphereDis.readDouble();
                    double y = sphereDis.readDouble();
                    double z = sphereDis.readDouble();
                    double w = sphereDis.readDouble();

                    // Read property values
                    double overlap = dis.readDouble();
                    double radius = dis.readDouble();
                    double radiusChange = dis.readDouble();
                    double fluctuation = dis.readDouble();

                    // Create sphere with full precision
                    Vector4f sphere = new Vector4f((float) x, (float) y, (float) z, (float) w);

                    // Create data item
                    NMA mode = modeMap.get(modeNumber);
                    if (mode != null) {
                        NMADataItem item = createDataItem(mode, sphere, amplitude,
                                overlap, radius, radiusChange, fluctuation);

                        dataItemsToAdd.add(item);
                        itemsAdded++;

                        // Log sample items
                        if (itemsAdded <= 3) {
                            logSampleItem(itemsAdded, modeNumber, sphere, item);
                        }
                    }

                    itemsRead++;

                } catch (EOFException e) {
                    LOG_NMA.info("Reached end of file after reading " + itemsRead + " items");
                    break;
                } catch (Exception e) {
                    LOG_NMA.warn("Error reading item: " + e.getMessage());
                }
            }

            LOG_NMA.info("Successfully read " + itemsRead + " items, added " + itemsAdded + " valid items");
            return !dataItemsToAdd.isEmpty();

        } catch (Exception e) {
            LOG_NMA.error("Error loading V2 format: " + e.getMessage(), e);
            return false;
        }
    }

    /**
     * Loads data in standard format with valid counts.
     */
    private static boolean loadStandardFormat(DataInputStream dis, File sphereFile,
            int modeCount, int sphereCount, double amplitude,
            Map<Double, NMA> modeMap, List<NMADataItem> dataItemsToAdd) {

        try (ObjectInputStream ois = new ObjectInputStream(
                new BufferedInputStream(new FileInputStream(sphereFile), 32768))) {

            int itemsRead = 0;
            int itemsAdded = 0;

            // Read items with known counts
            for (int modeIndex = 0; modeIndex < modeCount; modeIndex++) {
                for (int sphereIndex = 0; sphereIndex < sphereCount; sphereIndex++) {
                    try {
                        // Read mode number
                        double modeNumber = dis.readDouble();

                        // Read sphere object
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

                        // Read remaining properties
                        double overlap = dis.readDouble();
                        double radius = dis.readDouble();
                        double radiusChange = dis.readDouble();
                        double fluctuation = dis.readDouble();

                        // Create data item
                        NMA mode = modeMap.get(modeNumber);
                        if (mode != null && sphere != null) {
                            NMADataItem item = createDataItem(mode, sphere, amplitude,
                                    overlap, radius, radiusChange, fluctuation);

                            dataItemsToAdd.add(item);
                            itemsAdded++;

                            // Log sample items
                            if (itemsAdded <= 3) {
                                logSampleItem(itemsAdded, modeNumber, sphere, item);
                            }
                        }

                        itemsRead++;

                    } catch (EOFException e) {
                        LOG_NMA.warn("Reached end of file after reading " + itemsRead + " items");
                        break;
                    } catch (Exception e) {
                        LOG_NMA.warn("Error reading item: " + e.getMessage());
                    }
                }
            }

            LOG_NMA.info("Successfully read " + itemsRead + " items, added " + itemsAdded + " valid items");
            return !dataItemsToAdd.isEmpty();

        } catch (Exception e) {
            LOG_NMA.error("Error loading standard format: " + e.getMessage(), e);
            return false;
        }
    }

    /**
     * Loads data in robust format when counts are invalid or missing. Uses a
     * synchronized approach to keep sphere and main files aligned.
     */
    private static boolean loadRobustFormat(DataInputStream dis, File sphereFile,
            double amplitude, Map<Double, NMA> modeMap, List<NMADataItem> dataItemsToAdd) {

        try (ObjectInputStream ois = new ObjectInputStream(
                new BufferedInputStream(new FileInputStream(sphereFile), 32768))) {

            int itemsRead = 0;
            int itemsAdded = 0;
            int errorCount = 0;

            // Read all available items
            while (errorCount < 5) { // Allow a few errors before giving up
                try {
                    // Read mode number
                    double modeNumber = dis.readDouble();

                    // Read sphere object
                    Vector4f sphere = null;
                    try {
                        Object obj = ois.readObject();
                        if (obj instanceof Vector4f) {
                            sphere = (Vector4f) obj;
                        } else {
                            LOG_NMA.warn("Expected Vector4f but got: "
                                    + (obj != null ? obj.getClass().getName() : "null"));
                            errorCount++;
                            continue;
                        }
                    } catch (ClassNotFoundException | ClassCastException e) {
                        LOG_NMA.warn("Error reading sphere object: " + e.getMessage());
                        errorCount++;
                        continue;
                    }

                    // Reset error count since we've successfully read a sphere
                    errorCount = 0;

                    // Read remaining properties with individual error handling
                    double overlap = 0.0, radius = 0.0, radiusChange = 0.0, fluctuation = 0.0;

                    try {
                        overlap = dis.readDouble();
                        radius = dis.readDouble();
                        radiusChange = dis.readDouble();
                        fluctuation = dis.readDouble();
                    } catch (EOFException e) {
                        LOG_NMA.warn("Incomplete item data at " + itemsRead + ": " + e.getMessage());
                        break;
                    }

                    // Create data item
                    NMA mode = modeMap.get(modeNumber);
                    if (mode != null && sphere != null) {
                        NMADataItem item = createDataItem(mode, sphere, amplitude,
                                overlap, radius, radiusChange, fluctuation);

                        dataItemsToAdd.add(item);
                        itemsAdded++;

                        // Log sample items
                        if (itemsAdded <= 3) {
                            logSampleItem(itemsAdded, modeNumber, sphere, item);
                        }
                    }

                    itemsRead++;

                    // Add a safety limit
                    if (itemsRead > 50000) {
                        LOG_NMA.warn("Reached safety limit of 50000 items");
                        break;
                    }

                } catch (EOFException e) {
                    // Normal end of file
                    LOG_NMA.info("Reached end of file after reading " + itemsRead + " items");
                    break;
                } catch (Exception e) {
                    LOG_NMA.warn("Error reading item: " + e.getMessage());
                    errorCount++;
                }
            }

            LOG_NMA.info("Successfully read " + itemsRead + " items, added " + itemsAdded + " valid items");
            return !dataItemsToAdd.isEmpty();

        } catch (Exception e) {
            LOG_NMA.error("Error loading robust format: " + e.getMessage(), e);
            return false;
        }
    }

    /**
     * Helper method to create a data item consistently.
     */
    private static NMADataItem createDataItem(NMA mode, Vector4f sphere, double amplitude,
            double overlap, double radius, double radiusChange, double fluctuation) {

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

        return item;
    }

    /**
     * Helper method to log a sample item.
     */
    private static void logSampleItem(int itemIndex, double modeNumber, Vector4f sphere, NMADataItem item) {
        LOG_NMA.info(String.format(
                "Sample item %d: mode=%.0f, sphere=[%.6f,%.6f,%.6f,%.6f], values: O=%.4f, R=%.4f, D=%.4f, F=%.4f",
                itemIndex, modeNumber, sphere.x, sphere.y, sphere.z, sphere.w,
                item.getSphereOverlap(), item.getSphereRadius(),
                item.getSphereRadiusChange(), item.getSphereFluctuation()));
    }

    /**
     * Try to find the sphere file with various naming conventions
     */
    private static File findSphereFile(String mainFileName) {
        LOG_NMA.info("Searching for sphere file for: " + mainFileName);

        // Try various possible locations and names
        List<String> possibleExtensions = Arrays.asList(
                ".sphere", "_sphere", "_sphere.dat", ".sphere.dat"
        );

        String baseFileName = mainFileName.endsWith(".dat")
                ? mainFileName.substring(0, mainFileName.length() - 4) : mainFileName;

        // Try common naming patterns
        for (String ext : possibleExtensions) {
            File candidate = new File(baseFileName + ext);
            if (candidate.exists() && candidate.length() > 0) {
                LOG_NMA.info("Found sphere file: " + candidate.getAbsolutePath());
                return candidate;
            }
        }

        // Try finding the file in the same directory with sphere in the name
        File parentDir = new File(mainFileName).getParentFile();
        if (parentDir != null && parentDir.isDirectory()) {
            String baseName = new File(mainFileName).getName();
            if (baseName.endsWith(".dat")) {
                baseName = baseName.substring(0, baseName.length() - 4);
            }

            File[] files = parentDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isFile()
                            && file.getName().contains(baseName)
                            && file.getName().contains("sphere")) {
                        LOG_NMA.info("Found sphere file by pattern matching: " + file.getAbsolutePath());
                        return file;
                    }
                }
            }
        }

        LOG_NMA.warn("Could not find sphere file with any known naming convention");
        return null;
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
