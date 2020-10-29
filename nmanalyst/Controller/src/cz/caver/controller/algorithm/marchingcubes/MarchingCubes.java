package cz.caver.controller.algorithm.marchingcubes;

import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import cz.caver.controller.algorithm.lsms.BitMatrix3D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector3f;

/**
 * A library class for generating mesh from implicit (voxel) grid using the
 * Marching cubes algorithm.
 *
 * @author Original Author: Unknown
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MarchingCubes {

    /**
     * The generated mesh.
     */
    private final Mesh mesh;
    /**
     * The implicit (volume) grid.
     */
    private final BitMatrix3D volume;
    /**
     * The vertex indices lookup table.
     */
    private Map<Vertex, Integer> vertexIndices;
    /**
     * The smoothness of the generated mesh.
     */
    private final int smoothness;
    /**
     * Pre-allocated memory for voxel configurations. Used in
     * {@link processCube(int,int,int)}.
     */
    boolean[][][] voxelConfig = new boolean[2][2][2];
    /**
     * Pre-allocated memory for vertex IDs. Used in
     * {@link processCube(int,int,int)}.
     */
    List<Integer> vertexIDs = new ArrayList<>();

    /**
     * Creates the new marching cube algorithm for a given volume with
     * precomputed edge voxels.
     *
     * @param volume the implicit (volume) representation
     * @param smoothness the level of required smoothness of the generated mesh
     */
    public MarchingCubes(BitMatrix3D volume, int smoothness) {
        this.vertexIndices = new HashMap<>();
        this.mesh = new Mesh();
        this.volume = volume;
        this.smoothness = smoothness;
    }

    /**
     * Generates the mesh from implicit (voxel) surfaces.
     *
     * @param cellSize the size of each cell
     * @param minXYZ the minimum coordinate of the volume
     * @return the mesh (with calculated normals as well)
     */
    public Mesh generateMesh(float cellSize, Tuple3f minXYZ) {
        for (int x = 0; x < volume.getSize().x - 1; x++) {
            for (int y = 0; y < volume.getSize().y - 1; y++) {
                for (int z = 0; z < volume.getSize().z - 1; z++) {
                    // JB: this is not necessary as the same check was done in processCube(int,int,int) anyway and the voxelConfig is now prealocated
                    //if (isSurfaceCube(x, y, z)) {
                    processCube(x, y, z);
                    //}
                }
            }
        }

        configureNormals();
        smoothenMesh(smoothness);

        // transform vertices to structure space
        Vector3f vp = new Vector3f();
        mesh.getVertices().stream().forEach((v) -> {
            vp.set(v.x, v.y, v.z);
            vp.scale(cellSize);
            vp.add(minXYZ);
            v.setPosition(vp);
        });

        return mesh;
    }

    /**
     * Returns {@code true} if a cube specified by given coordinates is on the
     * edge of the volume; {@code false} otherwise.
     *
     * @param x the X coordinate
     * @param y the Y coordinate
     * @param z the Z coordinate
     * @return {@code true} if a cube is on the edge of the volume;
     * {@code false} otherwise
     */
    private boolean isSurfaceCube(int x, int y, int z) {
        boolean voxel = volume.get(x, y, z);
        for (int i = 0; i <= 1; i++) {
            for (int j = 0; j <= 1; j++) {
                for (int k = 0; k <= 1; k++) {
                    if (voxel != volume.get(x + i, y + j, z + k)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Processes a single cube specified by given coordinates.
     *
     * @param x the X coordinate
     * @param y the Y coordinate
     * @param z the Z coordinate
     *
     * @return the list of vertices.
     */
    private void processCube(int x, int y, int z) {
        for (int i = 0; i <= 1; i++) {
            for (int j = 0; j <= 1; j++) {
                for (int k = 0; k <= 1; k++) {
                    voxelConfig[i][j][k] = volume.get(x + i, y + j, z + k);
                }
            }
        }
        List<Vector3f> vertices = CubeConfiguration.getConfiguration(voxelConfig);
        if (vertices.isEmpty()) {
            return;
        }

        vertexIDs.clear();
        vertices.forEach((v) -> {
            Vertex vert = new Vertex(x + v.x, y + v.y, z + v.z);
            Integer id = vertexIndices.get(vert);
            if (id == null) {
                id = mesh.getVertices().size();
                mesh.addVertex(vert);
                vertexIndices.put(vert, id);
            }
            vertexIDs.add(id);
        });

        for (int i = 0; i < vertices.size() / 3; i++) {
            mesh.addFace(new Face(vertexIDs.get(i * 3), vertexIDs.get(i * 3 + 1), vertexIDs.get(i * 3 + 2)));
        }
    }

    private int binaryDiff(boolean v1, boolean v2) {
        if (v1 == v2) {
            return 0;
        }
        if (v1) {
            return 1;
        }
        return -1;
    }

    private boolean valueOf(int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0
                || x > volume.getSize().x || y > volume.getSize().y || z > volume.getSize().z) {
            return false;
        }
        return volume.get(x, y, z);
    }

    /**
     * Configures normals for the generated mesh
     */
    private void configureNormals() {
        for (Vertex v : mesh.getVertices()) {
            Vector3f normal = new Vector3f(0, 0, 0);
            int x = (int) v.x;
            int y = (int) v.y;
            int z = (int) v.z;
            if (v.x != (int) v.x) {
                normal.x = 2 * binaryDiff(valueOf(x, y, z), valueOf(x + 1, y, z));
                for (int i = 0; i <= 1; i++) {
                    normal.y += binaryDiff(valueOf(x + i, y - 1, z), valueOf(x + i, y + 1, z));
                    normal.z += binaryDiff(valueOf(x + i, y, z - 1), valueOf(x + i, y, z + 1));
                }
            }
            if (v.y != (int) v.y) {
                normal.y = 2 * binaryDiff(valueOf(x, y, z), valueOf(x, y + 1, z));
                for (int i = 0; i <= 1; i++) {
                    normal.x += binaryDiff(valueOf(x - 1, y + i, z), valueOf(x + 1, y + i, z));
                    normal.z += binaryDiff(valueOf(x, y + i, z - 1), valueOf(x, y + i, z + 1));
                }
            }
            if (v.z != (int) v.z) {
                normal.z = 2 * binaryDiff(valueOf(x, y, z), valueOf(x, y, z + 1));
                for (int i = 0; i <= 1; i++) {
                    normal.x += binaryDiff(valueOf(x - 1, y, z + i), valueOf(x + 1, y, z + i));
                    normal.y += binaryDiff(valueOf(x, y - 1, z + i), valueOf(x, y + 1, z + i));
                }
            }
            normal.normalize();
            v.setNormal(normal);
        }
    }

    /**
     * Smoothens the generated mesh.
     *
     * @param steps the number of smoothing steps
     */
    private void smoothenMesh(int steps) {
        if (steps <= 0) {
            return;
        }
        int n = mesh.getVertices().size();
        List<List<Integer>> neighbourLists = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            neighbourLists.add(new ArrayList<>());
        }
        for (Face f : mesh.getFaces()) {
            Face ff = new Face(f);
            neighbourLists.get(f.vertices[0]).add(ff.vertices[1]);
            neighbourLists.get(f.vertices[0]).add(ff.vertices[2]);
            neighbourLists.get(f.vertices[1]).add(ff.vertices[0]);
            neighbourLists.get(f.vertices[1]).add(ff.vertices[2]);
            neighbourLists.get(f.vertices[2]).add(ff.vertices[0]);
            neighbourLists.get(f.vertices[2]).add(ff.vertices[1]);
        }

        for (int s = 0; s < steps; s++) {
            List<Vertex> smoothVertices = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                Vector3f pos = mesh.getVertices().get(i).getPosition();
                Vector3f norm = mesh.getVertices().get(i).getNormal();
                pos.scale(2);
                norm.scale(2);
                for (int j = 0; j < neighbourLists.get(i).size(); j++) {
                    Vertex neighb = mesh.getVertices().get(neighbourLists.get(i).get(j));
                    pos.add(neighb.getPosition());
                    norm.add(neighb.getNormal());
                }
                pos.scale(1.0f / (float) (2 + neighbourLists.get(i).size()));
                norm.normalize();
                Vertex vertex = new Vertex(pos);
                vertex.setNormal(norm);
                smoothVertices.add(vertex);
            }
            mesh.setVertices(smoothVertices);
        }
    }
}
