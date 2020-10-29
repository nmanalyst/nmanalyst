package cz.caver.controller.algorithm.tunnelVisualisation;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.structure.primary.Atom;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Matúš
 */
public class TriangularChannelGeometry extends AbstractTunnelGeometry {

    private TriangularChannelGeometry(int gateCount) {
        super(3, gateCount);
    }

    public TriangularChannelGeometry(List<Gate> gates, Structure structure, int frame) {
        this(gates.size());
        // inicializacia - pociatocne body v kazdej ceste
        for (int i = 0; i < 3; i++) {
            paths.set(i, new ArrayList<PathVertex>());
            PathVertex v = new PathVertex(structure.getAtomBySerialNumber(gates.get(0).getVertex(i)), frame);
            paths.get(i).add(v);
            v.setLastGateway(0);
            v.setFirstGateway(0);
        }
        fillCenters();
        // hladanie dalsich bodov (podla unikatneho atomu)
        for (int i = 1; i < gates.size(); i++) {
            Gate g = gates.get(i);
            boolean uniquePath[] = {true, true, true};
            boolean uniqueVert[] = {true, true, true};
            for (int pathId = 0; pathId < 3; pathId++) {
                Atom checkedAtom = getLastVert(pathId).getAtom();
                for (int vertId = 0; vertId < 3; vertId++) {
                    if (checkedAtom == structure.getAtomBySerialNumber(g.getVertex(vertId))) {
                        uniquePath[pathId] = false;
                        uniqueVert[vertId] = false;
                        break;
                    }
                }
            }
            int uPathID = -1;
            int uVertID = -1;
            for (int j = 0; j < 3; j++) {
                if (uniquePath[j]) {
                    uPathID = j;
                }
                if (uniqueVert[j]) {
                    uVertID = j;
                }
            }
            PathVertex newVert = new PathVertex(structure.getAtomBySerialNumber(g.getVertex(uVertID)), frame);
            newVert.setFirstGateway(i);
            paths.get(uPathID).add(newVert);
            for (int j = 0; j < 3; j++) {
                getLastVert(j).setLastGateway(i);
            }
            fillCenters();
        }
    }

    public static AbstractTunnelGeometry linearInterpolate(List<Gate> gates1, List<Gate> gates2, Structure structure, int keyframe) {
        int totalFrames = structure.getSnapshotCount();
        TriangularChannelGeometry key1 = new TriangularChannelGeometry(gates1, structure, keyframe);
        TriangularChannelGeometry key2 = new TriangularChannelGeometry(gates2, structure, (keyframe + 1) % totalFrames);
        TriangularChannelGeometry result = new TriangularChannelGeometry(0);
        AbstractTunnelGeometry.linearInterpolate(key1, key2, gates1, gates2, result);
        return result;
    }

    public static AbstractTunnelGeometry cubicInterpolate(List<Gate> gates[], Structure structure, int keyframe) {
        int totalFrames = structure.getSnapshotCount();
        TriangularChannelGeometry[] keys = new TriangularChannelGeometry[4];
        for (int i = 0; i < 4; i++) {
            keys[i] = new TriangularChannelGeometry(gates[i], structure, (keyframe + totalFrames - 1 + i) % totalFrames);
        }
        TriangularChannelGeometry result = new TriangularChannelGeometry(0);
        AbstractTunnelGeometry.cubicInterpolate(keys, gates, result);
        return result;
    }

    @Override
    protected void addCaps(Mesh mesh) {
        mesh.addFace(new Face(shifts[1], 0, shifts[2]));
        mesh.addFace(new Face(shifts[1] - 1, shifts[2] - 1, mesh.getVertices().size() - 1));
    }
}
