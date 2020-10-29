package com.caversoft.caverapi.caver3.api;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.caver2.math.Distance;
import cz.caver.caver2.math.VectorMath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class TunnelMerger {

    /**
     * Merge two tunnels
     *
     * @param tunnelId
     * @param t1
     * @param t2
     * @return
     */
//    public static Tunnel merge(Tunnel t1, Tunnel t2) {
//
//        int tunnelId = t1.getTunnelResult().getTunnelCount();
//
//        Tunnel mergedTunnel = new Tunnel(t1.getTunnelResult().getTunnelCount(), Arrays.asList(t1.getId(), t2.getId()));
//
//        mergedTunnel.setTunnelResult(t1.getTunnelResult());
//        mergedTunnel.setName(t1.getName() + "+" + t2.getName());
//        mergedTunnel.setColor(ColorHelper.average(t1.getColor(), t2.getColor()));
//
//        for (int snap = 0; snap < t1.getStructure().getSnapshotCount(); snap++) {
//            TunnelSnapshot tns = new TunnelSnapshot(snap);
//
//            // from start to end
//            TunnelSnapshot t1s = t1.getTunnelSnapshotById(snap);
//
//            if (t1s != null) {
//                for (int i = 0; i < t1s.getSphereCount(); i++) {
//                    tns.addSphere(t1s.getSphere(i));
//                }
//            }
//
//            // from end to start
//            TunnelSnapshot t2s = t2.getTunnelSnapshotById(snap);
//
//            if (t2s != null) {
//                for (int i = t2s.getSphereCount() - 1; i >= 0; i--) {
//                    tns.addSphere(t2s.getSphere(i));
//                }
//            }
//
//            mergedTunnel.addTunnelSnapshot(tns);
//        }
//
//        if(!mergedTunnel.getTunnelSnapshots().isEmpty()) {
//            t1.getTunnelResult().addTunnel(mergedTunnel);
//        }
//
//        return mergedTunnel;
//    }
    public static Tunnel merge(Tunnel t1, Tunnel t2) {
        return merge(t1, t2, 2f, 0.5f);
    }

    private static int getGreatestTunnelId(TunnelResult result) {
        int greatest = 0;

        for (Tunnel t : result.getTunnels()) {
            greatest = Math.max(greatest, t.getId());
        }

        return greatest;
    }

    public static Tunnel merge(Tunnel t1, Tunnel t2, float weldDistance, float samplingStep) {

        Tunnel mergedTunnel = new Tunnel(getGreatestTunnelId(t1.getTunnelResult()) + 1, Arrays.asList(t1.getPriority(), t2.getPriority()));

        mergedTunnel.setName(t1.getName() + "+" + t2.getName());
        // FIXME use color controller and color profile
//        mergedTunnel.setColor(Color.average(t1.getColor(), t2.getColor()));
        mergedTunnel.setPriority(mergedTunnel.getId());

        for (int snap = 0; snap < t1.getStructure().getSnapshotCount(); snap++) {
            // from start to end
            TunnelSnapshot t1s = t1.getTunnelSnapshotById(snap);

            // from end to start
            TunnelSnapshot t2s = t2.getTunnelSnapshotById(snap);

            List<Integer> indices = new ArrayList<>();
          //  if (tunnelsOverlap(t1s, t2s, indices)) {
                // IS IT EVEN POSSIBLE?
//                int sOutIndex = indices.get(0);
//                int eOutIndex = indices.get(1);
//                indices.clear();
//
//                TunnelSnapshot sTsn = new TunnelSnapshot(snap);
//
//                for (int s = t1s.getSphereCount() - 1; s >= sOutIndex; s--) {
//                    sTsn.addSphere(t1s.getSphere(s));
//                }
//
//                List<Vector4f> spheresInConnection = interpolate(t1s.getSphere(sOutIndex), t2s.getSphere(eOutIndex), samplingStep);
//                for (Vector4f sphere : spheresInConnection) {
//                    sTsn.addSphere(sphere);
//                }
//
//                for (int s = eOutIndex; s < t2s.getSphereCount() - 1; s++) {
//                    sTsn.addSphere(t2s.getSphere(s));
//                }
//
//                mergedTunnel.addTunnelSnapshot(sTsn);
//                break;
           // } else {
                float distance = Distance.dist(t1s.getSphere(0), t2s.getSphere(0));

                if (distance < weldDistance) {

                    TunnelSnapshot sTsn = new TunnelSnapshot(mergedTunnel.getId(), snap);
                    
                    
                    for (int s = t1s.getSphereCount() - 1; s >= 0; s--) {
                        sTsn.addSphere(t1s.getSphere(s));
                    }

//                    List<Vector4f> spheresInConnection = interpolate(t1s.getSphere(0), t2s.getSphere(0), samplingStep);
//                    for (Vector4f sphere : spheresInConnection) {
//                        sTsn.addSphere(sphere);
//                    }

                    for (int s = t2s.getSphereCount() - 2; s >= 0; s--) {
                        sTsn.addSphere(t2s.getSphere(s));
                    }

                    mergedTunnel.addTunnelSnapshot(sTsn);


                }
          // }
        }

        if (!mergedTunnel.getTunnelSnapshots().isEmpty()) {
            t1.getTunnelResult().addTunnel(mergedTunnel);
            mergedTunnel.setTunnelResult(t1.getTunnelResult());
        }

        return mergedTunnel;
    }

    public static Tunnel moreSitesMergeTunnels(Structure structure, Tunnel t1, Tunnel t2, float weldDistance, float samplingStep) {

        int id = Math.max(t1.getId(), t2.getId()) + 1;
        
        if(t1.getTunnelResult() != null) {
            id = t1.getTunnelsCount();
        }
        
        Tunnel mergedTunnel = new Tunnel(id); //, Arrays.asList(t1.getId(), t2.getId()));

        mergedTunnel.setName(t1.getName() + "+" + t2.getName());
        // FIXME use color controller and color profile
//        mergedTunnel.setColor(Color.average(t1.getColor(), t2.getColor()));

        int snapCount = 1;
        
        if(t1.getStructure() != null)
            snapCount = t1.getStructure().getSnapshotCount();
        
        for (int snap = 0; snap < snapCount; snap++) {            
            // from start to end
            TunnelSnapshot t1s = t1.getTunnelSnapshotByIndex(snap); // TODO: only best tunnels in snapshots

            // from end to start
            TunnelSnapshot t2s = t2.getTunnelSnapshotByIndex(snap);

            List<Integer> indices = new ArrayList<>();
            if (moreSitesTunnelsOverlap(t1s, t2s, indices)) {
                int sOutIndex = indices.get(0);
                int eOutIndex = indices.get(1);
                indices.clear();

                TunnelSnapshot sTsn = new TunnelSnapshot(snap + 1, t1s.getSnapshotId() - 1);
                sTsn.setName(structure.getSourceFileName(snap));
                
                for (int s = 0; s < sOutIndex - 1; s++) {
                    sTsn.addSphere(t1s.getSphere(s));
                }

                List<Vector4f> spheresInConnection = interpolate(t1s.getSphere(sOutIndex), t2s.getSphere(eOutIndex), samplingStep);
                for (Vector4f sphere : spheresInConnection) {
                    sTsn.addSphere(sphere);
                }

                for (int s = eOutIndex; s >= 0; s--) {
                    sTsn.addSphere(t2s.getSphere(s));
                }

                mergedTunnel.addTunnelSnapshot(sTsn);
                break;
            } else {
                float distance = Distance.dist(t1s.getSphere(t1s.getSphereCount() - 1), t2s.getSphere(t2s.getSphereCount() - 1));

                if (distance < weldDistance) {

                    TunnelSnapshot sTsn = new TunnelSnapshot(snap);

                    for (int s = 0; s < t1s.getSphereCount() - 1; s++) {
                        sTsn.addSphere(t1s.getSphere(s));
                    }

                    List<Vector4f> spheresInConnection = interpolate(t1s.getSphere(t1s.getSphereCount() - 1), t2s.getSphere(t2s.getSphereCount() - 1), samplingStep);
                    for (Vector4f sphere : spheresInConnection) {
                        sTsn.addSphere(sphere);
                    }

                    for (int s = t2s.getSphereCount() - 2; s >= 0; s--) {
                        sTsn.addSphere(t2s.getSphere(s));
                    }

                    mergedTunnel.addTunnelSnapshot(sTsn);
                }
            }
        }

        if (!mergedTunnel.getTunnelSnapshots().isEmpty()) {
            //t1.getTunnelResult().addTunnel(mergedTunnel);
            mergedTunnel.setTunnelResult(t1.getTunnelResult());
        }

        return mergedTunnel;
    }

    private static boolean moreSitesTunnelsOverlap(TunnelSnapshot sTs, TunnelSnapshot eTs, List<Integer> indices) {
        if(sTs == null || eTs == null) {
            return false;
        }
        
        for (int s = sTs.getSphereCount() / 2; s < sTs.getSphereCount(); s++) {
            Vector4f sSphere = sTs.getSphere(s);

            for (int e = eTs.getSphereCount() / 2; e < eTs.getSphereCount(); e++) {
                Vector4f eSphere = eTs.getSphere(e);

                float distance = Distance.dist(sSphere, eSphere);

                if (distance < (sSphere.w + eSphere.w)) {
                    indices.add(s);
                    indices.add(e);
                    return true;
                }
            }
        }

        return false;
    }

    /**
     *
     * @return
     */
    private static List<Vector4f> interpolate(Vector4f start, Vector4f end, float samplingStep) {
        float distance = Distance.dist(start, end);
        Vector3f norm = VectorMath.minus(VectorMath.toVector3f(end), VectorMath.toVector3f(start));
        norm.normalize();

        List<Vector4f> spheres = new ArrayList<>();

        int steps = (int) (distance / samplingStep);

        spheres.add(start);
        for (int i = 1; i < steps; i++) {
            Vector4f additionalSphere = new Vector4f(start.x + samplingStep * i * norm.x,
                    start.y + samplingStep * i * norm.y,
                    start.z + samplingStep * i * norm.z,
                    start.w + ((end.w - start.w) / steps) * i);
            spheres.add(additionalSphere);
        }
        spheres.add(end);

        return spheres;
    }
}
