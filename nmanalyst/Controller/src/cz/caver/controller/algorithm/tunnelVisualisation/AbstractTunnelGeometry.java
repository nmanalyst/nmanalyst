package cz.caver.controller.algorithm.tunnelVisualisation;

import cz.caver.controller.algorithm.loopsubdivision.AtomColoredVertex;
import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.structure.primary.Atom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 * @author Matúš
 */
public abstract class AbstractTunnelGeometry {

    private final int PATH_COUNT;
    private int gateCount;
    protected int[] shifts;
    protected List<List<PathVertex>> paths;
    private boolean dynamic = false;

    PathVertex getLastVert(int pathId) {
        List<PathVertex> path = paths.get(pathId);
        return path.get(path.size() - 1);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    protected AbstractTunnelGeometry(int pathCount, int gateCount) {
        PATH_COUNT = pathCount;
        this.gateCount = gateCount;
        paths = new ArrayList<>(PATH_COUNT);
        shifts = new int[PATH_COUNT];
    }

    protected void fillCenters() {
        Vector3f center = new Vector3f();
        for (int i = 0; i < PATH_COUNT; i++) {
            PathVertex v = getLastVert(i);
            center.add(v.getPosition());
        }
        center.scale(1 / (float) PATH_COUNT);
        for (int i = 0; i < PATH_COUNT; i++) {
            PathVertex v = getLastVert(i);
            v.addCenter(center);
        }
    }

    // ====================== MESH GENERATION METHODS =========================
    public List<Vertex> getVertices(float t) {
        if (dynamic) {
            calculateInterpolatedPositions(t);
        }
        List<Vertex> vertices = new ArrayList<Vertex>();
        for (int i = 0; i < PATH_COUNT; i++) {
            shifts[i] = vertices.size();
            for (int j = 0; j < paths.get(i).size(); j++) {
                PathVertex v = paths.get(i).get(j);
                if (v.isInterpolated()) {
                    Atom a1 = v.getAtom();
                    Atom a2 = v.getAtom2();
                    vertices.add(new AtomColoredVertex(v.getInterpolatedPosition(), a1, a2, t));
                } else {
                    vertices.add(new AtomColoredVertex(v.getPosition(), v.getAtom()));
                }
            }
        }
        return vertices;
    }

    public Mesh toLineMesh(float t) {
        Mesh mesh = new Mesh(true);
        mesh.setVertices(getVertices(t));
        for (int i = 0; i < PATH_COUNT; i++) {
            for (int j = 0; j < paths.get(i).size() - 1; j++) {
                mesh.addFace(new Face(j + shifts[i], j + shifts[i] + 1, 0));
            }
        }
        return mesh;
    }

    protected abstract void addCaps(Mesh mesh);

    public Mesh toTriangleMesh(float t) {
        Mesh mesh = new Mesh();
        mesh.setVertices(getVertices(t));
        // zaciatok a koniec
        addCaps(mesh);
        // boky
        for (int n1 = 0; n1 < PATH_COUNT; n1++) {
            int n2 = (n1 + 1) % PATH_COUNT;
            int i1 = 0;
            int i2 = 0;
            for (int g = 0; g < gateCount - 1; g++) {
                if (paths.get(n1).get(i1).getLastGateway() == g) {
                    Face f = new Face(shifts[n1] + i1, shifts[n2] + i2, shifts[n1] + i1 + 1);
                    i1++;

                    mesh.addFace(f);
                }
                if (paths.get(n2).get(i2).getLastGateway() == g) {
                    Face f = new Face(shifts[n1] + i1, shifts[n2] + i2, shifts[n2] + i2 + 1);
                    i2++;

                    mesh.addFace(f);
                }
            }
        }
        return mesh;
    }

    // =================== INTERPOLATION RELATED METHODS ======================
    private Vector3f pickCollapsePoint(float t, PathVertex pv) {
        if (t <= 0.4) {
            return new Vector3f(pv.getCenter());
        }
        if (t > 0.4 && t < 0.6) {
            return new Vector3f(pv.getInterpolatedCenter((t - 0.4f) * 5));
        }
        return new Vector3f(pv.getEndStateCenter());
    }

    private void calculateInterpolatedPositions(float t) {
        // collapse points
        Vector3f cpLow = new Vector3f();
        Vector3f cpHi = new Vector3f();
        float wLow = 0;
        float wHi = 0;
        
        // calculate collapse points
        for (int p = 0; p < PATH_COUNT; p++) {
            List<PathVertex> path = paths.get(p);
            // lower half
            for (int i = 0; i < path.size(); i++) {
                PathVertex pv = path.get(i);
                if (!pv.isLowerHalf()) {
                    break;
                }
                float tc = pv.getCollapseParam(t);
                //System.out.println(tc);
                if (tc < 0) {
                    continue;
                }
                Vector3f pt = pickCollapsePoint(t, pv);
                float w = 1 - tc + pv.getDistFromEdges() * 0.01f;
                pt.scale(w);
                wLow += w;
                cpLow.add(pt);
                if (tc == 0) {
                    break;
                }
            }

            // upper half
            for (int i = path.size() - 1; i > 0; i--) {
                PathVertex pv = path.get(i);
                if (pv.isLowerHalf()) {
                    break;
                }
                float tc = pv.getCollapseParam(t);
                if (tc < 0) {
                    continue;
                }
                if (tc == 1) {
                    continue;
                }
                Vector3f pt = pickCollapsePoint(t, pv);
                float w = 1 - tc + pv.getDistFromEdges() * 0.01f;
                pt.scale(w);
                wHi += w;
                cpHi.add(pt);
                if (tc == 0) {
                    break;
                }
            }
        }
        cpLow.scale(1 / wLow);
        cpHi.scale(1 / wHi);
//        System.out.println("CollapsePoint");
//        System.out.println(cpLow);
//        System.out.println(cpHi);

        int[] indices = new int[PATH_COUNT];
        for (int p = 0; p < PATH_COUNT; p++) {
            indices[p] = paths.get(p).size() - 1;
        }
        float prevAngle = 0;
        float prevPrevAngle = 0;
        float nextPrevAngle = 0;
//        System.out.println("--------------------------------" + t);

        for (int g = gateCount - 1; g >= 0; g--) {
            int shift = 0;

            float avgPrevAngle = 0;
            float avgPrevPrevAngle = 0;
            float avgNextPrevAngle = 0;
//            System.out.println("PA: " + prevAngle);
//            System.out.println("PPA: " + prevPrevAngle);
            for (int p = 0; p < PATH_COUNT; p++) {
                PathVertex v = paths.get(p).get(indices[p]);
                if (v.getLastGateway() == g) {
                    PathVertex prevVert, nextVert;
                    Vector3f normEst;
                    int j = indices[0];
                    do {
                        int jPrev = (j - 1 - shift < 0) ? 0 : (j - 1 - shift);
                        int jNext = j + shift + 1 >= paths.get(0).size() ? paths.get(0).size() - 1 : j + 1 + shift;
                        prevVert = paths.get(0).get(jPrev);
                        nextVert = paths.get(0).get(jNext);
                        normEst = new Vector3f(nextVert.getCenter());
                        normEst.sub(prevVert.getCenter());
                        shift++;
                        if(shift > 5000) {break;}
                    } while (normEst.length() == 0);
                    v.calculateInterpolation(t, prevVert, nextVert, prevAngle, prevPrevAngle,
                            nextPrevAngle, v.isLowerHalf() ? cpLow : cpHi);
                }
                avgPrevAngle += v.getInterpolatedAngle();
                avgPrevPrevAngle += v.getPrevStateInterpolatedAngle();
                avgNextPrevAngle += v.getNextStateInterpolatedAngle();
                if (v.getFirstGateway() == g) {
                    indices[p]--;
                }
            }
            //System.out.println("AVG:" + Math.round(avgAngle*180/Math.PI));
            prevAngle = avgPrevAngle / (float) PATH_COUNT;
            prevPrevAngle = avgPrevPrevAngle / (float) PATH_COUNT;
            nextPrevAngle = avgNextPrevAngle / (float) PATH_COUNT;
        }
    }

    private static List<PathVertex> interpolatePaths(AbstractTunnelGeometry[] keys,
            int pathId, List<int[]> gateMap) {
        List<PathVertex> result = new ArrayList<PathVertex>();
        int n = keys.length;
        int[] indices = new int[n];
        Arrays.fill(indices, 0);
        int firstGateIndex = 0;
        for (int gmi = 0; gmi < gateMap.size(); gmi++) {
            PathVertex[] vertices = new PathVertex[n];
            boolean[] isLast = new boolean[n];
            boolean addVertex = false;
            for (int i = 0; i < n; i++) {
                vertices[i] = keys[i].paths.get(pathId).get(indices[i]);
                isLast[i] = vertices[i].getLastGateway() == gateMap.get(gmi)[i]
                        && (gmi == gateMap.size() - 1
                        || gateMap.get(gmi)[i] != gateMap.get(gmi + 1)[i]);
                if (isLast[i]) {
                    addVertex = true;
                }
            }
            if (addVertex) {
                PathVertex newVert;
                if (keys[0].PATH_COUNT == 6) {
                    if (n == 2) {
                        newVert = new HexPathVertex(vertices[0], vertices[1], gateMap.size());
                    } else {
                        // TODO: use all points
                        newVert = new HexPathVertex(vertices[1], vertices[2], gateMap.size());
                    }
                } else {
                    if (n == 2) {
                        newVert = new PathVertex(vertices[0], vertices[1], gateMap.size());
                    } else {
                        newVert = new PathVertex(vertices[0], vertices[1], vertices[2], vertices[3], gateMap.size());
                    }
                }
                newVert.setLastGateway(gmi);
                newVert.setFirstGateway(firstGateIndex);
                firstGateIndex = gmi + 1;
                result.add(newVert);
                for (int i = 0; i < n; i++) {
                    if (isLast[i]) {
                        indices[i]++;
                    }
                }
            }
        }
        return result;
    }

    private static void calculatePathMapping(AbstractTunnelGeometry key1,
            AbstractTunnelGeometry key2) {
        int[] pathMapping = new int[key1.PATH_COUNT];
        float minDist = Float.MAX_VALUE;
        for (int i = 0; i < key1.PATH_COUNT; i++) {
            Vector3f pos = new Vector3f(key1.getLastVert(0).getPosition());
            pos.sub(key2.getLastVert(i).getPosition());
            float dist = pos.length();
            if (dist < minDist) {
                pathMapping[0] = i;
                minDist = dist;
            }
        }
        int snd = key1.PATH_COUNT / 3;
        Vector3f v10 = new Vector3f(key1.getLastVert(0).getPosition());
        Vector3f v11 = new Vector3f(key1.getLastVert(snd).getPosition());
        Vector3f v20 = new Vector3f(key2.getLastVert(0).getPosition());
        Vector3f v21 = new Vector3f(key2.getLastVert(snd).getPosition());
        Vector3f center1 = new Vector3f();
        Vector3f center2 = new Vector3f();
        for (int i = 0; i < key1.PATH_COUNT; i++) {
            center1.add(key1.getLastVert(i).getPosition());
            center2.add(key2.getLastVert(i).getPosition());
        }
        center1.scale(1 / (float) key1.PATH_COUNT);
        center2.scale(1 / (float) key1.PATH_COUNT);
        v10.sub(center1);
        v11.sub(center1);
        v20.sub(center2);
        v21.sub(center2);
        Vector3f norm1 = new Vector3f();
        Vector3f norm2 = new Vector3f();
        norm1.cross(v10, v11);
        norm2.cross(v20, v21);
        boolean match = norm1.angle(norm2) < Math.PI / 2f;
        for (int i = 1; i < key1.PATH_COUNT; i++) {
            if (match) {
                pathMapping[i] = (pathMapping[0] + i) % key1.PATH_COUNT;
            } else {
                pathMapping[i] = (pathMapping[0] + key1.PATH_COUNT - i) % key1.PATH_COUNT;
            }
        }
        key2.remapPaths(pathMapping);
    }
    
    private void remapPaths(int[] pathMaping) {
        List<List<PathVertex>> newPaths = new ArrayList<>(PATH_COUNT);
        for (int i = 0; i < PATH_COUNT; i++) {
            newPaths.set(i, paths.get(pathMaping[i]));
        }
        paths = newPaths;
    }

    protected static void linearInterpolate(AbstractTunnelGeometry key1,
            AbstractTunnelGeometry key2, List<Gate> gates1, List<Gate> gates2,
            AbstractTunnelGeometry result) {

        result.dynamic = true;
        calculatePathMapping(key1, key2);
        List<int[]> gateMap = TunnelMapping.generateLinearMap(gates1, gates2);
        result.gateCount = gateMap.size();
        for (int p = 0; p < key1.PATH_COUNT; p++) {
            AbstractTunnelGeometry[] keys = {key1, key2};
            result.paths.set(p, interpolatePaths(keys, p, gateMap));
        }
    }

    protected static void cubicInterpolate(AbstractTunnelGeometry[] keys,
            List<Gate>[] gates, AbstractTunnelGeometry result) {

        result.dynamic = true;
        calculatePathMapping(keys[1], keys[0]);
        calculatePathMapping(keys[1], keys[2]);
        calculatePathMapping(keys[1], keys[3]);
        List<int[]> gateMap = TunnelMapping.generateCubicMap(gates);
        result.gateCount = gateMap.size();
        for (int p = 0; p < keys[0].PATH_COUNT; p++) {
            result.paths.set(p, interpolatePaths(keys, p, gateMap));
        }
    }
}
