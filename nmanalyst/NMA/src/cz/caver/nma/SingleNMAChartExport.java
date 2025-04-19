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
     * workspace tracking. Also creates a text version for debugging purposes.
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

        // Binary files - main data file and sphere file
        File mainFile = new File(fileName);
        File sphereFile = new File(fileName + ".sphere");

        LOG_NMA.info("Saving SingleNMAChart to: " + mainFile.getAbsolutePath());
        LOG_NMA.info("Saving spheres to: " + sphereFile.getAbsolutePath());

        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(mainFile)));
                ObjectOutputStream oos = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(sphereFile)));) {

            // Write the description header
            String header1 = "# Single Normal Mode Chart from NMAnalyst";
            String header2 = "# Description: " + description;
            String header3 = "# Format: Binary. Each entry corresponds to the sphere data for each normal mode";

            dos.writeUTF(header1);
            dos.writeUTF(header2);
            dos.writeUTF(header3);

            // Write the dataset data
            List<NMADataItem> dataItems = dataset.getDataItems();
            int modeCount = (int) dataItems.stream().map(NMADataItem::getMode).distinct().count();
            int sphereCount = dataItems.size() / modeCount;

            dos.writeInt(modeCount);
            dos.writeInt(sphereCount);

            // Write each data item
            for (NMADataItem item : dataItems) {
                // Mode number
                double modeNumber = item.getModeNumber();
                dos.writeDouble(modeNumber);

                // Sphere object
                Vector4f sphere = item.getSphere();
                oos.writeObject(sphere);

                // Property values
                double overlap = item.getSphereOverlap();
                double radius = item.getSphereRadius();
                double radiusChange = item.getSphereRadiusChange();
                double fluctuation = item.getSphereFluctuation();

                dos.writeDouble(overlap);
                dos.writeDouble(radius);
                dos.writeDouble(radiusChange);
                dos.writeDouble(fluctuation);
            }

            LOG_NMA.info("Successfully wrote " + dataItems.size() + " items to chart files");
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

    private static boolean loadBinaryData(File mainFile, File sphereFile, double amplitude,
            Map<Double, NMA> modeMap, List<NMADataItem> dataItemsToAdd) {
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(mainFile)));
                ObjectInputStream ois = new ObjectInputStream(new BufferedInputStream(new FileInputStream(sphereFile)))) {

            // Read headers from main file
            String header1 = null, header2 = null, header3 = null;
            try {
                header1 = dis.readUTF();
                header2 = dis.readUTF();
                header3 = dis.readUTF();
                LOG_NMA.info("Read headers: " + header1);
            } catch (Exception e) {
                LOG_NMA.warn("Error reading headers: " + e.getMessage());
                // Continue anyway - headers might be optional
            }

            // Read counts
            int modeCount = dis.readInt();
            int sphereCount = dis.readInt();
            LOG_NMA.info("File contains " + modeCount + " modes and " + sphereCount + " spheres");

            if (modeCount <= 0 || sphereCount <= 0 || modeCount > 1000 || sphereCount > 1000) {
                LOG_NMA.warn("Invalid mode or sphere count: " + modeCount + " modes, " + sphereCount + " spheres");
                return false;
            }

            /*            // Create a text log for debug purposes
            File debugFile = new File(mainFile.getParentFile(), "debug_values.txt");
            try (PrintWriter writer = new PrintWriter(new FileWriter(debugFile))) {
            writer.println("Mode,SphereX,SphereY,SphereZ,SphereW,Overlap,Radius,RadiusChange,Fluctuation");*/
            // Read data items
            int itemsRead = 0;
            int itemsAdded = 0;

            for (int modeIndex = 0; modeIndex < modeCount; modeIndex++) {
                for (int sphereIndex = 0; sphereIndex < sphereCount; sphereIndex++) {
                    try {
                        // Read mode number from main file
                        double modeNumber = dis.readDouble();

                        // Read sphere object from sphere file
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

                        // Read remaining properties from main file
                        double overlap = dis.readDouble();
                        double radius = dis.readDouble();
                        double radiusChange = dis.readDouble();
                        double fluctuation = dis.readDouble();

                        /*                            // Log values for debugging
                            writer.printf("%.0f,%.3f,%.3f,%.3f,%.3f,%.5f,%.5f,%.5f,%.5f%n",
                            modeNumber, sphere.x, sphere.y, sphere.z, sphere.w,
                            overlap, radius, radiusChange, fluctuation);*/
                        // Validate the values are reasonable
                        boolean validValues = true;
                        validValues = modeNumber >= 6
                                && sphere != null
                                && overlap >= 0 /*&& overlap <= 1*/
                                && radius > 0 && radius < 40
                                && Math.abs(radiusChange) < 20
                                && fluctuation >= 0 && fluctuation < 20;

                        if (!validValues) {
                            LOG_NMA.warn(String.format(
                                    "Invalid values detected: mode=%.0f, overlap=%.4f, radius=%.4f, radiusChange=%.4f, fluctuation=%.4f",
                                    modeNumber, overlap, radius, radiusChange, fluctuation));
                        }

                        // Create data item consistently
                        NMA mode = modeMap.get(modeNumber);
                        if (mode != null && sphere != null) {
                            // Create with explicit values
                            NMADataItem item = new NMADataItem(0.0, new HashMap<>(), amplitude, sphere,
                                    new HashMap<>(), new HashMap<>());
                            item.setMode(mode);

                            // Store values explicitly ensuring they're associated properly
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
                            itemsAdded++;

                            // Verify a sample for debug purposes
                            if (itemsAdded <= 3) {
                                LOG_NMA.info(String.format(
                                        "Sample item %d: mode=%.0f, sphere=[%.3f,%.3f,%.3f,%.3f], values: O=%.4f, R=%.4f, D=%.4f, F=%.4f",
                                        itemsAdded, modeNumber, sphere.x, sphere.y, sphere.z, sphere.w,
                                        item.getSphereOverlap(), item.getSphereRadius(),
                                        item.getSphereRadiusChange(), item.getSphereFluctuation()));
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

            LOG_NMA.info("Successfully read " + itemsRead + " items, added " + dataItemsToAdd.size() + " valid items");
            /*} catch (Exception e) {
                LOG_NMA.warn("Error writing debug values: " + e.getMessage());
                }*/

            // Validate a sample of loaded items
            LOG_NMA.info("Validating loaded data items...");
            for (int i = 0; i < Math.min(3, dataItemsToAdd.size()); i++) {
                NMADataItem item = dataItemsToAdd.get(i);
                item.dumpMapContents();

                // Also dump the property values that would be retrieved
                double overlap = item.getSphereOverlap();
                double radius = item.getSphereRadius();
                double radiusChange = item.getSphereRadiusChange();
                double fluctuation = item.getSphereFluctuation();

                LOG_NMA.info(String.format(
                        "Item %d - Property values after get methods: O=%.4f, R=%.4f, D=%.4f, F=%.4f",
                        i, overlap, radius, radiusChange, fluctuation));
            }

            return !dataItemsToAdd.isEmpty();
        } catch (Exception e) {
            LOG_NMA.error("Error loading chart data: " + e.getMessage(), e);
            return false;
        }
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
