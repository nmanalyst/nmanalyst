package cz.caver.controller.algorithm.lsms;

import com.caversoft.core.vecmath.Vector3i;
import java.util.*;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Class for computing surface and cavities using LSMS algorithm
 *
 * @author Matúš Kotry
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class LevelSetSurface {

    public static final float DETAILED_TUNNEL_GROWTH = 1f;
    private final int subdivision;
    private float probeSize;
    private Vector3f minXYZ;
    private Vector3f maxXYZ;
    private final Cell grid[][][];
    private final BitMatrix3D surface;
    private BitMatrix3D cavities = null;
    private BitMatrix3D tunnel = null;
    private final LevelSetSurfaceMode mode;
    private final short NEIGHB_LIST[][] = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /**
     * Computes the level-set surface of a set of spheres. The LSMS algorithm
     * will run immediately after calling this constructor. Results will be
     * available via {@link #getResult()} method.
     *
     * @param subdivision Determines segmentation of the voxel grid.
     * @param probeSize Size of spherical probe that defines boundaries of the
     * surface.
     * @param spheres Spheres on which the surface will be calculated (usually
     * structure atoms)
     * @param mode Mode of the algorithm. Can be set to outer surface, cavities
     * or detailed tunnel surface.
     */
    public LevelSetSurface(int subdivision, float probeSize, List<Vector4f> spheres, LevelSetSurfaceMode mode) {
        this(subdivision, probeSize, spheres, mode, null);
    }

    /**
     * Computes the level-set surface of a set of spheres or a void. The LSMS
     * algorithm will run immediately after calling this constructor. Results
     * will be available via {@link #getResult()} method.
     *
     * @param subdivision Determines segmentation of the voxel grid.
     * @param probeSize Size of spherical probe that defines boundaries of the
     * surface.
     * @param spheres Spheres on which the surface will be calculated (usually
     * structure atoms)
     * @param mode Mode of the algorithm. Can be set to outer surface, cavities
     * or detailed tunnel surface.
     * @param channelSpheres Spheres defining the tunnel. Only for TUNNEL mode.
     */
    public LevelSetSurface(int subdivision, float probeSize, List<Vector4f> spheres, LevelSetSurfaceMode mode, List<Vector4f> channelSpheres) {
        this.mode = mode;
        this.subdivision = subdivision;
        this.probeSize = probeSize;

        CubeBoundingBoxCalculator bb;
        if (mode == LevelSetSurfaceMode.TUNNEL) {
            List<Vector4f> allSpheres = new ArrayList<>(spheres);
            allSpheres.addAll(channelSpheres);
            bb = new CubeBoundingBoxCalculator(allSpheres, Math.max(probeSize, DETAILED_TUNNEL_GROWTH),
                    (float) subdivision / (float) (subdivision - 2));
        } else {

            bb = new CubeBoundingBoxCalculator(spheres, this.probeSize,
                    (float) subdivision / (float) (subdivision - 2));
        }
        minXYZ = bb.getMinXYZ();
        maxXYZ = bb.getMaxXYZ();

        grid = new Cell[subdivision][subdivision][subdivision];
        surface = new BitMatrix3D(subdivision);
        Queue<Cell> initSeed = new PriorityQueue<>();

        // initialize seed cells defined by atom centers
        for (Vector4f sphere : spheres) {
            short x = (short) Math.round((sphere.x - minXYZ.x) * (subdivision - 1) / (maxXYZ.x - minXYZ.x));
            short y = (short) Math.round((sphere.y - minXYZ.y) * (subdivision - 1) / (maxXYZ.y - minXYZ.y));
            short z = (short) Math.round((sphere.z - minXYZ.z) * (subdivision - 1) / (maxXYZ.z - minXYZ.z));
            grid[x][y][z] = new Cell(x, y, z);
            grid[x][y][z].setNearestSphereSeed(sphere);
            surface.set(x, y, z, true);
            float t = -sphere.w;
            grid[x][y][z].setT(t);
            initSeed.add(grid[x][y][z]);
        }

        // LEVEL SET EVOLUTIONS
        // JB: commented out as it was never used
//        Cell[] visitedMarks = new Cell[4];
//        for (int i = 0; i < 4; i++) {
//            visitedMarks[i] = new Cell((short) (-1 - i), (short) (-1 - i), (short) (-1 - i));
//        }
        if (mode == LevelSetSurfaceMode.TUNNEL) {
            this.probeSize -= getCellSize();
            if (probeSize < 0) {
                probeSize = 0;
            }
        }

        // 1. calculate solvent accesible surface (atom radii + probe size)
        Queue<Cell> solventAccesibleSurface = new PriorityQueue<>();
        evolveLevelSet(initSeed, surface, true, solventAccesibleSurface);

        // 2. isolate cavities from outer surface
        if (mode != LevelSetSurfaceMode.TUNNEL) {
            cavities = new BitMatrix3D(surface);
            Queue<Cell> corners = new LinkedList<>();
            for (int i = 0; i <= 1; i++) {
                for (int j = 0; j <= 1; j++) {
                    for (int k = 0; k <= 1; k++) {
                        Cell cell = new Cell((short) (i * (subdivision - 1)),
                                (short) (j * (subdivision - 1)),
                                (short) (k * (subdivision - 1)));
                        corners.add(cell);
                        cavities.set(cell.x, cell.y, cell.z, true);
                    }
                }
            }
            evolveLevelSet(corners, cavities, true, null);
            // invert cavities
            cavities.getValues().flip(0, cavities.getTotalSize() - 1);
            // fill holes in the surface
            surface.getValues().or(cavities.getValues());
            corners.clear();
        }
        // 3. shrink solvent accesible surface to tightly fit the molecule
        Queue<Cell> solventAccesibleSurfaceCopy = null;
        if (mode == LevelSetSurfaceMode.CAVITIES) {
            solventAccesibleSurfaceCopy = new PriorityQueue<>(solventAccesibleSurface);
        }

        if (probeSize > 0) {
            evolveLevelSet(solventAccesibleSurface, surface, false, null);
        }

        // finalize cavities
        if (mode == LevelSetSurfaceMode.CAVITIES) {
            evolveLevelSet(solventAccesibleSurfaceCopy, cavities, true, null);

            // clip the cavities that exceed the surface
            cavities.getValues().and(surface.getValues());

            // remove artefacts at cavities using morphological opening:
            // erosion
            BitMatrix3D erosion = new BitMatrix3D(subdivision);
            for (int i = 0; i < subdivision; i++) {
                for (int j = 0; j < subdivision; j++) {
                    for (int k = 0; k < subdivision; k++) {
                        if (cavities.get(i, j, k)) {
                            erosion.set(i, j, k, true);
                            for (int n = 0; n < 6; n++) {
                                int x = i + NEIGHB_LIST[n][0];
                                int y = j + NEIGHB_LIST[n][1];
                                int z = k + NEIGHB_LIST[n][2];
                                if (x < 0 || x >= subdivision
                                        || y < 0 || y >= subdivision
                                        || z < 0 || z >= subdivision
                                        || !cavities.get(x, y, z)) {
                                    erosion.set(i, j, k, false);
                                    break;
                                }
                            }
                        } else {
                            erosion.set(i, j, k, false);
                        }
                    }
                }
            }

            // dilation
            for (int i = 0; i < subdivision; i++) {
                for (int j = 0; j < subdivision; j++) {
                    for (int k = 0; k < subdivision; k++) {
                        if (erosion.get(i, j, k)) {
                            cavities.set(i, j, k, true);
                        } else {
                            cavities.set(i, j, k, false);
                            for (int n = 0; n < 6; n++) {
                                int x = i + NEIGHB_LIST[n][0];
                                int y = j + NEIGHB_LIST[n][1];
                                int z = k + NEIGHB_LIST[n][2];
                                if (x < 0 || x >= subdivision
                                        || y < 0 || y >= subdivision
                                        || z < 0 || z >= subdivision) {
                                    continue;
                                }
                                if (erosion.get(x, y, z)) {
                                    cavities.set(i, j, k, true);
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. calculate the detailed tunnel surface and end (detailed tunnel mode only)
        if (mode == LevelSetSurfaceMode.TUNNEL) {
            this.probeSize = Math.max(probeSize, DETAILED_TUNNEL_GROWTH);
            solventAccesibleSurface.clear();
            Queue<Cell> tunnelSeed = new PriorityQueue<>();
            tunnel = new BitMatrix3D(surface);
            for (Vector4f sphere : channelSpheres) {
                short x = (short) Math.round((sphere.x - minXYZ.x) * (subdivision - 1) / (maxXYZ.x - minXYZ.x));
                short y = (short) Math.round((sphere.y - minXYZ.y) * (subdivision - 1) / (maxXYZ.y - minXYZ.y));
                short z = (short) Math.round((sphere.z - minXYZ.z) * (subdivision - 1) / (maxXYZ.z - minXYZ.z));
                grid[x][y][z] = new Cell(x, y, z);
                grid[x][y][z].setNearestSphereSeed(sphere);
                tunnel.set(x, y, z, true);
                float t = -sphere.w;
                grid[x][y][z].setT(t);
                tunnelSeed.add(grid[x][y][z]);
            }
            evolveLevelSet(tunnelSeed, tunnel, true, null);
            tunnel.getValues().andNot(surface.getValues());
        }

//        // cleanup
//        for (int i = 0; i < subdivision; i++) {
//            for (int j = 0; j < subdivision; j++) {
//                for (int k = 0; k < subdivision; k++) {
//                    if (grid[i][j][k] != null) {
//                        grid[i][j][k].setNearestCellSeed(null);
//                        grid[i][j][k].setNearestSphereSeed(null);
//                        grid[i][j][k] = null;
//                    }
//                }
//            }
//        }
//        cleanAllCells(initSeed);
//        cleanAllCells(solventAccesibleSurface);
//        if (solventAccesibleSurfaceCopy != null) {
//            cleanAllCells(solventAccesibleSurfaceCopy);
//        }
//        System.gc();
    }

    /**
     * Converts the local position in the grid coordinates to the world
     * position.
     *
     * @param x the x coordinate
     * @param y the y coordinate
     * @param z the z coordinate
     * @return the world position
     */
    public Vector3f localToGlobalCoords(int x, int y, int z) {
        Vector3f realPosition = new Vector3f();
        realPosition.x = (x / (float) (subdivision - 1)) * (getMaxXYZ().x - getMinXYZ().x) + getMinXYZ().x;
        realPosition.y = (y / (float) (subdivision - 1)) * (getMaxXYZ().y - getMinXYZ().y) + getMinXYZ().y;
        realPosition.z = (z / (float) (subdivision - 1)) * (getMaxXYZ().z - getMinXYZ().z) + getMinXYZ().z;
        return realPosition;
    }

    /**
     * Converts the world position into the grid coordinates.
     *
     * @param x the x coordinate
     * @param y the y coordinate
     * @param z the z coordinate
     * @return the local grid coordinates
     */
    private Vector3i globalToLocalCoords(float x, float y, float z) {
        Vector3i localPosition = new Vector3i();
        localPosition.x = (int) Math.floor((x - getMinXYZ().x) / (getMaxXYZ().x - getMinXYZ().x) * (subdivision - 1));
        localPosition.y = (int) Math.floor((y - getMinXYZ().y) / (getMaxXYZ().y - getMinXYZ().y) * (subdivision - 1));
        localPosition.z = (int) Math.floor((z - getMinXYZ().z) / (getMaxXYZ().z - getMinXYZ().z) * (subdivision - 1));
        return localPosition;
    }

    /**
     * Determines whether a given point lays inside this surface.
     *
     * @param point the point to check
     * @return {@code true} if the points lays inside this surface;
     * {@code false} otherwise
     */
    public boolean contains(Vector3f point) {
        Vector3i localPosition = globalToLocalCoords(point.x, point.y, point.z);
        if (localPosition.x < 0 || localPosition.y < 0 || localPosition.z < 0 || localPosition.x >= subdivision || localPosition.y >= subdivision || localPosition.z >= subdivision) {
            return false;
        }
        return surface.get(localPosition.x, localPosition.y, localPosition.z);
    }

    private void cleanAllCells(Collection<Cell> cells) {
        for (Cell c : cells) {
            c.setNearestCellSeed(null);
            c.setNearestSphereSeed(null);
        }
        cells.clear();
    }

    private void evolveLevelSet(Queue<Cell> near, BitMatrix3D markingGrid, boolean outward, Collection<Cell> edgeVoxels) {

        while (!near.isEmpty()) {
            Cell visitingCell = near.poll();
            if (markingGrid.get(visitingCell.x, visitingCell.y, visitingCell.z) != outward) {
                continue;
            }
            grid[visitingCell.x][visitingCell.y][visitingCell.z] = null;
            markingGrid.set(visitingCell.x, visitingCell.y, visitingCell.z, outward);
            for (int i = 0; i < 6; i++) {
                short x = (short) (visitingCell.x + NEIGHB_LIST[i][0]);
                short y = (short) (visitingCell.y + NEIGHB_LIST[i][1]);
                short z = (short) (visitingCell.z + NEIGHB_LIST[i][2]);
                if (x < 0 || x >= subdivision
                        || y < 0 || y >= subdivision
                        || z < 0 || z >= subdivision) {
                    continue;
                }
                if (markingGrid.get(x, y, z) == !outward) {
                    if (visitingCell.getT() >= probeSize) {
                        if (edgeVoxels != null) {
                            Cell edgeCell = new Cell(x, y, z);
                            edgeCell.setNearestCellSeed(edgeCell);
                            edgeCell.setT(0);
                            edgeVoxels.add(edgeCell);
                        }
                        grid[x][y][z] = null;
                    } else {
                        float t;
                        if (visitingCell.getNearestSphereSeed() != null) {
                            Vector4f sp = visitingCell.getNearestSphereSeed();
                            Vector3f atomPos = new Vector3f(sp.x, sp.y, sp.z);
                            Vector3f cellPos = localToGlobalCoords(x, y, z);
                            cellPos.sub(atomPos);
                            t = cellPos.length() - visitingCell.getNearestSphereSeed().w;
                        } else if (visitingCell.getNearestCellSeed() != null) {
                            Vector3f dist = new Vector3f(x, y, z);
                            Cell ns = visitingCell.getNearestCellSeed();
                            dist.sub(new Vector3f(ns.x, ns.y, ns.z));
                            t = dist.length() * getCellSize();
                        } else {
                            t = 0;
                        }
                        markingGrid.set(x, y, z, outward);
                        grid[x][y][z] = new Cell(x, y, z);
                        grid[x][y][z].setT(t);
                        if (visitingCell.getNearestSphereSeed() != null) {
                            grid[x][y][z].setNearestSphereSeed(visitingCell.getNearestSphereSeed());
                        } else if (visitingCell.getNearestCellSeed() != null) {
                            grid[x][y][z].setNearestCellSeed(visitingCell.getNearestCellSeed());
                        }
                        near.add(grid[x][y][z]);
                    }
                } else if (grid[x][y][z] != null) {
                    if (visitingCell.getT() + getCellSize() < grid[x][y][z].getT()) {
                        grid[x][y][z].setT(visitingCell.getT() + getCellSize());
                        if (visitingCell.getNearestSphereSeed() != null) {
                            grid[x][y][z].setNearestSphereSeed(visitingCell.getNearestSphereSeed());
                        } else if (visitingCell.getNearestCellSeed() != null) {
                            grid[x][y][z].setNearestCellSeed(visitingCell.getNearestCellSeed());
                        }
                    }
                }
            }
        }
    }

    /**
     * @return Top left corner of the voxel grid inside which the surface is
     * computed
     */
    public Vector3f getMaxXYZ() {
        return maxXYZ;
    }

    /**
     * @return Bottom right corner of the voxel grid inside which the surface is
     * computed
     */
    public Vector3f getMinXYZ() {
        return minXYZ;
    }

    public int getSubdivision() {
        return subdivision;
    }

    /**
     * @return Size of a single voxel
     */
    public final float getCellSize() {
        return (maxXYZ.x - minXYZ.x) / (float) (subdivision - 1);
    }

    /**
     * Returns the generated surface as BitMatrix3D.
     *
     * @return the generated surface
     */
    public BitMatrix3D getResult() {
        switch (mode) {
            case STRUCTURE:
                return surface;
            case CAVITIES:
                return cavities;
            case TUNNEL:
                return tunnel;
        }
        return null;
    }

}
