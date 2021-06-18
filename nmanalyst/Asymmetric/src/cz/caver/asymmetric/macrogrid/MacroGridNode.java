package cz.caver.asymmetric.macrogrid;

import cz.caver.controller.algorithm.lsms.BitMatrix3D;
import java.util.HashSet;
import javax.vecmath.Point3f;
import javax.vecmath.Point3i;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MacroGridNode {

    // the descriptors array
    private MacroGridNode[][][] descriptors;
    private MacroGridNode parent;
    private MacroGrid grid;
    private BitMatrix3D data;
    // the offset as a number of low level blocks
    private Point3i offset;
    // the node overall value
    private Value value;
    // the node level
    private int level;
    // number of positive voxels in curent node
    private int volume;
    // the number of voxels covered by node
    private int maxVoxels;
    // segmentation of lower level nodes
    private Point3i segmentation;

    // private enum Value class
    public static enum Value {

        NONE, SOME, ALL
    }

    public MacroGridNode(int level, Point3i offset, MacroGridNode parent, MacroGrid grid) {
        this.level = level;
        this.grid = grid;
        this.parent = parent;
        this.offset = offset;
        this.value = Value.NONE;
        this.descriptors = new MacroGridNode[grid.getNodeSize().x][grid.getNodeSize().y][grid.getNodeSize().z];

        // compute segmentation of each descriptor and current maxVoxels
        if (level > 0) {
            this.segmentation = new Point3i(
                    (int) Math.pow(grid.getNodeSize().x, level - 1),
                    (int) Math.pow(grid.getNodeSize().x, level - 1),
                    (int) Math.pow(grid.getNodeSize().x, level - 1));
            this.maxVoxels =
                    segmentation.x * grid.getNodeSize().x * grid.getLeafSize().x
                    * segmentation.y * grid.getNodeSize().y * grid.getLeafSize().y
                    * segmentation.z * grid.getNodeSize().z * grid.getLeafSize().z;
        } else {
            this.maxVoxels = grid.getLeafSize().x * grid.getLeafSize().y * grid.getLeafSize().z;
        }

        // create data if leaf
        if (level == 0) {
            data = new BitMatrix3D(grid.getLeafSize());
        }

        // set correct values if parent is ALL
        if (parent != null && parent.value == Value.ALL) {
            this.value = Value.ALL;
            this.volume = maxVoxels;
            // set data
            if (level == 0) {
                data.flip();
            }
        }
    }

    /**
     * Get the value of a voxel
     *
     * @param x - voxel coordinates
     * @param y - voxel coordinates
     * @param z - voxel coordinates
     * @return
     */
    public boolean getVoxel(int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x > grid.getVoxelsCount().x || y > grid.getVoxelsCount().y || z > grid.getVoxelsCount().z) {
            return false;
        }
        if (value == Value.ALL) {
            return true;
        } else if (value == Value.NONE) {
            return false;
        } else {
            if (level > 0) {
                // compute lower level block index using segmentation of the lower level
                int lx = (int) Math.floor(x / grid.getLeafSize().x);
                int ly = (int) Math.floor(y / grid.getLeafSize().y);
                int lz = (int) Math.floor(z / grid.getLeafSize().z);

                // compute the current level block
                int dx = (int) Math.floor((lx - offset.x) / segmentation.x);
                int dy = (int) Math.floor((ly - offset.y) / segmentation.y);
                int dz = (int) Math.floor((lz - offset.z) / segmentation.z);
                if (descriptors[dx][dy][dz] == null) {
                    return false;
                }
                // go down in the hierarchy
                return descriptors[dx][dy][dz].getVoxel(x, y, z);
            } else {
                int px = x - offset.x * grid.getLeafSize().x;
                int py = y - offset.y * grid.getLeafSize().y;
                int pz = z - offset.z * grid.getLeafSize().z;
                if (data == null || px < 0 || py < 0 || pz < 0 || px >= data.getSize().x || py >= data.getSize().y || pz >= data.getSize().z) {
                    return false;
                }
                return data.get(px, py, pz);
            }
        }
    }

    /**
     * Set the value of a voxel
     *
     * @param x - voxel coordinates
     * @param y - voxel coordinates
     * @param z - voxel coordinates
     * @param value
     */
    public void setVoxel(int x, int y, int z, boolean value) {
        // save only combination: true | SOME, NONE & false | SOME, ALL
        if ((value && this.value != Value.ALL) || (!value && this.value != Value.NONE)) {
            if (level > 0) {
                // compute lower level block index using segmentation of the lower level
                int lx = (int) Math.floor(x / grid.getLeafSize().x);
                int ly = (int) Math.floor(y / grid.getLeafSize().y);
                int lz = (int) Math.floor(z / grid.getLeafSize().z);

                // compute the current level block
                int dx = (int) Math.floor((lx - offset.x) / segmentation.x);
                int dy = (int) Math.floor((ly - offset.y) / segmentation.y);
                int dz = (int) Math.floor((lz - offset.z) / segmentation.z);

                // create blocks if needed
                // in case the block is FULL we need to create all descriptors | NOTE: the correct values are set in constructor
                if (this.value == Value.ALL) {
                    for (int i = 0; i < grid.getNodeSize().x; i++) {
                        for (int j = 0; j < grid.getNodeSize().x; j++) {
                            for (int k = 0; k < grid.getNodeSize().x; k++) {
                                descriptors[i][j][k] = new MacroGridNode(level - 1, new Point3i(offset.x + i * segmentation.x, offset.y + j * segmentation.y, offset.z + k * segmentation.z), this, grid);
                            }
                        }
                    }
                } else {
                    if (descriptors[dx][dy][dz] == null) {
                        descriptors[dx][dy][dz] = new MacroGridNode(level - 1, new Point3i(offset.x + dx * segmentation.x, offset.y + dy * segmentation.y, offset.z + dz * segmentation.z), this, grid);
                    }
                }

                // go down in the hierarchy
                descriptors[dx][dy][dz].setVoxel(x, y, z, value);
            } else {
                boolean voxel = getVoxel(x, y, z);
                data.set(x - offset.x * grid.getLeafSize().x, y - offset.y * grid.getLeafSize().y, z - offset.z * grid.getLeafSize().z, value);

                // change the value of positive voxels
                if (voxel != value) {
                    this.propagate(value ? +1 : -1);
                }
            }
        }
    }

    private void propagate(int voxel) {
        // change voxels
        volume += voxel;
        // change value
        if (volume == maxVoxels) {
            value = Value.ALL;
            this.descriptors = new MacroGridNode[grid.getNodeSize().x][grid.getNodeSize().y][grid.getNodeSize().z];
        } else if (volume == 0) {
            value = Value.NONE;
            this.descriptors = new MacroGridNode[grid.getNodeSize().x][grid.getNodeSize().y][grid.getNodeSize().z];
        } else {
            value = Value.SOME;
        }
        // propagate up
        if (parent != null) {
            parent.propagate(voxel);
        }
    }

    public MacroGridNode[][][] getDescriptors() {
        return descriptors;
    }

    public int getLevel() {
        return level;
    }

    public Value getValue() {
        return value;
    }

    public int getVolume() {
        return volume;
    }

    /**
     * Returns the center of the node in real coordinates.
     *
     * @return
     */
    public Point3f getCenter() {
        Point3f realSize = getRealSize();
        Point3f min = getMin();
        return new Point3f(min.x + (realSize.x / 2), min.y + (realSize.y / 2), min.z + (realSize.z / 2));
    }

    private Point3f getRealSize() {
        if (level > 1) {
            // segmentation of lower blocks * number of descriptors * number of voxels = number of voxels * size of one voxel
            return new Point3f(
                    segmentation.x * grid.getNodeSize().x * grid.getLeafSize().x * grid.getCellSize(),
                    segmentation.y * grid.getNodeSize().y * grid.getLeafSize().z * grid.getCellSize(),
                    segmentation.z * grid.getNodeSize().z * grid.getLeafSize().y * grid.getCellSize());
        } else {
            // number of voxels / size of one voxel
            return new Point3f(grid.getLeafSize().x * grid.getCellSize(), grid.getLeafSize().z * grid.getCellSize(), grid.getLeafSize().y * grid.getCellSize());
        }
    }

    public Point3f getMin() {
        Point3f realSize = getRealSize();
        return new Point3f(grid.getMin().x + (offset.x * realSize.x), grid.getMin().y + (offset.y * realSize.y), grid.getMin().z + (offset.z * realSize.z));
    }

    public Point3f getMax() {
        Point3f realSize = getRealSize();
        Point3f min = getMin();
        return new Point3f(min.x + realSize.x, min.y + realSize.y, min.z + realSize.z);
    }

    /**
     * Get the low-level nodes.
     *
     * @param x - low level block coordinates
     * @param y - low level block coordinates
     * @param z - low level block coordinates
     * @param lowlevel
     */
    public MacroGridNode getLowLevel(int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= grid.getBlockCount().x || y >= grid.getBlockCount().y || z >= grid.getBlockCount().z) {
            return null;
        }

        if (level > 0) {
            // compute lower level block index
            int dx = (int) Math.floor((x - offset.x) / segmentation.x);
            int dy = (int) Math.floor((y - offset.y) / segmentation.y);
            int dz = (int) Math.floor((z - offset.z) / segmentation.z);

            // go down in the hierarchy
            if (descriptors[dx][dy][dz] == null) {
                return null;
            }
            return descriptors[dx][dy][dz].getLowLevel(x, y, z);
        } else {
            return this;
        }
    }

    /**
     * Returns the set of all boundary points in the node.
     *
     * @return
     */
    public HashSet<Point3i> getBoundaryPoints() {
        HashSet<Point3i> set = new HashSet<>();
        if (level > 0) {
            for (int i = 0; i < grid.getNodeSize().x; i++) {
                for (int j = 0; j < grid.getNodeSize().x; j++) {
                    for (int k = 0; k < grid.getNodeSize().x; k++) {
                        if (descriptors[i][j][k] != null && descriptors[i][j][k].value != Value.NONE) {
                            set.addAll(descriptors[i][j][k].getBoundaryPoints());
                        }
                    }
                }
            }
        } else {
            for (int i = offset.x * grid.getLeafSize().x; i < offset.x * grid.getLeafSize().x + grid.getLeafSize().x; i++) {
                for (int j = offset.y * grid.getLeafSize().y; j < offset.y * grid.getLeafSize().y + grid.getLeafSize().y; j++) {
                    for (int k = offset.z * grid.getLeafSize().z; k < offset.z * grid.getLeafSize().z + grid.getLeafSize().z; k++) {
                        // if voxel is true
                        if (getVoxel(i, j, k)) {
                            if (!getVoxel(i - 1, j, k)
                                    || !getVoxel(i + 1, j, k)
                                    || !getVoxel(i, j - 1, k)
                                    || !getVoxel(i, j + 1, k)
                                    || !getVoxel(i, j, k - 1)
                                    || !getVoxel(i, j, k + 1)) {
                                set.add(new Point3i(i, j, k));
                            }
                        }
                    }
                }
            }
        }
        return set;
    }
}