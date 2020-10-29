package cz.caver.renderer.util.levelsetsurf;

import com.caversoft.structure.algorithm.AtomSearchGrid;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.controller.algorithm.lsms.CubeBoundingBoxCalculator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

public class DetailedTunnelIDAnalyzer extends TunnelIDAnalyzer {

    public static final float DIST_RANGE = 7f;

    private Vector3f getCenter(Vector4f sphere) {
        return new Vector3f(sphere.x, sphere.y, sphere.z);
    }

//        @Override
//        public List<Vector4f> getSphereList(RenderableTunnel id) {
//            List<Vector4f> channelSpheres = super.getSphereList(id);
//            if (channelSpheres == null || channelSpheres.isEmpty()) {
//                return null;
//            }
//
//            // ak na seba niektore 2 gule nedociahnu, prida sa medzi ne tretia
//            List<Vector4f> newSpheres = new ArrayList<Vector4f>();
//            for (int i = 0; i < channelSpheres.size()-1; i++) {
//                Vector4f curr = channelSpheres.get(i);
//                Vector4f next = channelSpheres.get(i+1);
//
//                Vector3f centerVec = getCenter(next);
//                centerVec.sub(getCenter(curr));
//                float dist = centerVec.length();
//                if (dist > curr.w + next.w) {
//                    centerVec.normalize();
//                    float newR = (dist-next.w-curr.w)/2;
//                    centerVec.scale(curr.w + newR);
//                    Vector4f newSphere = new Vector4f(curr);
//                    newSphere.x += centerVec.x;
//                    newSphere.y += centerVec.y;
//                    newSphere.z += centerVec.z;
//                    newSphere.w = newR;
//                    newSpheres.add(newSphere);
//                }
//            }
//            channelSpheres.addAll(newSpheres);
//            return channelSpheres;
//        }
    
    @Override
    public List<Vector4f> getMaskSphereList(Tunnel id) {
        int snapshot = getStructure(id).getNearestSnaphotId();
        return getMaskSphereList(id, snapshot);
    }
    
    /**
     * Gets spheres for atoms delimiting specified tunnel. The method allows to
     * specify a snapshot.
     * TODO move to standalone class
     * 
     * @param id
     * @param snapshot
     * @return 
     */
    public List<Vector4f> getMaskSphereList(Tunnel id, int snapshot) {
        List<Vector4f> channelSpheres = getSphereList(id, snapshot);
        if (channelSpheres == null) {
            return null;
        }
        return getMaskSpheres(channelSpheres, snapshot, DIST_RANGE, id.getTunnelResult());
    }

    @Override
    public float getProbeSize(Tunnel id) {
        int frame = getStructure(id).getNearestSnaphotId();
        TunnelSnapshot sn = id.getTunnelsInSnapshot(frame).get(0);
        return sn.getBottleneckRadius() / 2;
    }

    private List<Vector4f> getMaskSpheres(List<Vector4f> channelSpheres, int snapshot, float distTreshold, TunnelResult tr) {
        //System.out.println("DIST treshold: " + distTreshold);
        if (channelSpheres.size() > 0) {
            CubeBoundingBoxCalculator bb = new CubeBoundingBoxCalculator(channelSpheres, distTreshold);
            AtomSearchGrid atomHashGrid = new AtomSearchGrid(TunnelController.getIncludedAtoms(tr), bb.getMinXYZ(), bb.getMaxXYZ());
            Map<Atom, Vector3f> neighbAtoms = new HashMap<>();

            // vyberu sa okolite atomy k channelu, na vypocet vonkajsieho povrchu
            for (Vector4f sphere : channelSpheres) {
                Vector3f sphereCenter = getCenter(sphere);
                //System.out.println("    sphr radius: " + sphere.w);
                int[] coords = atomHashGrid.getLocalCoords(sphereCenter);
                int x = coords[0];
                int y = coords[1];
                int z = coords[2];
                float range = distTreshold + sphere.w;
                int steps = 1 + (int) (range / atomHashGrid.getCellSize());
                for (int i = -steps; i <= steps; i++) {
                    for (int j = -steps; j <= steps; j++) {
                        for (int k = -steps; k <= steps; k++) {
                            List<Atom> cellContent = atomHashGrid.getCellContent(x + i, y + j, z + k);
                            if (cellContent == null) {
                                continue;
                            }
                            for (Atom atom : cellContent) {
                                Vector3f dist = new Vector3f(sphereCenter);
                                Vector3f ap = atom.getPosition(snapshot);
                                dist.sub(ap);
                                if (dist.length() < range) {
                                    neighbAtoms.put(atom, ap);
                                }
                            }
                        }
                    }
                }
            }

            if (neighbAtoms.isEmpty()) {
                return getMaskSpheres(channelSpheres, snapshot, distTreshold * 2, tr);
            }

            List<Vector4f> spheres = new ArrayList<>();
            for (Map.Entry<Atom, Vector3f> atomPos : neighbAtoms.entrySet()) {
                Atom atom = atomPos.getKey();
                if (!atom.isHydrogen() && !atom.isHetero() && !atom.getResidue().isSolvent()) {
                    Vector4f sphere = new Vector4f();
                    Vector3f pos = atomPos.getValue();
                    sphere.x = pos.x;
                    sphere.y = pos.y;
                    sphere.z = pos.z;
                    sphere.w = Chemistry.getElementVDWRadius(atom);
                    spheres.add(sphere);
                }
            }

//            System.out.println("SPHERES: " + spheres.size());
            return spheres;
        } else {
            return channelSpheres;
        }
    }
    
}
