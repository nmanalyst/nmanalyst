package com.caversoft.statistics;

import com.caversoft.structure.primary.Residue;
import caver.api.io.TunnelProfileEntry;
import caver.api.io.TunnelProfileEntrySphere;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector3f;

/**
 * This class adapts {@link TunnelProfileEntry} class such that it can queried
 * whether a residue is a bottleneck residue. See {@link #isBottleneckResidue}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class StatisticsTunnelProfileEntry {
    
    private TunnelProfileEntry entry;
    private Set<Residue> bottleneckResidues = null;
    private int bottleneckClosestSphereIndex;

    public StatisticsTunnelProfileEntry(TunnelProfileEntry entry) {
        this.entry = entry;
    }
    
    public boolean isBottleneckResidue(int sphereId, Residue residue) {
        if (bottleneckResidues == null || bottleneckClosestSphereIndex == -1) {
            return false;
        }

        return bottleneckClosestSphereIndex == sphereId && bottleneckResidues.contains(residue);
    }

    public void setBottleneckResidues(Vector3f bPosition, Set<Residue> residues) {
        bottleneckClosestSphereIndex = -1;
        
        Vector3f dist = new Vector3f();
        float minDistSq = Float.MAX_VALUE;
        for (int i = 0; i < entry.getSpheres().size(); i++) {
            TunnelProfileEntrySphere sphere = entry.getSphere(i);
            
            dist.sub(bPosition, sphere.getPosition());
            float dSq = dist.lengthSquared();
            if (dSq < minDistSq) {
                bottleneckClosestSphereIndex = i;
                minDistSq = dSq;
            }
        }

        if (bottleneckClosestSphereIndex > 0) {
            bottleneckResidues = residues;
        }
    }

    public TunnelProfileEntrySphere getSphere(int id) {
        return entry.getSphere(id);
    }

    public String getSnapshot() {
        return entry.getSnapshot();
    }

    public int getClusterId() {
        return entry.getClusterId();
    }

    public int getTunnelId() {
        return entry.getTunnelId();
    }

    public float getThroughput() {
        return entry.getThroughput();
    }

    public float getCost() {
        return entry.getCost();
    }

    public float getBottleneck() {
        return entry.getBottleneck();
    }

    public float getAverageRErrorBound() {
        return entry.getAverageRErrorBound();
    }

    public float getMaxRErrorBound() {
        return entry.getMaxRErrorBound();
    }

    public float getBottleneckRErrorBound() {
        return entry.getBottleneckRErrorBound();
    }

    public float getCurvature() {
        return entry.getCurvature();
    }

    public float getLength() {
        return entry.getLength();
    }

    public List<TunnelProfileEntrySphere> getSpheres() {
        return entry.getSpheres();
    }

    // xjurc: remove when StatisticsParses re-factored
    public void addSphere(TunnelProfileEntrySphere sphere) {
        entry.addSphere(sphere);
    }
    
}
