package com.caversoft.structure.algorithm;

import com.caversoft.core.utilities.PromiseUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.vecmath.Vector3f;
import net.tascalate.concurrent.CompletableTask;
import net.tascalate.concurrent.Promise;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;

/**
 * This class computes and manages B-factors for structure atoms.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid>"Adam Jurčík</a>
 */
@ServiceProvider(service = BFactorManager.class)
public class BFactorManager {
    
    /**
     * Computed B-factors and statistics.
     */
    private Map<Structure, Float> maxBFactors = new HashMap<>();
    private Map<Structure, Float> minBFactors = new HashMap<>();
    private Map<Structure, Map<Atom, Float>> atomBFactors = new HashMap<>();
    /**
     * Async executor.
     */
    private RequestProcessor rp = new RequestProcessor("CA-BFactors", 1, true);
    /**
     * B-factor computations (running, succeeded or cancelled).
     */
    private Map<Structure, Promise<Map<Atom, Float>>> computations = new HashMap<>();
    
    public Promise<Map<Atom, Float>> getBFactors(Structure structure) {
        if (computations.containsKey(structure)) {
            // prevent re-starting computation
            return computations.get(structure);
        }
        
        ProgressHandle ph = ProgressHandleFactory.createHandle("Calculating atomic B-factors", () -> {
            return computations.get(structure).cancel(true);
        });
        
        Promise<Map<Atom, Float>> bFactors = CompletableTask.supplyAsync(() -> {
            try {
                computeBFactors(structure, ph);
                return atomBFactors.get(structure);
            } finally {
                ph.finish();
            }
        }, rp);
        
        ph.start();
        
        computations.put(structure, bFactors);
        
        return bFactors;
    }
    
    public float getMinBFactor(Structure structure) {
        return getMinMaxBFactor(structure, minBFactors);
    }
    
    public float getMaxBFactor(Structure structure) {
        return getMinMaxBFactor(structure, maxBFactors);
    }
    
    private float getMinMaxBFactor(Structure structure, Map<Structure, Float> bFactors) {
        if (!hasBFactors(structure)) {
            throw new IllegalStateException("B-factors not computed yet");
        }
        return bFactors.get(structure);
    }
    
    public boolean hasBFactors(Structure structure) {
        Promise<?> p = computations.get(structure);
        return p != null && p.isDone() && !PromiseUtils.cancelledOrFailed(p);
    }
    
    public void resetBFactors(Structure structure) {
        Promise<?> p = computations.remove(structure);
        if (p != null && !p.isDone()) {
            p.cancel(true);
        }
    }
    
    /**
     * http://gepard.bioinformatik.uni-saarland.de/teaching/previous-semesters/ws-2007-08/pro-seminar/presentations-ws07-08/Topic7-seminar.pdf
     * 
     * @param structure 
     */
    private void computeBFactors(Structure structure, ProgressHandle ph) {
        ph.switchToDeterminate(2 * structure.getSnapshotCount());
        
        // compute mean atom positions
        Vector3f[] meanPositions = Stream.generate(Vector3f::new)
                .limit(structure.getAtomCount())
                .toArray(Vector3f[]::new);
        
        for (int s = 0; s < structure.getSnapshotCount(); s++) {
            if (Thread.interrupted()) {
                // cancelled
                return;
            }
            
            // update by one snapshot
            List<Vector3f> ap = structure.getSnapshot(s);
            for (int i = 0; i < ap.size(); i++) {
                meanPositions[i].add(ap.get(i));
            }
            
            // update progress
            ph.progress(s + 1);
        }
        
        float invSnapshotCount = 1f / structure.getSnapshotCount();
        for (Vector3f map : meanPositions) {
            map.scale(invSnapshotCount);
        }
        
        // compute per atom fluctuations
        float[] factors = new float[structure.getAtomCount()];
        Arrays.fill(factors, 0f);
        
        Vector3f d = new Vector3f();
        for (int s = 0; s < structure.getSnapshotCount(); s++) {
            if (Thread.interrupted()) {
                // cancelled
                return;
            }
            
            // update by one snapshot
            List<Vector3f> snapshot = structure.getSnapshot(s);
            for (int i = 0; i < structure.getAtomCount(); i++) {
                d.sub(snapshot.get(i), meanPositions[i]);
                factors[i] += d.dot(d);
            }
            
            // update progress
            ph.progress(structure.getSnapshotCount() + s + 1);
        }
        
        for (int i = 0; i < factors.length; i++) {
            factors[i] *= invSnapshotCount;
            factors[i] = (float) (8f * Math.PI * Math.PI * factors[i] / 3f) /*(float) Math.sqrt(factors[i])*/;
        }
        
        Map<Atom, Float> atomFactors = new HashMap<>();
        for (Atom a : structure.getAtoms()) {
            atomFactors.put(a, factors[a.getId()]);
        }
        
        float maxFactor = 0f;
        float minFactor = Float.MAX_VALUE;
        for (Map.Entry<Atom, Float> af : atomFactors.entrySet()) {
            if (!af.getKey().getResidue().isAminoAcid()) {
                // consider only amino acids
                continue;
            }
            float f = af.getValue();
            if (f > maxFactor) {
                maxFactor = f;
            }
            if (f < minFactor) {
                minFactor = f;
            }
        }

        atomBFactors.put(structure, atomFactors);
        maxBFactors.put(structure, maxFactor);
        minBFactors.put(structure, minFactor);
    }
    
}
