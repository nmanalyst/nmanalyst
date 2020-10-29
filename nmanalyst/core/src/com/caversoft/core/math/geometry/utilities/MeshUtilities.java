package com.caversoft.core.math.geometry.utilities;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Library class containing useful fuctions to process meshes.
 */
public final class MeshUtilities {

    /**
     * Fills the face neighbourhood info for all faces in the mesh.
     *
     * @param fId index of face to be processed
     */
    public static void fillNeighbours(Mesh mesh) {
        for (int fId = 0; fId < mesh.getFaces().size(); fId++) {
            Face f = mesh.getFaces().get(fId);
            f.neighbours = new int[3];
            f.neighbours[0] = -1;
            f.neighbours[1] = -1;
            f.neighbours[2] = -1;
            for (int i = 0; i < fId; ++i) {
                Face prev = mesh.getFaces().get(i);
                if (f.firstEdge().isSame(prev.firstEdge()) && prev.neighbours[0] == -1) {
                    f.neighbours[0] = i;
                    prev.neighbours[0] = fId;
                }
                if (f.firstEdge().isSame(prev.secondEdge()) && prev.neighbours[1] == -1) {
                    f.neighbours[0] = i;
                    prev.neighbours[1] = fId;
                }
                if (f.firstEdge().isSame(prev.thirdEdge()) && prev.neighbours[2] == -1) {
                    f.neighbours[0] = i;
                    prev.neighbours[2] = fId;
                }
                if (f.secondEdge().isSame(prev.firstEdge()) && prev.neighbours[0] == -1) {
                    f.neighbours[1] = i;
                    prev.neighbours[0] = fId;
                }
                if (f.secondEdge().isSame(prev.secondEdge()) && prev.neighbours[1] == -1) {
                    f.neighbours[1] = i;
                    prev.neighbours[1] = fId;
                }
                if (f.secondEdge().isSame(prev.thirdEdge()) && prev.neighbours[2] == -1) {
                    f.neighbours[1] = i;
                    prev.neighbours[2] = fId;
                }
                if (f.thirdEdge().isSame(prev.firstEdge()) && prev.neighbours[0] == -1) {
                    f.neighbours[2] = i;
                    prev.neighbours[0] = fId;
                }
                if (f.thirdEdge().isSame(prev.secondEdge()) && prev.neighbours[1] == -1) {
                    f.neighbours[2] = i;
                    prev.neighbours[1] = fId;
                }
                if (f.thirdEdge().isSame(prev.thirdEdge()) && prev.neighbours[2] == -1) {
                    f.neighbours[2] = i;
                    prev.neighbours[2] = fId;
                }
            }
        }
    }

