package cz.caver.controller.algorithm.lsms;

import javax.vecmath.Vector4f;

/**
 * Represents single voxel cell for the LSMS algorithm.
 *
 * @author Matúš Kotry
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
class Cell implements Comparable<Cell> {

    /**
     * The X coordinate.
     */
    public short x;
    /**
     * The Y coordinate.
     */
    public short y;
    /**
     * The Z coordinate.
     */
    public short z;
    /**
     * The nearest atom or tunnel sphere from the surface computation to this
     * cell.
     */
    private Vector4f nearestSphere;
    /**
     * The nearest seed cell.
     */
    private Cell nearestSeed;
    private float t;

    /**
     * Constructs a new cell.
     *
     * @param x the X coordinate
     * @param y the Y coordinate
     * @param z the Z coordinate
     */
    public Cell(short x, short y, short z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Vector4f getNearestSphereSeed() {
        return nearestSphere;
    }

    public void setNearestSphereSeed(Vector4f sphere) {
        this.nearestSphere = sphere;
    }

    public Cell getNearestCellSeed() {
        return nearestSeed;
    }

    public void setNearestCellSeed(Cell nearestSeed) {
        this.nearestSeed = nearestSeed;
    }

    public float getT() {
        return t;
    }

    public void setT(float t) {
        this.t = t;
    }

    @Override
    public int compareTo(Cell o) {
        return Float.compare(t, o.t);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final Cell other = (Cell) obj;
        if (this.x != other.x) {
            return false;
        }
        if (this.y != other.y) {
            return false;
        }
        if (this.z != other.z) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 3;
        hash = 83 * hash + this.x;
        hash = 83 * hash + this.y;
        hash = 83 * hash + this.z;
        return hash;
    }
}
