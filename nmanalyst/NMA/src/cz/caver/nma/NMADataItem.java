package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.model.ModeExploration;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.visitlab.visualization.properties.IPropertyID;
import java.awt.Color;
import java.util.AbstractMap.SimpleEntry;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Optional;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 *
 * @author pierreb
 */
public class NMADataItem extends DefaultDataItem_OLD implements INMADataItem {

    protected double rmsd;
    protected HashMap<Tunnel, Double> rmsdSel;
    protected NMA mode;
    protected NMACombination modeCombination;
    protected double amplitude;
    protected Vector4f sphere;
    protected HashMap<Tunnel, Double> bottleR;
    protected HashMap<Tunnel, Double> tunnelR;
    protected HashMap<Vector4f, Double> sphereR = new HashMap<>();
    protected HashMap<Vector4f, Double> sphereO = new HashMap<>();
    protected HashMap<Vector4f, Double> sphereD = new HashMap<>();
    protected HashMap<Vector4f, Double> sphereF = new HashMap<>();

    private final NMAController nmaController;

    public NMADataItem(double rmsd, HashMap<Tunnel, Double> rmsdSel, double amplitude, Vector4f sphere, HashMap<Tunnel, Double> br, HashMap<Tunnel, Double> tr, IPropertyID... propertyIDs) {
        super(NMAPropertyID.MODE, NMAPropertyID.PHASE, NMAPropertyID.AMPLITUDE, NMAPropertyID.SPHERE_ID, NMAPropertyID.SPHERE_OVERLAP,
                NMAPropertyID.SPHERE_RADIUS, NMAPropertyID.SPHERE_RADIUS_CHANGE, NMAPropertyID.SPHERE_FLUCTUATION, NMAPropertyID.NMA_RANK);
        this.rmsd = rmsd;
        this.rmsdSel = rmsdSel;
        this.amplitude = amplitude;
        this.bottleR = br;
        this.tunnelR = tr;
        this.sphere = sphere;

        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    public double getRmsd() {
        return rmsd;
    }

    public HashMap<Tunnel, Double> getRMSDSel() {
        return rmsdSel;
    }

    public NMA getMode() {
        return mode;
    }

    public NMACombination getModeCombination() {
        if (modeCombination != null) {
            return modeCombination;
        } else {
            return new NMACombination(
                    nmaController.generateNMACombinationId(), 
                    nmaController.getSelectedStructure(),
                    new LinkedHashSet<>(), 
                    new Color(0, 0, 0));
        }
    }

    public double getAmplitude() {
        return amplitude;
    }

    public Vector4f getSphere() {
        return sphere;
    }

    public double getSphereId(Structure structure) {
        if (structure == null) {
            return 0d;
        }

        Tunnel activeTunnel = nmaController.getActiveTunnelByStruct(structure);
        if (activeTunnel == null) {
            return 0d;
        }

        int currentInitialSnap = nmaController.getActiveInitialTunnelSnapshotIdByTunnel(activeTunnel);
        TunnelSnapshot activeTunnelSnap = activeTunnel.getTunnelSnapshotById(currentInitialSnap);
        // Getting the latest ModeExploration by structure
        boolean isDataItemFromCombine = this.getModeCombination() != null
                && !this.getModeCombination().getNmaSet().isEmpty();
        Optional<ModeExploration> latestModeExpl = nmaController.getLatestModeExploration(structure, isDataItemFromCombine);
        if (latestModeExpl.isPresent()) {
            Tunnel latestTunnel = latestModeExpl.get().getTunnel();
            //TunnelSnapshot latestTunnelSnap = latestTunnel.getTunnelSnapshotById(currentInitialSnap);          
            TunnelSnapshot modeTrajectoryMiddleTunnelSnap = latestModeExpl.get().getCurrentInitialTunnelSnapshot();
            if (activeTunnelSnap != null) {
                return (double) activeTunnelSnap.getSpheres().indexOf(sphere);
            } else if (latestTunnel != null && modeTrajectoryMiddleTunnelSnap != null && modeTrajectoryMiddleTunnelSnap.getSpheres().contains(sphere)) {
                return (double) modeTrajectoryMiddleTunnelSnap.getSpheres().indexOf(sphere);
            } else {
                throw new RuntimeException();
            }
        } else {
            return 0d;
        }
    }

    public HashMap<Tunnel, Double> getBottleR() {
        return bottleR;
    }

    public HashMap<Tunnel, Double> getTunnelR() {
        return tunnelR;
    }

    public HashMap<Vector4f, Double> getSphereR() {
        return sphereR;
    }

    public HashMap<Vector4f, Double> getSphereO() {
        return sphereO;
    }

    public HashMap<Vector4f, Double> getSphereD() {
        return sphereD;
    }

    public void setMode(NMA mode) {
        this.mode = mode;
    }

    public void setModeCombination(NMACombination modeCombination) {
        this.modeCombination = modeCombination;
    }

    public void setRmsd(double rmsd) {
        this.rmsd = rmsd;
    }

    public void setRmsdSel(SimpleEntry<Tunnel, Double> rmsdSel) {
        this.rmsdSel.put(rmsdSel.getKey(), rmsdSel.getValue());
    }

    public void setBottleR(SimpleEntry<Tunnel, Double> br) {
        this.bottleR.put(br.getKey(), br.getValue());
    }

    public void setTunnelR(SimpleEntry<Tunnel, Double> br) {
        this.tunnelR.put(br.getKey(), br.getValue());
    }

    public void setSphereR(SimpleEntry<Vector4f, Double> sr) {
        sphereR.put(sr.getKey(), sr.getValue());
    }

    public void setSphereO(SimpleEntry<Vector4f, Double> sr) {
        sphereO.put(sr.getKey(), sr.getValue());
    }

    public void setSphereD(SimpleEntry<Vector4f, Double> sr) {
        sphereD.put(sr.getKey(), sr.getValue());
    }

    public void setSphereF(SimpleEntry<Vector4f, Double> sr) {
        sphereF.put(sr.getKey(), sr.getValue());
    }

    @Override
    public double getBR() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && bottleR.containsKey(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()))) {
            return bottleR.get(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()));
        } else {
            return 0d;
        }
    }

    @Override
    public double getStructRMSD() {
        return rmsd;
    }

    @Override
    public double getTunnelRMSD() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && rmsdSel.containsKey(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()))) {
            return rmsdSel.get(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()));
        } else {
            return 0d;
        }
    }

    @Override
    public double getTunnelRadius() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && tunnelR.containsKey(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()))) {
            return tunnelR.get(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()));
        } else {
            return 0d;
        }
    }

    @Override
    public double getSphereRadius() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && sphereR.containsKey(this.sphere)) {
            double test = sphereR.get(this.sphere);
            return test;
        } else {
            return 0d;
        }
    }

    @Override
    public double getSphereRadiusChange() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && sphereD.containsKey(this.sphere)) {
            double test = sphereD.get(this.sphere);
            return test;
        } else {
            return 0d;
        }
    }

    @Override
    public double getSphereOverlap() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && sphereO.containsKey(this.sphere)) {
            double test = sphereO.get(this.sphere);
            return test;
        } else {
            return 0d;
        }
    }

    @Override
    public double getSphereFluctuation() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && sphereF.containsKey(this.sphere)) {
            double test = sphereF.get(this.sphere);
            return test;
        } else {
            return 0d;
        }
    }

    @Override
    public double getModeNumber() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null) {
            return (double) this.mode.getNumber();
        } else {
            return 0d;
        }
    }

}
