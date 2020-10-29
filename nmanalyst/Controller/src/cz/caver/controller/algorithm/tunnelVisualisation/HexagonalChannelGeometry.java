package cz.caver.controller.algorithm.tunnelVisualisation;

import cz.caver.controller.algorithm.loopsubdivision.AtomColoredVertex;
import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.structure.primary.Atom;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 * @author Matúš
 */
public class HexagonalChannelGeometry extends AbstractTunnelGeometry {

    private HexagonalChannelGeometry(int gateCount) {
        super(6, gateCount);
    }

    public HexagonalChannelGeometry(List<Gate> gates, Structure structure, int frame) {
        this(gates.size());
        List<Atom> atoms = structure.getAtoms();
        // inicializacia - pociatocne body v kazdej ceste
        for (int i = 0; i < 3; i++) {
            paths.set(i * 2, new ArrayList<PathVertex>());
            paths.set(i * 2 + 1, new ArrayList<PathVertex>());
            int iPrev = (i + 2) % 3;
            int iNext = (i + 1) % 3;
            Atom aCenter = structure.getAtomBySerialNumber(gates.get(0).getVertex(i)); // atoms.get(gates.get(0).getVertex(i));
            Atom aPrev = structure.getAtomBySerialNumber(gates.get(0).getVertex(iPrev)); //atoms.get(gates.get(0).getVertex(iPrev));
            Atom aNext = structure.getAtomBySerialNumber(gates.get(0).getVertex(iNext)); //atoms.get(gates.get(0).getVertex(iNext));
            PathVertex vPrev = new HexPathVertex(aCenter, aPrev, aNext, frame);
            PathVertex vNext = new HexPathVertex(aCenter, aNext, aPrev, frame);
            paths.get(i * 2).add(vPrev);
            paths.get(i * 2 + 1).add(vNext);
            vPrev.setLastGateway(0);
            vNext.setLastGateway(0);
            vPrev.setFirstGateway(0);
            vNext.setFirstGateway(0);
        }
        fillCenters();
        // hladanie dalsich bodov (podla unikatneho atomu)
        for (int i = 1; i < gates.size(); i++) {
            Gate g = gates.get(i);
            boolean uniquePath[] = {true, true, true};
            boolean uniqueVert[] = {true, true, true};
            for (int pathId = 0; pathId < 3; pathId++) {
                Atom checkedAtom = getLastVert(pathId * 2).getAtom();
                for (int vertId = 0; vertId < 3; vertId++) {
                    if (checkedAtom == structure.getAtomBySerialNumber(g.getVertex(vertId))) { //atoms.get(g.getVertex(vertId))) {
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
            //        A <- unikatny atom (uPathID a uVertID)
            //       / \
            //    2 o   o 3
            //     /     \      1-4 sa zmenia
            //  1 o       o 4   5-6 ostanu nezmenene
            //   /         \
            //  A---o---o---A
            //prev  6   5   next

            Atom aUniq = structure.getAtomBySerialNumber(g.getVertex(uVertID)); //atoms.get(g.getVertex(uVertID));
            Atom aPrev = getLastVert((2 * uPathID + 4) % 6).getAtom();
            Atom aNext = getLastVert((2 * uPathID + 2) % 6).getAtom();
            paths.get((2 * uPathID + 5) % 6).add(new HexPathVertex(aPrev, aUniq, aNext, frame)); // 1
            paths.get( 2 * uPathID).add(new HexPathVertex(aUniq, aPrev, aNext, frame)); // 2
            paths.get( 2 * uPathID + 1).add(new HexPathVertex(aUniq, aNext, aPrev, frame)); // 3
            paths.get((2 * uPathID + 2) % 6).add(new HexPathVertex(aNext, aUniq, aPrev, frame)); // 4
            for (int j = 0; j < 6; j++) {
                PathVertex v = getLastVert(j);
                v.setLastGateway(i);
                if (j != (2 * uPathID + 3) % 6 && j != (2 * uPathID + 4) % 6) {
                    v.setFirstGateway(i);
                }
            }
            fillCenters();
        }
    }

    public static AbstractTunnelGeometry interpolate(List<Gate> gates1, List<Gate> gates2, Structure structure, int keyframe) {
        HexagonalChannelGeometry key1 = new HexagonalChannelGeometry(gates1, structure, keyframe);
        HexagonalChannelGeometry key2 = new HexagonalChannelGeometry(gates2, structure, keyframe + 1);
        HexagonalChannelGeometry result = new HexagonalChannelGeometry(0);
        AbstractTunnelGeometry.linearInterpolate(key1, key2, gates1, gates2, result);
        return result;
    }

    private int getEndIndex(int pathId, Mesh mesh) {
        if (pathId == 0) {
            return mesh.getVertices().size() - 3;
        }
        return shifts[pathId] - 1;
    }

    @Override
    protected void addCaps(Mesh mesh) {
        Vector3f centerStart = new Vector3f();
        Vector3f centerEnd = new Vector3f();
        for (int i = 0; i < 6; i++) {
            centerStart.add(mesh.getVertices().get(shifts[i]).getPosition());
            centerEnd.add(mesh.getVertices().get(getEndIndex(i, mesh)).getPosition());
        }
        centerStart.scale(1 / 6f);
        centerEnd.scale(1 / 6f);
        int startIndex = mesh.getVertices().size();
        int endIndex = startIndex + 1;

        AtomColoredVertex vStart = new AtomColoredVertex(centerStart);
        AtomColoredVertex vEnd = new AtomColoredVertex(centerEnd);
        for (int i = 0; i < 2; i++) {
            vStart.addAtom(paths.get(2 * i).get(0).getAtom());
            vEnd.addAtom(getLastVert(2 * i).getAtom());
        }
        mesh.addVertex(vStart);
        mesh.addVertex(vEnd);
        for (int i = 0; i < 6; i++) {
            mesh.addFace(new Face(shifts[(i + 1) % 6], shifts[i], startIndex));
            mesh.addFace(new Face(getEndIndex(i, mesh), getEndIndex((i + 1) % 6, mesh), endIndex));
        }
    }
}