    /**
     * Joins vertices of given mesh which are (almost) equal. Distance tolerance
     * is determined by EPSILON constant in Vertex class.
     *
     * @param in given mesh
     * @return optimized mesh
     */
    public static Mesh optimize(Mesh in) {
        Mesh ret = new Mesh();

        for (Face f : in.getFaces()) {
            int firstIndex = 0;
            boolean foundFst = false;
            int secondIndex = 0;
            boolean foundSec = false;
            int thirdIndex = 0;
            boolean foundTrd = false;

            Vertex fst = in.getVertices().get(f.vertices[0]);
            Vertex sec = in.getVertices().get(f.vertices[1]);
            Vertex trd = in.getVertices().get(f.vertices[2]);

            int bound = ret.getVertices().size();
            for (int i = 0; i < bound; ++i) {
                Vertex v = ret.getVertices().get(i);
                if (!foundFst && v.isSame(fst)) {
                    foundFst = true;
                    firstIndex = i;
                }
                if (!foundSec && v.isSame(sec)) {
                    foundSec = true;
                    secondIndex = i;
                }
                if (!foundTrd && v.isSame(trd)) {
                    foundTrd = true;
                    thirdIndex = i;
                }
            }

            if (!foundFst) {
                firstIndex = ret.getVertices().size();
                ret.addVertex(fst);
            }
            if (!foundSec) {
                secondIndex = ret.getVertices().size();
                ret.addVertex(sec);
            }
            if (!foundTrd) {
                thirdIndex = ret.getVertices().size();
                ret.addVertex(trd);
            }

            ret.addFace(new Face(firstIndex, secondIndex, thirdIndex));
        }
        return ret;
    }

//    /**
//     * Removes polygons with zero width.
//     *
//     * @param in
//     * @return
//     */
//    public static Mesh removeZeroWidthPolygons(Mesh in) {
//        return removeThinPolygons(in, 0);
//    }
//    public static Mesh removeThinPolygons(Mesh in, float treshold) {
//        int[] vertexMap = new int[in.getVertices().size()];
//        Arrays.fill(vertexMap, -1);
//        
//        Mesh out = new Mesh();
//        for (Face f : in.getFaces()) {
//            boolean isThin = false;
//            for (int i = 0; i < 3; i++) {
//                int vId = f.vertices[i];
//                Vertex v1 = in.getVertices().get(vId);
//                for (int j = 0; j < 3; j++) {
//                    int otherId = f.vertices[j];
//                    if (j == i || vertexMap[otherId] < 0) {
//                        continue;
//                    }
//                    boolean remove;
//                    Vertex v2 = in.getVertices().get(otherId);
//                    if (treshold == 0) {
//                        remove = v1.isSameEx(v2);
//                    } else {
//                        remove = v1.dist(v2) <= treshold;
//                    }
//                    if (remove) {
//                        vertexMap[vId] = vertexMap[otherId];
//                        isThin = true;
//                        break;
//                    }
//                }
//                if (vertexMap[vId] < 0) {
//                    vertexMap[vId] = out.getVertices().size();
//                    out.addVertex(v1);
//                }
//            }
//            if (isThin) {
//                continue;
//            }
//            out.addFace(f);
//        }
//        for (Face f : out.getFaces()) {
//            for (int i = 0; i < 3; i++) {
//                f.vertices[i] = vertexMap[f.vertices[i]];
//            }
//        }
//        return out;
//    }
    public static void generateNormals(Mesh mesh) {
        Vector3f tmp1 = new Vector3f();
        Vector3f tmp2 = new Vector3f();
        Vector3f norm = new Vector3f();

        int fsize = mesh.getFaces().size();
        for (Face f : mesh.getFaces()) {
            tmp1.sub(mesh.getVertices().get(f.vertices[0]).getPosition(), mesh.getVertices().get(f.vertices[1]).getPosition());
            tmp2.sub(mesh.getVertices().get(f.vertices[0]).getPosition(), mesh.getVertices().get(f.vertices[2]).getPosition());
            if (tmp1.length() == 0 || tmp2.length() == 0) {
                continue;
            }
            norm.cross(tmp1, tmp2);
            norm.normalize();

            mesh.getVertices().get(f.vertices[0]).nx += norm.x;
            mesh.getVertices().get(f.vertices[1]).nx += norm.x;
            mesh.getVertices().get(f.vertices[2]).nx += norm.x;

            mesh.getVertices().get(f.vertices[0]).ny += norm.y;
            mesh.getVertices().get(f.vertices[1]).ny += norm.y;
            mesh.getVertices().get(f.vertices[2]).ny += norm.y;

            mesh.getVertices().get(f.vertices[0]).nz += norm.z;
            mesh.getVertices().get(f.vertices[1]).nz += norm.z;
            mesh.getVertices().get(f.vertices[2]).nz += norm.z;
        }
        for (Vertex vert : mesh.getVertices()) {
            norm.x = vert.nx;
            norm.y = vert.ny;
            norm.z = vert.nz;

            norm.normalize();

            vert.nx = norm.x;
            vert.ny = norm.y;
            vert.nz = norm.z;

            vert.normalsDefined = true;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static Mesh simplify(Mesh mesh, float tolerance) {
        // najdi bounding box
        Vector3f min = new Vector3f(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE);
        Vector3f max = new Vector3f(Float.MIN_VALUE, Float.MIN_VALUE, Float.MIN_VALUE);
        for (Vertex v : mesh.getVertices()) {
            if (v.x < min.x) {
                min.x = v.x;
            }
            if (v.y < min.y) {
                min.y = v.y;
            }
            if (v.z < min.z) {
                min.z = v.z;
            }
            if (v.x > max.x) {
                max.x = v.x;
            }
            if (v.y > max.y) {
                max.y = v.y;
            }
            if (v.z > max.z) {
                max.z = v.z;
            }
        }

        // vytvor mriezku
        int xSize = (int) (max.x / tolerance) - (int) (min.x / tolerance) + 1;
        int ySize = (int) (max.y / tolerance) - (int) (min.y / tolerance) + 1;
        int zSize = (int) (max.z / tolerance) - (int) (min.z / tolerance) + 1;
        List<Integer>[][][] grid = new List[xSize][ySize][zSize];

        // roztried vrcholy do mriezky
        for (int i = 0; i < mesh.getVertices().size(); i++) {
            Vertex v = mesh.getVertices().get(i);
            int x = (int) (v.x / tolerance) - (int) (min.x / tolerance);
            int y = (int) (v.y / tolerance) - (int) (min.y / tolerance);
            int z = (int) (v.z / tolerance) - (int) (min.z / tolerance);
            if (grid[x][y][z] == null) {
                grid[x][y][z] = new ArrayList<>();
            }
            grid[x][y][z].add(i);
        }

        Mesh result = new Mesh();
        int[] vertexMap = new int[mesh.getVertices().size()];

        // zluc vrcholy v bunkach a nastav mapu
        for (int x = 0; x < xSize; x++) {
            for (int y = 0; y < ySize; y++) {
                for (int z = 0; z < zSize; z++) {
                    final List<Integer> cell = grid[x][y][z];
                    if (cell == null) {
                        continue;
                    }
                    Vector3f pos = new Vector3f();
                    int i = result.getVertices().size();
                    for (Integer vi : cell) {
                        vertexMap[vi] = i;
                        pos.add(mesh.getVertices().get(vi).getPosition());
                    }
                    pos.scale(1 / (float) cell.size());
                    Vertex v = mesh.getVertices().get(cell.get(0)).clone();
                    v.setPosition(pos);
                    result.addVertex(v);
                }
            }
        }

        // pretried a premapuj trojuholniky a vyhod tie degenerovane
        for (Face f : mesh.getFaces()) {
            Face fNew = new Face(0, 0, 0);
            for (int i = 0; i < 3; i++) {
                fNew.vertices[i] = vertexMap[f.vertices[i]];
            }
            if (fNew.vertices[0] == fNew.vertices[1]
                    || fNew.vertices[1] == fNew.vertices[2]
                    || fNew.vertices[2] == fNew.vertices[0]) {
                continue;
            }
            result.addFace(fNew);
        }
        return result;
    }
}
