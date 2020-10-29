package com.caversoft.statistics;

import caver.api.io.BottleneckEntry;
import caver.api.io.ResidueEntry;
import caver.api.io.SummaryEntry;
import caver.api.io.TunnelCharacteristicsEntry;
import caver.api.io.TunnelProfileEntry;
import caver.api.io.TunnelProfileEntrySphere;
import com.caversoft.caverapi.caver3.api.parsers.StatisticsMergedTunnelsHelper;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.caver2.math.Distance;
import cz.caver.caver2.math.VectorMath;
import edu.wlu.cs.levy.CG.KDTree;
import edu.wlu.cs.levy.CG.KeyDuplicateException;
import edu.wlu.cs.levy.CG.KeySizeException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StatisticsCalculator {

    private static Log log = new Log(StatisticsCalculator.class);
    
    /**
     *
     * @param result
     * @return
     */
    public static List<SummaryEntry> createSummaryEntries(TunnelResult result) {
        List<SummaryEntry> entries = new ArrayList<>();
        float vals[];

        for (Tunnel tunnel : result) {
            SummaryEntry entry = new SummaryEntry();
            entry.setId(tunnel.getPriority());
            entry.setNo(tunnel.getTunnelsCount());
            entry.setNo_snaps(tunnel.getNumberOfUniqueSnapshots());
            vals = getValues(tunnel, "getBottleneckRadius");
            entry.setAvg_br(average(vals));
            entry.setSd(standardDeviation(vals));
            entry.setMax_br(min(vals));

            vals = getValues(tunnel, "getLength");
            entry.setAvg_l(average(vals));
            entry.setSd2(standardDeviation(vals));

            vals = getValues(tunnel, "getCurvature");
            entry.setAvg_c(average(vals));
            entry.setSd3(standardDeviation(vals));

            entry.setPriority(tunnel.getPriority());

            vals = getValues(tunnel, "getThroughput");
            entry.setAvg_throughput(average(vals));
            entry.setSd4(standardDeviation(vals));
            entry.setAvg_up_e_br(0f);
            entry.setSd5(0f);
            entry.setMax_up_e_br(0f);
            entry.setAvg_up_e_tr(0f);
            entry.setMax_up_e_tr(0f);

            entries.add(entry);
        }

        return entries;
    }

    /**
     *
     * @param structure
     * @param result
     * @return
     */
    public static List<TunnelCharacteristicsEntry> createTunnelCharacteristicsEntries(Structure structure, TunnelResult result) {
        List<TunnelCharacteristicsEntry> entries = new ArrayList<>();

        for (Tunnel tunnel : result.getTunnels()) {
            for (TunnelSnapshot snapshot : tunnel.getTunnelSnapshots()) {
                TunnelCharacteristicsEntry entry = new TunnelCharacteristicsEntry();

                entry.setBottleneck(snapshot.getBottleneckRadius());
                entry.setBottleneckRErrorBound("N/A");
                entry.setClusterId(tunnel.getPriority());
                entry.setCost(snapshot.getCost());
                entry.setCurvature(snapshot.getCurvature());
                entry.setLength(snapshot.getLength());
                entry.setSnapshot(structure.getName() + ":" + snapshot.getSnapshotId());
                entry.setSnapshotId(snapshot.getSnapshotId() + 1);
                entry.setThroughput(snapshot.getThroughput());
                entry.setTunnelId(tunnel.getPriority()); //result.getTunnels().indexOf(tunnel));

                entries.add(entry);
            }
        }

        return entries;
    }

    /**
     *
     * @param result
     * @return
     */
    public static List<TunnelProfileEntry> createTunnelProfilesData(TunnelResult result) {
        List<TunnelProfileEntry> entries = new ArrayList<>();

        for (Tunnel tunnel : result.getTunnels()) {
            for (TunnelSnapshot snapshot : tunnel.getTunnelSnapshots()) {
                TunnelProfileEntry entry = new TunnelProfileEntry();

                entry.setAverageRErrorBound(0f);
                entry.setBottleneck(snapshot.getBottleneckRadius());
                entry.setBottleneckRErrorBound(0f);
                entry.setClusterId(tunnel.getPriority());
                entry.setCost(snapshot.getCost());
                entry.setCurvature(snapshot.getCurvature());
                entry.setLength(snapshot.getLength());
                entry.setMaxRErrorBound(0f);
                entry.setSnapshot(snapshot.getName());

                Vector4f lastS = null;
                float length = 0;
                for (Vector4f s : snapshot.getSpheres()) {
                    TunnelProfileEntrySphere sphere = new TunnelProfileEntrySphere();

                    if (lastS != null) {
                        length += Distance.dist(lastS, s);
                    }

                    sphere.setLength(length);
                    sphere.setDistance(Distance.dist(snapshot.getSphere(0), s));
                    sphere.setUpperLimitOfROverestimation(0f);
                    sphere.setX(s.x);
                    sphere.setY(s.y);
                    sphere.setZ(s.z);
                    sphere.setR(s.w);
                    entry.addSphere(sphere);

                    lastS = s;
                }
                entry.setThroughput(snapshot.getThroughput());
                entry.setTunnelId(tunnel.getId());

                entries.add(entry);
            }
        }

        return entries;
    }

    /**
     *
     * @param result
     * @return
     */
    public static List<ResidueEntry> getResiduesEntries(TunnelResult result) {
        Set<ResidueEntry> entries = new HashSet<>();

        List<Atom> atoms = result.getStructure().getAtoms();

        KDTree<Atom> tree = getKdTree(result.getStructure().getCurrentKeyFrameSafe(), atoms);
        float maxR = getMaxRadius(atoms);

        for (Tunnel t : result.getTunnels()) {
            Set<Residue> residues = new TreeSet<>();
            for (TunnelSnapshot ts : t.getTunnelSnapshots()) {
                List<Set<Atom>> contactAtoms;

                if (ts.getContactAtoms() == null) {
                    contactAtoms = getContactAtoms(ts, tree, maxR);
                } else {
                    contactAtoms = ts.getContactAtoms();
                }

                for (Set<Atom> setOfAtoms : contactAtoms) {
                    for (Atom a : setOfAtoms) {
                        residues.add(a.getResidue());
                    }
                }
            }

            for (Residue r : residues) {
                ResidueEntry e = new ResidueEntry(r.getChain().toString(), r.getSequenceNumber(), r.getChainSequenceIdef(), new HashMap<>());
                entries.add(e);
            }
        }

        // ---- merged tunnels
        StatisticsMergedTunnelsHelper.mergeResidueEntries(result, entries);
        // ---- /merged tunnels

        return new ArrayList<>(entries);
    }

    public static List<BottleneckEntry> getBottleneckEntries(TunnelResult tr) {
        List<BottleneckEntry> entries = new ArrayList<>();

        // TODO: finish
        return entries;
    }

    /**
     *
     * @param snap
     * @param allAtoms
     * @return
     */
    public static KDTree<Atom> getKdTree(int snap, List<Atom> allAtoms) {
        KDTree<Atom> tree = new KDTree<>(3);

        for (Atom a : allAtoms) {
            Vector3f pos = a.getPosition(snap);

            try {
                tree.insert(new double[]{pos.x, pos.y, pos.z}, a);
            } catch (KeySizeException | KeyDuplicateException e) {
                //Logger.getLogger("caver").log(Level.SEVERE, warning, e);
            }
        }

        return tree;
    }

    private static float getMaxRadius(List<Atom> allAtoms) {
        float maxR = 0;
        for (Atom a : allAtoms) {
            maxR = Math.max(maxR, a.getType().getVDWRadius());
        }

        return maxR;
    }

    public static List<Set<Atom>> getContactAtoms(TunnelSnapshot snap, List<Atom> allAtoms) {
        KDTree<Atom> tree = getKdTree(snap.getSnapshotId(), allAtoms);

        return getContactAtoms(snap, tree, getMaxRadius(allAtoms));
    }

    /**
     * This function is similar to
     * Caver3.Statistics.getAtomsWithinDistanceFromPoint() but not dependent on
     * Caver 3's data structures.
     *
     * @param result
     * @param atoms
     * @param clusterId
     * @param tunnelId
     * @param snapId
     * @return
     */
    public static List<Set<Atom>> getContactAtoms(TunnelSnapshot snap, KDTree<Atom> tree, float maxR) {
        float distance = 3.0f;

        List<Set<Atom>> result = new ArrayList<>();

        for (int i = 0; i < snap.getSphereCount(); i++) {
            Set<Atom> collisions = new HashSet<>();
            List<Atom> atoms;

            try {
                Vector3f p = VectorMath.toVector3f(snap.getSphere(i));
                atoms = tree.nearestEuclidean(new double[]{p.x, p.y, p.z}, distance + maxR);

                for (Atom a : atoms) {
                    Vector3f ac = a.getPosition(snap.getSnapshotId());
                    double d = a.getType().getVDWRadius() + distance;
                    if (Math.pow(Distance.dist(ac, p), 2) <= d * d) {
                        collisions.add(a);
                    }
                }

            } catch (KeySizeException e) {
                //Logger.getLogger("caver").log(Level.SEVERE, warning, e);
            }
            result.add(collisions);
        }

        return result;
    }

    private static float[] getValues(Tunnel tunnel, String methodName) {
        float[] vals = new float[tunnel.getTunnelSnapshots().size()];

        for (int i = 0; i < tunnel.getTunnelSnapshots().size(); i++) {
            TunnelSnapshot ts = tunnel.getTunnelSnapshotByIndex(i);
            try {
                Method m = ts.getClass().getMethod(methodName);
                vals[i] = (float) m.invoke(ts);
            } catch (Exception ex) {
                log.error(ex);
            }
        }

        return vals;
    }

    private static float standardDeviation(float[] a) {
        float sum = 0;
        int count = 0;
        float average = average(a);
        for (double d : a) {
            sum += (d - average) * (d - average);
            count++;
        }
        return (float) Math.sqrt(sum / count);
    }

    private static float average(float[] a) {
        float sum = 0;
        int count = 0;
        for (float d : a) {
            sum += d;
            count++;
        }
        return sum / count;
    }

    private static float max(float[] a) {
        float max = -Float.MAX_VALUE;
        for (float d : a) {
            max = Math.max(d, max);
        }
        return max;
    }

    private static float min(float[] a) {
        float min = Float.MAX_VALUE;
        for (float d : a) {
            min = Math.min(d, min);
        }
        return min;
    }
    
}
