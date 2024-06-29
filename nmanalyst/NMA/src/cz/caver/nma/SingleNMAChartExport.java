package cz.caver.nma;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.log.Log;
import com.caversoft.log.SeverityLevel;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.vecmath.Vector4f;
import org.openide.util.Exceptions;

public class SingleNMAChartExport {
    
    private static final Log LOG_NMA = new Log(Functions.class);

    /**
     * Saves the Single Normal Mode Chart data to a binary file from an
     * NMADataset.
     *
     * @param fileName The name of the output file.
     * @param dataset The NMADataset containing the data.
     * @param description Description of the file format.
     * @throws IOException If an I/O error occurs.
     */
    public static void saveSingleNMAChart(String fileName, NMADataset dataset, String description/*, SaveContext context*/) throws IOException {
        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(fileName)));
                //) {
                ObjectOutputStream oos = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(fileName + ".sphere")))) {
            // Write the description header
            dos.writeUTF("# Single Normal Mode Chart from NMAnalyst");
            dos.writeUTF("# Description: " + description);
            dos.writeUTF("# Format: Binary. Each entry corresponds to the sphere data for each normal mode");

            // Write the dataset data
            List<NMADataItem> dataItems = dataset.getDataItems();
            int modeCount = (int) dataItems.stream().map(NMADataItem::getMode).distinct().count();
            int sphereCount = dataItems.size() / modeCount;
            
            dos.writeInt(modeCount);  // Write the mode count
            dos.writeInt(sphereCount);  // Write the sphere count

            /*StorableNMAResult sotrableNMAResult = context.getStorable(dataItems.get(0).getMode().getNmas().getNMAResult(), StorableNMAResult.class);
            List<StorableNMA> listStorableNMA = sotrableNMAResult.storableNmas.storableNmas;*/
            for (NMADataItem item : dataItems) {
                /*Optional<StorableNMA> optionalStorableNMA = listStorableNMA.stream()
                .filter(n -> n.number == item.getModeNumber())
                .findFirst();

                if (optionalStorableNMA.isPresent()) {*/

                // Mode number
                dos.writeDouble(item.getModeNumber());

                // Sphere details
                //dos.writeFloat(item.sphere);                
                // Serialize the Sphere object
                oos.writeObject(item.sphere);
                
                dos.writeDouble(item.getSphereOverlap());  // Write sphereOverlap
                dos.writeDouble(item.getSphereRadius());  // Write sphereRadius
                dos.writeDouble(item.getSphereRadiusChange());  // Write sphereRadiusChange
                dos.writeDouble(item.getSphereFluctuation());  // Write sphereFluctuation

                //}
            }
        }
        //}
    }

    /**
     * Loads the Single Normal Mode Chart data from a binary file into an
     * NMADataset.
     *
     * @param fileName The name of the input file.
     * @return The NMADataset containing the loaded data.
     * @throws IOException If an I/O error occurs.
     */
    public static NMADataset loadSingleNMAChart(String fileName, Structure structure, 
            double amplitude,
            NMAController nmaController) throws IOException, IncompleteDataException, ClassNotFoundException {
        NMADataset dataset = new NMADataset();
        
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(fileName)));
                ObjectInputStream ois = new ObjectInputStream(new BufferedInputStream(new FileInputStream(fileName + ".sphere")))) {
            // Read the description header
            dis.readUTF();  // Skip the description line
            dis.readUTF();  // Skip the description line
            dis.readUTF();  // Skip the format line

            // Read the mode and sphere counts
            int modeCount = dis.readInt();
            int sphereCount = dis.readInt();
            
            Optional<NMAResult> optionalNmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
            if (optionalNmaResult.isPresent()) {
                List<NMA> listNMA = optionalNmaResult.get().getNMAs().getNMAList();
                Map<Double, NMA> modeMap = new HashMap<>();

                // Create a map of mode number to NMA object
                listNMA.forEach(nma -> {
                    modeMap.put((double) nma.getNumber(), nma);
                });
                
                List<NMADataItem> dataItemsToAdd = new ArrayList<>();
                // Read the dataset data
                for (int modeIndex = 0; modeIndex < modeCount; modeIndex++) {
                    for (int sphereIndex = 0; sphereIndex < sphereCount; sphereIndex++) {
                        double modeNumberTemp = dis.readDouble();  // Read the mode number as double

                        Vector4f sphereVector = (Vector4f) ois.readObject();
                        
                        NMA mode = modeMap.get(modeNumberTemp);
                        
                        double sphereOverlap = dis.readDouble();
                        double sphereRadius = dis.readDouble();
                        double sphereRadiusChange = dis.readDouble();
                        double sphereFluctuation = dis.readDouble();
                        
                        NMADataItem item = new NMADataItem(0.0, new HashMap<>(), amplitude, sphereVector, new HashMap<>(), new HashMap<>());
                        
                        if (mode != null) {
                            item.setMode(mode);
                            item.setSphereO(new SimpleEntry<>(sphereVector, sphereOverlap));
                            item.setSphereR(new SimpleEntry<>(sphereVector, sphereRadius));
                            item.setSphereD(new SimpleEntry<>(sphereVector, sphereRadiusChange));
                            item.setSphereF(new SimpleEntry<>(sphereVector, sphereFluctuation));
                            
                            dataItemsToAdd.add(item);
                        }
                    }
                }
                dataset.addDataItems(dataItemsToAdd);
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
