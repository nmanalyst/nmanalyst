package com.caversoft.caverapi.caver2.api;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.sites.Site;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.caver2.api.Caver2Gate;
import cz.caver.caver2.api.Caver2Params;
import cz.caver.caver2.api.Caver2Tunnel;
import cz.caver.caver2.api.Caver2TunnelResult;
import cz.caver.caver2.api.Caver2TunnelSnapshot;
import cz.caver.caver2.computation.StaticChannelComputation;
import cz.caver.caver2.computation.exceptions.StartingPointOutsideStructureException;
import cz.caver.caver2.math.Distance;
import cz.caver.caver2.math.VectorMath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Caver2 {

    public void compute(Structure structure, Site activeSite, Caver2Params params) {

        // initialize radii
        float[] radii = new float[structure.getAtomCount()];
        for (int i = 0; i < structure.getAtomCount(); i++) {
            Atom a = structure.getAtoms().get(i);

            radii[i] = a.getType().getVDWRadius();
        }

        StaticChannelComputation comp = new StaticChannelComputation();
        comp.setParams(params);

        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        TunnelResult tr = new TunnelResult(tunnelController.generateTunnelResultId(), activeSite, new HashSet<>(Arrays.asList("AA")));

        // main computation
        int counter = 0;
        for (int i = 0; i < structure.getSnapshotCount(); i++) {
            // set the active site in the current snapshot
            activeSite.calculatePosition(i);
            comp.setActiveSite(activeSite.getPosition());

            List<Vector3f> positions = structure.getSnapshot(i);

            comp.setPositions(positions.toArray(new Vector3f[0]));
            comp.setRadii(radii);

            try {
                Caver2TunnelResult result = comp.compute();

                for (int j = 0; j < result.getTunnels().size(); j++) {
                    Caver2Tunnel t = result.getTunnels().get(j);
                    Tunnel tunnel = new Tunnel();
                    // FIXME use color controller and color profile
//                    tunnel.setColor(Color.GREEN);
                    tunnel.setName("tunnel_" + i + "_" + (j + 1));
                    for (Caver2TunnelSnapshot c2ts : t.getTunnelSnapshots()) {
                        TunnelSnapshot ts = new TunnelSnapshot(counter++, i);

                        if (params.isTrimTunnels()) {
                            Vector3f structureCenter = structure.getAtomPositions().getCenter(i);
                            List<Vector4f> spheres = trimSpheres(structureCenter, c2ts.getSpheres(), params.getTrimTolerance());
                            for (int s = 0; s < spheres.size(); s++) {
                                Vector4f sphere = c2ts.getSpheres().get(s);
                                ts.addSphere(sphere);
                                ts.addGate(convertGate(c2ts.getGates().get(s)));
                            }                            
                        } else {
                            for (Vector4f s : c2ts.getSpheres()) {
                                ts.addSphere(s);
                            }
                            ts.setGates(convertGates(c2ts.getGates()));
                        }

                        tunnel.addTunnelSnapshot(ts);
                    }

                    tr.addTunnel(tunnel);
                }
            } catch (StartingPointOutsideStructureException ex) {
                Exceptions.printStackTrace(ex);
            }
        }

        tunnelController.addTunnelResult(structure, tr, null);
    }

    private List<Vector4f> trimSpheres(Vector3f structureCenter, List<Vector4f> spheres, float trimTolerance) {
        List<Vector4f> trimmed = new ArrayList<>();

        float lastDist = 0;
        for (int i = 0; i < spheres.size(); i++) {
            Vector4f pos = spheres.get(i);
            float dist = Distance.dist(pos, structureCenter);

            if ((dist + trimTolerance) < lastDist) {
                break;
            }

            lastDist = dist;
            trimmed.add(pos);
        }

        return trimmed;
    }

    private Gate convertGate(Caver2Gate g) {
        return new Gate(g.getVertices());
    }

    private List<Gate> convertGates(List<Caver2Gate> gates) {
        List<Gate> result = new ArrayList<>();

        for (Caver2Gate g : gates) {
            result.add(convertGate(g));
        }

        return result;
    }
}
