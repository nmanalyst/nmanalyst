package cz.caver.controller.algorithm.tunnelVisualisation;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Library class that provides mapping of gates/spheres from one tunnel snapshot
 * to other, which is required for interpolation.
 * 
 * @author Matúš
 */
public class TunnelMapping {

    private static void fillGap(int start1, int end1, int start2, int end2, List<int[]> map) {
        if (end1-start1 > end2-start2) {
            for (int i1 = start1+1; i1 <= end1; i1++) {
                float t = (i1-start1)/(float)(end1-start1);
                int[] entry = {i1, Math.round(start2*(1-t) + end2*t)};
                map.add(entry);
            }
        } else {
            for (int i2 = start2+1; i2 <= end2; i2++) {
                float t = (i2-start2)/(float)(end2-start2);
                int[] entry = {Math.round(start1*(1-t) + end1*t), i2};
                map.add(entry);
            }
        }
    }

    private TunnelMapping() {
    }
    
    @SuppressWarnings("overrides")
    private static class EmptyGate extends Gate {
        @Override
        public boolean equals(Object obj) {
            return false;
        }  
    }
    private static final Gate EMPTY_GATE = new EmptyGate();
    
    private static Vector3f getGateCenter(Gate g, Structure struct) {
        if (true) {
            return new Vector3f(0, 0, 0);
        }
        Vector3f center = new Vector3f();
        for (int i = 0; i < 3; i++) {
            center.add(struct.getAtomBySerialNumber(g.getVertex(i)).getPosition());
        }
        center.scale(1/3f);
        return center;
    }
    
    private static List<Gate> generateSphereAlignedGateList(TunnelSnapshot t, Structure struct) {
        List<Gate> gates = new ArrayList<>(t.getSphereCount());
        if (t.getGateSize() == 0) {
            for (int i = 0; i < t.getSphereCount(); i++) {
                gates.add(EMPTY_GATE);
            }
            return gates;
        }
        float prevDist = 0;
        int gId = 0;
        for (int sId = 0; sId < t.getSphereCount(); sId++) {
            if (gId >= t.getGateSize()) {
                gates.add(EMPTY_GATE);
                continue;
            }
            Vector4f sphr = t.getSphere(sId);
            Vector3f spCenter = new Vector3f(sphr.x, sphr.y, sphr.z);
            Gate gate = t.getGate(gId);
            spCenter.sub(getGateCenter(gate, struct));
            float dist = spCenter.lengthSquared();
            //System.out.print(sId + ": dist " + dist + " gate " + gId);
            if (sId > 0) {
                if (dist > prevDist) {
                    gates.add(gate);
                    gId++;
                    //System.out.println(" - ADDED");
                } else {
                    gates.add(EMPTY_GATE);
                    //System.out.println("");
                }
            }
            prevDist = dist;
        }
        if (gId >= t.getGateSize()) {
            gates.add(EMPTY_GATE);
        } else {
            gates.add(t.getGate(gId));
        }
        return gates;
    }
    
    /**
     * Generates mapping of tunnel SPHERES between two snapshots required for 
     * interpolation/animation.
     * Number of entries are equal to longer of the two tunnel snapshot.
     * @param gates1 List of gates from first snapshot.
     * @param gates2 List of gates from second snapshot.
     * @param struct Structure on which tunnel was computed.
     * @return List of integer arrays where size of each array is 2 and first
     * element is pointer to gates1 and second to gates2.
     */
    public static List<int[]> generateLinearMap(TunnelSnapshot t1, TunnelSnapshot t2, Structure struct) {
        return generateLinearMap(generateSphereAlignedGateList(t1, struct), 
                                 generateSphereAlignedGateList(t2, struct));
    }
    
