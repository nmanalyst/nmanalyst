package com.caversoft.tunnel.util;

import com.caversoft.color.Color;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.algorithm.AtomSearchGrid;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.color.TunnelColorProfile;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.color.strategy.TunnelUniformColoringStrategy;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.netbeans.api.annotations.common.NonNull;

/**
 * TODO JavaDoc
 * 
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class TunnelUtils {
    
    private static Log log = new Log(TunnelUtils.class);
    
    public static double distance(Vector4f g1, Vector4f g2) {
        double distance = Math.sqrt(Math.pow(g1.x - g2.x, 2)
                + Math.pow(g1.y - g2.y, 2)
                + Math.pow(g1.z - g2.z, 2));
        return distance;
    }

    public static double minRadius(TunnelSnapshot snapshot) {
        double minWidth = Double.MAX_VALUE;
        for (int i = 0; i < snapshot.getSphereCount(); i++) {
            Vector4f sphere = snapshot.getSphere(i);
            minWidth = Math.min(minWidth, sphere.w);
        }
        return minWidth;
    }

    public static double maxRadius(TunnelSnapshot snapshot) {
        double maxWidth = Double.MIN_VALUE;
        for (int i = 0; i < snapshot.getSphereCount(); i++) {
            Vector4f sphere = snapshot.getSphere(i);
            maxWidth = Math.max(maxWidth, sphere.w);
        }
        return maxWidth;
    }

    public static double avgRadius(TunnelSnapshot tunnel) {
        double widthSum = 0;
        for (int i = 0; i < tunnel.getSphereCount(); i++) {
            Vector4f sphere = tunnel.getSphere(i);
            widthSum += sphere.w;
        }
        return widthSum / tunnel.getSphereCount();
    }

    public static double length(TunnelSnapshot tunnel) {
        double length = 0;
        Vector4f a;
        Vector4f b = tunnel.getSphere(0);
        for (int i = 1; i < tunnel.getSphereCount(); i++) {
            a = b;
            b = tunnel.getSphere(i);
            length += distance(a, b);
        }
        return length;
    }

    public static double curvature(TunnelSnapshot tunnel) {
        double length = length(tunnel);
        double distance = distance(tunnel.getSphere(0), tunnel.getSphere(tunnel.getSphereCount() - 1));
        return length / distance;
    }
    
    public static int indexOfBottleneck(TunnelSnapshot tunnel) {
        int index = 0;
        int bottleneck = 0;
        float min = Float.MAX_VALUE;
        for (Vector4f s : tunnel.getSpheres()) {
            if (min > s.w) {
                bottleneck = index;
                min = s.w;
            }
            index++;
        }
        return bottleneck;
    }
    
    public static Vector3f tunnelDirection(TunnelSnapshot ts, int index, int samples) {
        //int minSample = Math.max(index - samples, 0);
        //int maxSample = Math.min(index + samples, ts.getSphereCount());
        Vector3f avg = new Vector3f();
        for (int i = index - samples; i < index + samples; i++) {
            int s0 = Math.min(Math.max(i, 0), ts.getSphereCount() - 2);
            Vector3f p0 = VecmathUtils.asVector3f(ts.getSphere(s0));
            Vector3f p1 = VecmathUtils.asVector3f(ts.getSphere(s0 + 1));
            
            p1.sub(p0);
            p1.normalize();
            
            avg.add(p1);
        }
        avg.normalize();
        
        return avg;
    }
    
    /**
     * Computes lining atoms based on heuristics that detects lining atoms as
     * those that are at most <code>distance</code> far from any tunnel sphere.
     * See {@link cz.caver.caver3.chemistry.AtomSearchTree#getAtomsWithinDistanceFromPoint(geometry.primitives.Point, double)}.
     * The computation is accelerated by using {@link AtomSearchGrid} structure.
     * 
     * @param structure
     * @param ts
     * @param distance
     * @return 
     */    
    public static Set<Atom> liningAtoms(Structure structure, TunnelSnapshot ts, float distance) {
        List<Atom> atoms = structure.getAtoms();
        List<Vector4f> spheres = ts.getSpheres();
        if (atoms.isEmpty() || spheres.isEmpty()) {
            return Collections.emptySet();
        }
        
        int snapshot = ts.getSnapshotId();
        
        // compute AABB of structure atoms and max atom radius
        float ar = Chemistry.getElementVDWRadius(atoms.get(0));
        Vector3f min = new Vector3f(atoms.get(0).getPosition(snapshot));
        Vector3f max = new Vector3f(min);
        for (Atom atom : atoms) {
            Vector3f ap = atom.getPosition(snapshot);
            VecmathUtils.min(min, ap);
            VecmathUtils.max(max, ap);
            ar = Math.max(ar, Chemistry.getElementVDWRadius(atom));
        }
        
        // compute max radius of tunnel spheres
        float sr = spheres.get(0).w;
        for (Vector4f s : spheres) {
            sr = Math.max(sr, s.w);
        }
        
        // make cells larger, so that we can be sure about using first neighbors
        float cellSize = distance + ar + sr + 0.2f;
        AtomSearchGrid asg = new AtomSearchGrid(new HashSet<>(atoms), snapshot, min, max, cellSize);
        
        Set<Atom> lining = new HashSet<>();
        for (Vector4f s : spheres) {
            Vector3f sc = new Vector3f(s.x, s.y, s.z);
            int[] coords = asg.getLocalCoords(sc);
            // check all neighbors
            int sx = coords[0];
            int sy = coords[1];
            int sz = coords[2];
            for (int x = sx - 1; x <= sx + 1; x++) {
                for (int y = sy - 1; y <= sy + 1; y++) {
                    for (int z = sz - 1; z <= sz + 1; z++) {
                        List<Atom> cellAtoms = asg.getCellContent(x, y, z);
                        if (cellAtoms == null) {
                            // FIXME interface of AtomSearchGrid
                            // there are no atoms
                            continue;
                        }
                        for (Atom a : cellAtoms) {
                            Vector3f ap = a.getPosition(snapshot);
                            float d = distance + s.w + Chemistry.getElementVDWRadius(a);
                            if (VecmathUtils.distanceSquared(sc, ap) <= d * d) {
                                lining.add(a);
                            }
                        }
                    }
                }
            }
        }
        
        return lining;
    }
    
    /**
     * Computes lining residues based on heuristics that detects lining atoms as
     * those that are at most <code>distance</code> far from any tunnel sphere.
     * See {@link cz.caver.caver3.chemistry.AtomSearchTree#getAtomsWithinDistanceFromPoint(geometry.primitives.Point, double)}.
     * The computation is accelerated by using {@link AtomSearchGrid} structure
     * and the method employs {@link #liningAtoms(Structure, TunnelSnapshot, distance)}.
     * 
     * @param structure
     * @param ts
     * @param distance
     * @return 
     */
    public static Set<Residue> liningResidues(Structure structure, TunnelSnapshot ts, float distance) {
        Set<Atom> atoms = liningAtoms(structure, ts, distance);
        return StructureHelper.getResidues(atoms);
    }
    
    /**
     * Computes lining atoms in bottleneck. The method does not use any data
     * structure to accelerate its computation, since it is supposed to be used
     * only once for one snapshot.
     * 
     * @param structure
     * @param ts
     * @param distance
     * @return 
     */
    public static Set<Atom> bottleneckAtoms(Structure structure, TunnelSnapshot ts, float distance) {
        List<Atom> atoms = structure.getAtoms();
        if (atoms.isEmpty() || ts.getSpheres().isEmpty()) {
            return Collections.emptySet();
        }
        
        int bi = indexOfBottleneck(ts);
        int snapshot = ts.getSnapshotId();
        
        // get bottleneck sphere
        Vector4f bs = ts.getSphere(bi);
        Vector3f cbs = VecmathUtils.asVector3f(bs);
        // get atom positions
        List<Vector3f> positions = structure.getSnapshot(snapshot);

        // find bottleneck lining residues (atoms <= distance A)
        Set<Atom> bottleneck = new HashSet<>();
        for (int ai = 0; ai < atoms.size(); ai++) {
            Atom a = atoms.get(ai);
            Vector3f ap = positions.get(ai);
            float ar = Chemistry.getElementVDWRadius(a);
            float d = distance + bs.w + ar;
            if (VecmathUtils.distanceSquared(cbs, ap) <= d * d) {
                bottleneck.add(a);
            }
        }
        
        return bottleneck;
    }
    
    public static Set<Residue> bottleneckResidues(Structure structure, TunnelSnapshot ts, float distance) {
        Set<Atom> atoms = bottleneckAtoms(structure, ts, distance);
        return StructureHelper.getResidues(atoms);
    }
    
    /**
     * Returns color for the {@code tunnel}. The color is obtained using the
     * current Spheres & Centerline uniform coloring strategy.
     * <p>
     * <b>Note:</b> When color cannot be obtained as of {@code null} color
     * profile, {@link Color#GRAY} is returned and a warning is logged. This
     * method of tunnel coloring is intended to be tested.
     * 
     * @param tunnel
     * 
     * @return tunnel color or gray if not available, never {@code null}
     */
    public static @NonNull Color getColor(Tunnel tunnel) {
        TunnelColorController tcc = TunnelColorController.getDefault();
        
        TunnelColorProfile profile = (TunnelColorProfile) tcc.getColorProfile(
                TunnelColoringGroup.SPHERES_AND_CENTERLINE, tunnel);
        
        if (profile == null) {
            return warnDefaultColor(tunnel);
        }
        
        ColoringStrategy uniform = profile.getCurrentColoringStrategy(tcc.UNIFORM_COLORING_TYPE);
        
        if (uniform != null && uniform instanceof TunnelUniformColoringStrategy) {
            return ((TunnelUniformColoringStrategy) uniform).getColor(tunnel, profile);
        } else {
            return warnDefaultColor(tunnel);
        }
    }
    
    private static Color warnDefaultColor(Tunnel tunnel) {
        log.warn("Default (gray) color returned for tunnel " + tunnel.getName());
        log.warn(Arrays.toString(Thread.currentThread().getStackTrace()));
        return Color.GRAY;
    }
    
    public static int clusterId(Tunnel tunnel) {
        int clusterId = tunnel.getPriority();
        if (clusterId == 0) {
            // use Tunnel index within TunnelResult when priority N/A
            clusterId = tunnel.getTunnelResult().getTunnels()
                    .indexOf(tunnel) + 1; // cluster ID starts from 1
        }
        return clusterId;
    }
    
}
