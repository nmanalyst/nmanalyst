package cz.caver.controller.algorithm.mutagenesis;

import com.caversoft.structure.chemistry.Chemistry;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Rotamer library loader.
 * 
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
public class RotamerLibraryLoader {
    
    /**
     * Paths to known rotamer libraries.
     */
    private static final String RPBS_LIB_FILE = "/resources/mutagenesis/lib/rpbs.lib";
    private static final String DUNBRACK_LIB_FILE = "/resources/mutagenesis/lib/dunbrack.lib";    
    /**
     * Currently loaded rotamer library.
     */
    private RotamerLibrary rotamerLibrary = null;
    
    /**
     * Loads RPBS library.
     * 
     * @return Loaded BBIND RPBS library
     */
    public RotamerLibrary loadRPBSBackboneIndependentRotamerLibrary() {
        BufferedReader br;
        rotamerLibrary = new RotamerLibrary("BBInd[RPBS'03]", RotamerLibraryType.BACKBONE_INDEPENDENT);
        
        try {
            InputStream stream = RotamerLibraryLoader.class.getResourceAsStream(RPBS_LIB_FILE);
            br = new BufferedReader(new InputStreamReader(stream), 4 * 1024);
            String line;
            
            while ((line = br.readLine()) != null) {
                processRPBSLibraryLine(line);
            }
            
            br.close();
        } catch (IOException ioex) {
            System.out.println("IO Exception while loading RPBS Rotamer Library: " + ioex.getMessage()); 
        }
        
        return rotamerLibrary;
    }
    
    /**
     * Parses line from RPBS library to independent rotamer.
     * 
     * @param line Given line from library
     */
    public void processRPBSLibraryLine(String line) {
        IndependentRotamer rotamer;
        String values[] = line.split(" ");
        rotamer = new IndependentRotamer(RotamerType.valueOf(values[0]));
        
        List<Float> chis = new ArrayList<>();
        for (int i = 0; i < values.length-4; i++) {
            chis.add(Float.parseFloat(values[i + 1]));
        }
        
        float effect = Float.parseFloat(values[values.length-3]);
        float probability = Float.parseFloat(values[values.length-2]);
        float stDeviation = Float.parseFloat(values[values.length-1]);
        
        rotamer.setChis(chis);
        rotamer.setEffect(effect);
        rotamer.setProbability(probability);
        rotamer.setStandardDeviation(stDeviation);
        
        rotamerLibrary.insertRotamer(rotamer);
    }
    
    /**
     * Loads Dunbrack library.
     * 
     * @return Loaded BBDEP Dunbrack library
     */
    public RotamerLibrary loadDunbrackBackboneDependentRotamerLibrary() {
        BufferedReader br;
        rotamerLibrary = new RotamerLibrary("BBDep[Dun'10]", RotamerLibraryType.BACKBONE_DEPENDENT);
        
        try {
            InputStream stream = RotamerLibraryLoader.class.getResourceAsStream(DUNBRACK_LIB_FILE);
            br = new BufferedReader(new InputStreamReader(stream), 4 * 1024);
            String line;
            
            while ((line = br.readLine()) != null) {
                if (!line.startsWith("#")) {
                    processDunbrackLibraryLine(line);
                }
            }
            
            br.close();
        } catch (IOException ioex) {
            System.out.println("IO Exception while loading Dunbrack Rotamer Library: " + ioex.getMessage()); 
        }
        
        return rotamerLibrary;
    }
    
    /**
     * Parses line from Dunbrack library to dependent rotamer.
     * 
     * @param line Given line from library
     */
    public void processDunbrackLibraryLine(String line) {
        DependentRotamer rotamer;
        String[] values = line.split("\\s+");
        rotamer = new DependentRotamer(RotamerType.valueOf(values[0]));
        
        int chiCount = Chemistry.getChiAnglesCount().get(values[0]);
        
        List<Integer> numericalDesignation = new ArrayList<>();
        List<Float> chis = new ArrayList<>();
        List<Float> standardDeviation = new ArrayList<>();
        
        for (int i = 0; i < chiCount; i++) {
            if (i == 4) { 
                numericalDesignation.add(-1);
                chis.add(180.0f);
                standardDeviation.add(0.0f);
                continue;
            }
            numericalDesignation.add(Integer.parseInt(values[4 + i])); // r_(i+1) numerical designation
            chis.add(Float.parseFloat(values[9 + i])); // chi_(i+1) angle
            standardDeviation.add(Float.parseFloat(values[13 + i])); // chi_(i+1) standard deviation
        }
        
        rotamer.setNumericalDesignation(numericalDesignation);
        rotamer.setChis(chis);
        rotamer.setStandardDeviation(standardDeviation);
        
        rotamer.setPhi(Integer.parseInt(values[1]));
        rotamer.setPsi(Integer.parseInt(values[2]));
        rotamer.setCount(Integer.parseInt(values[3]));
        rotamer.setProbability(Float.parseFloat(values[8]));
        
        rotamerLibrary.insertRotamer(rotamer);        
    }
}