    /**
     * Generates mapping of GATEWAYS between two snapshots required for interpolation/animation.
     * Number of entries are equal to longer of the two lists of gates.
     * @param gates1 List of gates from first snapshot.
     * @param gates2 List of gates from second snapshot.
     * @return List of integer arrays where size of each array is 2 and first
     * element is pointer to gates1 and second to gates2.
     */
    public static List<int[]> generateLinearMap(List<Gate> gates1, List<Gate> gates2) {
        List<int[]> map = new ArrayList<>();
        int matchCount = 0;
        int[] init = {0,0};
        map.add(init);
        int last1 = 0;
        int last2 = 0;
        for (int i1 = 1; i1 < gates1.size(); i1++) {
            Gate g1 = gates1.get(i1);
            Gate g2;
            int i2 = last2+1;
            while (i2 < gates2.size()) {
                g2 = gates2.get(i2);
                if (g1.equals(g2)) {
                    fillGap(last1, i1, last2, i2, map);
                    last1 = i1;
                    last2 = i2;
                    matchCount++;
                    break;
                }
                i2++;
            }
        }
        int i1 = gates1.size()-1;
        int i2 = gates2.size()-1;
        fillGap(last1, i1, last2, i2, map);
//        for (int i = 0; i < longer.size(); i++) {
//            float t = i/(float)(longer.size()-1);
//            map[i] = Math.round(t*(shorter.size()-1));
//        }
        return map;
    }
    
    private static int[] makeEntry(List<int[]>[] partialMaps, int iPrev, int iMid, int iNext) {
        int[] newEntry = {partialMaps[0].get(iPrev)[0],
                          partialMaps[1].get(iMid)[0],
                          partialMaps[1].get(iMid)[1],
                          partialMaps[2].get(iNext)[1]};
        return newEntry;
    }
    
    private static void printMap(String name, List<int[]> map) {
        System.out.println("");
        System.out.println(name);
        System.out.println("----------------");
        for (int[] entry : map) {
            System.out.println(Arrays.toString(entry));
        }
        System.out.println("SIZE: " + map.size());
        System.out.println("");
    }
    
    public static List<int[]> generateCubicMap(List<Gate>[] gates) {
        List<List<int[]>> partialMaps = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) {
            partialMaps.set(i, generateLinearMap(gates[i], gates[i+1]));
            //printMap("PARTIAL " + i, partialMaps[i]);
        }
        
        List<int[]> partiallyMergedMap = new ArrayList<>();
        int keyValue = 0;
        int firstOccurence = 0;
        int otherEnd = 0;
        for (int i = 0; i <= partialMaps.get(1).size(); i++) {
            if (i == partialMaps.get(1).size() || partialMaps.get(1).get(i)[0] != keyValue) {
                int otherStart = otherEnd;
                while (otherEnd < partialMaps.get(0).size() 
                   &&  partialMaps.get(0).get(otherEnd)[1] == keyValue) {
                    otherEnd++;
                }
                for (int j = firstOccurence; j < i; j++) {
                    float t = (j-firstOccurence)/(float)(i-1-firstOccurence);
                    int oi = otherStart + Math.round(t*(otherEnd-1-otherStart));
                    int[] entry = {partialMaps.get(0).get(oi)[0], keyValue, partialMaps.get(1).get(j)[1]};
                    partiallyMergedMap.add(entry);
                }
                if (i != partialMaps.get(1).size()) {
                    keyValue = partialMaps.get(1).get(i)[0];
                    firstOccurence = i;
                }
            }
        }
        //printMap("PARTIALLY MERGED", partiallyMergedMap);
        
        List<int[]> fullyMergedMap = new ArrayList<>();
        keyValue = 0;
        firstOccurence = 0;
        otherEnd = 0;
        for (int i = 0; i <= partiallyMergedMap.size(); i++) {
            if (i == partiallyMergedMap.size() || partiallyMergedMap.get(i)[2] != keyValue) {
                int otherStart = otherEnd;
                while (otherEnd < partialMaps.get(2).size() 
                   &&  partialMaps.get(2).get(otherEnd)[0] == keyValue) {
                    otherEnd++;
                }
                for (int j = firstOccurence; j < i; j++) {
                    float t = (j-firstOccurence)/(float)(i-1-firstOccurence);
                    int oi = otherStart + Math.round(t*(otherEnd-1-otherStart));
                    int[] entry = {partiallyMergedMap.get(j)[0],
                                   partiallyMergedMap.get(j)[1],
                                   keyValue, 
                                   partialMaps.get(2).get(oi)[1]};
                    fullyMergedMap.add(entry);
                }
                if (i != partiallyMergedMap.size()) {
                    keyValue = partiallyMergedMap.get(i)[2];
                    firstOccurence = i;
                }
            }   
        }
        //printMap("FULLY MERGED", fullyMergedMap);
        
        return fullyMergedMap;
    }
}
