package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.log.SeverityLevel;
import com.caversoft.structure.Structure;
import cz.caver.nma.model.IncompleteDataException;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.workspace.impl.FileValidationUtility;
import java.awt.Color;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import javax.vecmath.Vector4f;
import org.openide.util.Exceptions;

public class CombineNMAChartExport {

    private static final Log LOG_NMA = new Log(CombineNMAChartExport.class);

    /**
     * Saves the Combine Normal Mode Chart data to a binary file from an
     * NMADataset.
     *
     * @param fileName The name of the output file.
     * @param dataset The NMADataset containing the data.
     * @param description Description of the file format.
     * @throws IOException If an I/O error occurs.
     */
    public static void saveCombineNMAChart(String fileName, NMADataset dataset, String description) throws IOException {
        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(fileName)));
                ObjectOutputStream oos = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(fileName + ".sphere")))) {
            // Write the description header
            dos.writeUTF("# Combine Normal Mode Chart from NMAnalyst");
            dos.writeUTF("# Description: " + description);
            dos.writeUTF("# Format: Binary. Each entry corresponds to the sphere data for each normal mode");

            // Write the dataset data
            List<NMADataItem> dataItems = dataset.getDataItems();
            int modeCombinationCount = (int) dataItems.stream().map(NMADataItem::getModeCombination).distinct().count();
            int sphereCount = dataItems.size() / modeCombinationCount;

            dos.writeInt(modeCombinationCount);  // 1) Write the modeCombination count
            dos.writeInt(sphereCount);  // 2) Write the sphere count

            // ======= Mode numbers for the combination ========================
            NMACombination modCombination = dataItems.get(0).getModeCombination();
            List<Integer> modeNumbers = modCombination != null ? modCombination.getNmaSet().stream()
                    .map(NMA::getNumber).collect(Collectors.toList()) : new ArrayList<>();
            dos.writeInt(modeNumbers.size());  // 3) Write the number of modes in the combination
            for (Integer modeNumber : modeNumbers) {
                dos.writeInt(modeNumber);   // 4) Write each mode number in the combination
            }

            for (NMADataItem item : dataItems) {

                // Handle mode phases
                NMACombination itemCombination = item.getModeCombination();
                List<Float> phases = itemCombination != null ? itemCombination.getPhases() : new ArrayList<>();
                for (float phase : phases) {
                    dos.writeFloat(phase); // 5)(based on item) Write the phases in the combination (based on the the number of modes in the combination)
                }

                // Serialize the Sphere object
                oos.writeObject(item.sphere); // 6)(based on item)  Write the sphere object

                dos.writeDouble(item.getSphereOverlap());  // 7)(based on item)  Write sphereOverlap
                dos.writeDouble(item.getSphereRadius());  // 8)(based on item)  Write sphereRadius
                dos.writeDouble(item.getSphereRadiusChange());  // 9)(based on item)  Write sphereRadiusChange
                dos.writeDouble(item.getSphereFluctuation());  // 10)(based on item)  Write sphereFluctuation
            }
        } catch (Exception e) {
            LOG_NMA.log(SeverityLevel.ERROR, "An error occurred: " + e.getMessage());
            Exceptions.printStackTrace(e);
        }
    }

    /**
     * Loads the Combine Normal Mode Chart data from a binary file into an
     * NMADataset.
     *
     * @param fileName The name of the input file.
     * @param structure The Structure object.
     * @param amplitude The chart amplitude the chart was computed at.
     * @param nmaController The NMAController instance.
     * @return The NMADataset containing the loaded data.
     * @throws IOException If an I/O error occurs.
     * @throws IncompleteDataException If the data is incomplete.
     * @throws ClassNotFoundException If a class cannot be found during
     * deserialization.
     */
    public static NMACombinationDataset loadCombineNMAChart(String fileName, Structure structure,
            double amplitude,
            int tunnelInternalId,
            NMAController nmaController) throws IOException, IncompleteDataException, ClassNotFoundException {
        NMACombinationDataset dataset = new NMACombinationDataset();

        // Check files exist before opening streams
        File dataFile = new File(fileName);
        File sphereFile = new File(fileName + ".sphere");

        LOG_NMA.info("Main file exists: " + dataFile.exists() + ", size: " + (dataFile.exists() ? dataFile.length() : 0) + " bytes");
        LOG_NMA.info("Sphere file exists: " + sphereFile.exists() + ", size: " + (sphereFile.exists() ? sphereFile.length() : 0) + " bytes");

        if (!dataFile.exists()) {
            throw new IOException("Data file does not exist: " + dataFile.getAbsolutePath());
        }

        if (!sphereFile.exists()) {
            LOG_NMA.error("Sphere file does not exist: " + sphereFile.getAbsolutePath());

            // Try to find sphere file in alternative locations
            File alternativeSphereFile = FileValidationUtility.findSphereFile(dataFile);
            if (alternativeSphereFile != null) {
                LOG_NMA.info("Using alternative sphere file: " + alternativeSphereFile.getAbsolutePath());
                sphereFile = alternativeSphereFile;
            } else {
                throw new IOException("Sphere file not found: " + sphereFile.getAbsolutePath());
            }
        }

        LOG_NMA.info("Using data file: " + dataFile.getAbsolutePath());
        LOG_NMA.info("Using sphere file: " + sphereFile.getAbsolutePath());

        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(dataFile)));
                ObjectInputStream ois = new ObjectInputStream(new BufferedInputStream(new FileInputStream(sphereFile)))) {
            // Read the description header
            dis.readUTF();  // Skip the description line
            dis.readUTF();  // Skip the description line
            dis.readUTF();  // Skip the format line

            // Read the mode and sphere counts
            int modeCombinationCount = dis.readInt(); // 1) Read the mode count
            int sphereCount = dis.readInt(); // 2) Read the sphere count

            Optional<NMAResult> optionalNmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
            if (optionalNmaResult.isPresent()) {
                List<NMA> listNMA = optionalNmaResult.get().getNMAs().getNMAList();
                Map<Integer, NMA> modeMap = new HashMap<>();

                // Create a map of mode number to NMA object
                listNMA.forEach(nma -> {
                    modeMap.put(nma.getNumber(), nma);
                });

                List<NMADataItem> dataItemsToAdd = new ArrayList<>();
                List<NMACombination> nmaCombinationList = new ArrayList<>();

                Integer modeCombinationAmountTemp = dis.readInt();  // 3) Read the mode number as double

                // Each item carries the per-mode amplitude, the chart amplitude over the square root of the
                // combination's mode count, as a computed item does. The file stores the count, not the amplitude.
                double itemAmplitude = modeCombinationAmountTemp > 0
                        ? (float) (amplitude / Math.sqrt(modeCombinationAmountTemp)) : amplitude;

                List<NMA> modeListForComb = new ArrayList<>();
                for (int i = 0; i < modeCombinationAmountTemp; i++) {
                    Integer modeCombinationNumberTemp = dis.readInt(); // 4) Read the mode numbers

                    // create NMA
                    NMA mode = modeMap.get(modeCombinationNumberTemp);
                    modeListForComb.add(mode);
                }

                // Read the combination data
                for (int modeIndex = 0; modeIndex < modeCombinationCount; modeIndex++) {

                    // Create ModeCombination
                    NMACombination modeComb = new NMACombination(
                            nmaController.generateNMACombinationId(),
                            structure,
                            new LinkedHashSet<>(modeListForComb), Color.CYAN);
                    nmaCombinationList.add(modeComb);

                    for (int sphereIndex = 0; sphereCount > 0 && sphereIndex < sphereCount; sphereIndex++) {

                        List<Float> phaseListForComb = new ArrayList<>();
                        // Handle the phases
                        for (int i = 0; i < modeCombinationAmountTemp; i++) {
                            Float phase = dis.readFloat(); // 5)(based on item) Read the phases

                            // create Phase
                            phaseListForComb.add(phase);
                        }

                        modeComb.setPhases(phaseListForComb);

                        Vector4f sphereVector = (Vector4f) ois.readObject(); // 6)(based on item)  Write the sphere object

                        double sphereOverlap = dis.readDouble(); // 7)(based on item)  Write sphereOverlap
                        double sphereRadius = dis.readDouble(); // 8)(based on item)  Write sphereRadius
                        double sphereRadiusChange = dis.readDouble(); // 9)(based on item)  Write sphereRadiusChange
                        double sphereFluctuation = dis.readDouble(); // 10)(based on item)  Write sphereFluctuation

                        NMADataItem item = new NMADataItem(0.0, new HashMap<>(), itemAmplitude, sphereVector, new HashMap<>(), new HashMap<>());

                        // Set the item propertie
                        item.setMode(modeListForComb.get(0));
                        item.setModeCombination(modeComb);

                        // === CRITICAL FIX: Cache sphere index from loop variable ===
                        item.setComputedSphereIdentity(sphereIndex, tunnelInternalId);

                        item.setSphereO(new SimpleEntry<>(sphereVector, sphereOverlap));
                        item.setSphereR(new SimpleEntry<>(sphereVector, sphereRadius));
                        item.setSphereD(new SimpleEntry<>(sphereVector, sphereRadiusChange));
                        item.setSphereF(new SimpleEntry<>(sphereVector, sphereFluctuation));

                        dataItemsToAdd.add(item);

                    }
                }
                dataset.addDataItems(dataItemsToAdd);
                nmaController.setNMACombinationListByStruct(structure, nmaCombinationList);
            }
        } catch (EOFException e) {
            // Handle EOFException specifically
            LOG_NMA.log(SeverityLevel.ERROR, "Reached end of file unexpectedly: " + e.getMessage());
            Exceptions.printStackTrace(e);
        } catch (Exception e) {
            LOG_NMA.log(SeverityLevel.ERROR, "An error occurred: " + e.getMessage());
            Exceptions.printStackTrace(e);
        }

        return dataset;
    }
}
