package cz.caver.controller.algorithm.titrable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class TitratableResiduesHelper {
    
    private final static Map<TitratableResiduesProtonation, List<TitratableResiduesProtonation>> protonationMap = new HashMap<>();
    
    static {
        List<TitratableResiduesProtonation> prot = new ArrayList<>();        
        prot.add(TitratableResiduesProtonation.HID);
        prot.add(TitratableResiduesProtonation.HIE);
        prot.add(TitratableResiduesProtonation.HIP);
        prot.add(TitratableResiduesProtonation.HIS);                       
        protonationMap.put(TitratableResiduesProtonation.HIS, prot); 
        
        prot = new ArrayList<>();        
        prot.add(TitratableResiduesProtonation.HID);
        prot.add(TitratableResiduesProtonation.HIE);
        prot.add(TitratableResiduesProtonation.HIP);        
        protonationMap.put(TitratableResiduesProtonation.HID, prot);        
        protonationMap.put(TitratableResiduesProtonation.HIE, prot);        
        protonationMap.put(TitratableResiduesProtonation.HIP, prot);        
        
        prot = new ArrayList<>();
        prot.add(TitratableResiduesProtonation.ASP);
        prot.add(TitratableResiduesProtonation.ASH);
        protonationMap.put(TitratableResiduesProtonation.ASP, prot);        
        protonationMap.put(TitratableResiduesProtonation.ASH, prot);        
        
        prot = new ArrayList<>();
        prot.add(TitratableResiduesProtonation.CYS);
        prot.add(TitratableResiduesProtonation.CYX);
        protonationMap.put(TitratableResiduesProtonation.CYS, prot);        
        protonationMap.put(TitratableResiduesProtonation.CYX, prot);        
        
        prot = new ArrayList<>();
        prot.add(TitratableResiduesProtonation.GLU);
        prot.add(TitratableResiduesProtonation.GLH);
        protonationMap.put(TitratableResiduesProtonation.GLU, prot);        
        protonationMap.put(TitratableResiduesProtonation.GLH, prot);        
        
        prot = new ArrayList<>();
        prot.add(TitratableResiduesProtonation.LYS);
        prot.add(TitratableResiduesProtonation.LYN);
        protonationMap.put(TitratableResiduesProtonation.LYS, prot);        
        protonationMap.put(TitratableResiduesProtonation.LYN, prot);        
        
//        prot = new ArrayList<>();
//        prot.add(TitratableResiduesProtonation.TYR);
//        prot.add(TitratableResiduesProtonation.TYZ);
//        protonationMap.put(TitratableResiduesProtonation.TYR, prot);
//        protonationMap.put(TitratableResiduesProtonation.TYZ, prot);      
    }
    
    public static List<TitratableResiduesProtonation> getPosibleProtonation(TitratableResiduesProtonation prot) {
        return protonationMap.get(prot);
    }
}
