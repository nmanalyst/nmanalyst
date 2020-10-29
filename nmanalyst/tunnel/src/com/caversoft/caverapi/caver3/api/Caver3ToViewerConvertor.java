package com.caversoft.caverapi.caver3.api;

//import cz.caver.caver3.algorithms.clustering.mcal.Clusters;
import chemistry.pdb.SnapId;
import caver.tunnels.Tunnel;
import caver.tunnels.Tunnels;
import geometry.primitives.Point;
import geometry.primitives.Sphere;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector4f;

/**
 *
 * @author Ondřej Strnad <author07@nmanalyst.invalid>
 */
public final class Caver3ToViewerConvertor {

    /**
     *
     * @param frameId
     * @param tunnels
     * @return
     */
    public static com.caversoft.tunnel.model.Tunnel convert(SnapId frameId, Tunnels tunnels) {
        com.caversoft.tunnel.model.Tunnel tunnel = new com.caversoft.tunnel.model.Tunnel();

        for (Tunnel t : tunnels.getTunnels()) {
            tunnel.addTunnelSnapshot(convert(frameId.getNumber(), frameId, t));
        }

        return tunnel;
    }

    /**
     *
     * @param tunnel
     * @return
     */
    public static TunnelSnapshot convert(int snapId, SnapId frameId, Tunnel tunnel) {

        TunnelSnapshot ts = new TunnelSnapshot(tunnel.getPriority(), snapId);

        // main spheres of the tunnel
        try {
            ts.setName(Integer.toString(tunnel.getId()));
            // FIXME probably not needed
//            ts.setFilename(frameId.getPdbFile().getName()); 
            
            // FIXME unused second argument
            List<Sphere> spheres = tunnel.computeProfile(0.5, Double.NaN);

            for (int i = 0; i < spheres.size(); i++) {
                Sphere s = spheres.get(i);
                Point p = s.getS();
                ts.addSphere(new Vector4f((float) p.getX(), (float) p.getY(), (float) p.getZ(), (float) s.getR()));               
            }                       
        } catch (Exception exc) {
            System.err.println("Caver3ToViewerConvertor.convert exception\n" + exc.toString());
        }

        return ts;
    }

    /**
     *
     * @return
     */
    private static boolean isGateValid(Gate gate) {
        int[] verts = gate.getVertices();

        return verts[0] != verts[1] && verts[1] != verts[2] && verts[0] != verts[2];
    }

    /**
     *
     * @param gatesIds
     * @param approxNum
     * @param atoms
     * @return
     */
    public static List<Gate> c3GatesTocvGates(int[][] gatesIds, int approxNum, Map<Integer, Atom> sortedAtoms) {
        //Map<String, int[]> uniqueGates = new HashMap<String, int[]>();

        List<Gate> gates = new ArrayList<>();

        for (int g = 0; g < gatesIds.length; g++) {
            Gate gate = new Gate(gatesIds[g]);

            if (isGateValid(gate) && !gates.contains(gate)) {
                gates.add(gate);
            }
            //int[] c3Vert = gatesIds[g];

            //Arrays.sort(c3Vert);
            //String key = Arrays.toString(c3Vert);

            //if (!uniqueGates.containsKey(key)) {
            //    uniqueGates.put(key, c3Vert);
            //}
        }

//        for (int[] gateIds : uniqueGates.values()) {
//            gates.add(new Gate(gateIds));
//        }

        return gates;
    }

    public static TunnelResult convert(/*Clusters clusters*/) {
        TunnelResult result = new TunnelResult();
//        
//        Result result = new Result();
//        
//        for(Map.Entry<SnapId, List<Tunnel>> pair : clusters.getTunnelsBySnapshots().entrySet()) {
//        
//            ResultingGroup group = new ResultingGroup();
//            
//            for(Tunnel t : pair.getValue()) {
//                Channel ch = tunnelToChannel(t);
//                ch.setSnapshotId(pair.getKey().getNumber());
//                group.addChannel(ch);
//            }
//            
//            result.addGroup(group);
//        }
//        
//        return result;
        return result;
    }

    /**
     * *
     *
     * @param c3Res
     * @return
     */
    public static Residue convert(chemistry.Residue c3Res) {
        Residue res = new Residue();

        for (chemistry.Atom c3A : c3Res.getAtoms()) {
        }

        return res;
    }

    /**
     * *
     *
     * @param c3At
     * @return
     */
    private static Atom convert(chemistry.Atom c3At) {
//        Atom atom = new Atom();
//        
//        atom.setSerialNumber(c3At.getSerialNumber());
//        atom.setElement(c3At.getElement().getName());
//        
//        return atom;
//        
//        Vector3f p = a.getPosition();          
//        
//        ResidueId rId = createResidueId(a.getResidue());
//        
//        if(Character.isWhitespace(rId.getInsertionCode())) {
//            rId = createResidueId(a.getResidue());
//        }
//        
//        return new AtomFactory(ViewerToCaver3Convertor.periodicTable, ViewerToCaver3Convertor.atomRadii).createAtom(
//                a.getName(), 
//                rId,                                    
//                DataModel.getAtomType(a.getElement()).getIdentifier(), 
//                a.getResidue().getIdentifier(),
//                a.getSerialNumber(), 
//                p.x, 
//                p.y, 
//                p.z, 
//                a.getTemperatureFactor()
//                );
        return null;
    }
}
