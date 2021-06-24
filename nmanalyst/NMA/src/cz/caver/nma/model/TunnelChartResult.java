/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

import com.caversoft.tunnel.model.Tunnel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

/**
 *
 * @author pierreb
 */
public class TunnelChartResult implements Comparable<TunnelChartResult> {

    private ModeTrajectory modeTraj;
    private Tunnel tunnel;
    /**
     * Unique ID.
     */
    final private int internalId;
    private List<HashMap<NMA, Float>> out;
    /**
     * Counter for generating of unique ID's.
     */
    private static int idCounter = 0;

    public TunnelChartResult(ModeTrajectory modeTraj, Tunnel tunnel) {
        this.internalId = ++idCounter;
        this.modeTraj = modeTraj;
        this.tunnel = tunnel;
        this.out = new ArrayList<>();
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof TunnelChartResult)) {
            return false;
        }
        TunnelChartResult other = (TunnelChartResult) obj;
        return modeTraj == other.getModeTraj() && tunnel == other.getTunnel();
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 79 * hash + internalId;
        //hash = 79 * hash + Objects.hashCode(this.name);
        return hash;
    }

    @Override
    public int compareTo(TunnelChartResult o) {
        return Comparator.comparing(TunnelChartResult::getInternalId)
                .thenComparing(TunnelChartResult::getModeTraj)
                .thenComparing(TunnelChartResult::getTunnel)
                .compare(this, o);
    }

    public int getInternalId() {
        return internalId;
    }

    public ModeTrajectory getModeTraj() {
        return modeTraj;
    }

    public void setModeTraj(ModeTrajectory modeTraj) {
        this.modeTraj = modeTraj;
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    public void setTunnel(Tunnel tunnel) {
        this.tunnel = tunnel;
    }

    public List<HashMap<NMA, Float>> getOut() {
        return out;
    }

    public void setOut(List<HashMap<NMA, Float>> out) {
        this.out = out;
    }
}
