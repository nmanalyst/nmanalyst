package com.caversoft.core.math.geometry;

import java.io.Serializable;
import static java.lang.Math.sqrt;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector3f;

/**
 * Representation of a geometrical vertex.
 */
public class Vertex implements Serializable {

    /**
     * Tolerance constant for optimize() method, used to determine how close
     * must 2 vertices be to each other to be considered equal.
     */
    private static final float EPSILON = 0.0001f;
    /**
     * Position coordinates.
     */
    public float x;
    public float y;
    public float z;
    /**
     * Normal coordinates.
     */
    public float nx;
    public float ny;
    public float nz;
    //TODO comment
    public float c0 = 0;
    public float c1 = 0;
    public float c2 = 0;
    public boolean normalsDefined = false;

    public Vertex() {
        x = y = z = nx = ny = nz = 0.0f;
    }

    public Vertex(float x, float y, float z, float nx, float ny, float nz) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        normalsDefined = true;
    }

    public Vertex(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
        nx = ny = nz = 0.0f;
    }

    public Vertex(Tuple3f pos, float nx, float ny, float nz) {
        this.x = pos.x;
        this.y = pos.y;
        this.z = pos.z;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        normalsDefined = true;
    }

    public Vertex(Tuple3f pos, Tuple3f norm) {
        this.x = pos.x;
        this.y = pos.y;
        this.z = pos.z;
        this.nx = norm.x;
        this.ny = norm.y;
        this.nz = norm.z;
        normalsDefined = true;
    }

    public Vertex(Tuple3f position) {
        this.x = position.x;
        this.y = position.y;
        this.z = position.z;
        nx = ny = nz = 0.0f;
    }

    public Vertex(Vertex other) {
        this.x = other.x;
        this.y = other.y;
        this.z = other.z;
        this.nx = other.nx;
        this.ny = other.ny;
        this.nz = other.nz;
        normalsDefined = other.normalsDefined;
    }

    /**
     * Compares this vertex to a given one with epsilon tolerance.
     *
     * @param v given vertex
     * @return true if vertices are at the same position and normal, false
     * otherwise
     */
    public boolean isSame(Vertex v) {
        if ((abs(x - v.x) < EPSILON) && (abs(y - v.y) < EPSILON)
                && (abs(z - v.z) < EPSILON) && (abs(nx - v.nx) < EPSILON)
                && (abs(ny - v.ny) < EPSILON) && (abs(nz - v.nz) < EPSILON)) {
            return true;
        } else {
            return false;
        }
    }

    /**
     * Compares this vertex to a given one with epsilon tolerance. Unlike
     * isSame(), this method does not compare4 normals.
     *
     * @param v given vertex
     * @return true if vertices are at the same position, false otherwise
     */
    public boolean isSameEx(Vertex v) {
        if (abs(x - v.x) < EPSILON && abs(y - v.y) < EPSILON && abs(z - v.z) < EPSILON) {
            return true;
        } else {
            return false;
        }
    }

    private float abs(float f) {
        return f < 0f ? -f : f;
    }

    /**
     * Returns distance from (0, 0, 0).
     */
    public float norm() {
        return (float) sqrt(x * x + y * y + z * z);
    }

    public Vector3f getPosition() {
        return new Vector3f(x, y, z);
    }

    public void setPosition(Tuple3f position) {
        x = position.x;
        y = position.y;
        z = position.z;
    }

    public void setNormal(Tuple3f normal) {
        this.nx = normal.x;
        this.ny = normal.y;
        this.nz = normal.z;
        normalsDefined = true;
    }

    public Vector3f getNormal() {
        return new Vector3f(nx, ny, nz);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final Vertex other = (Vertex) obj;
        if (Float.floatToIntBits(this.x) != Float.floatToIntBits(other.x)) {
            return false;
        }
        if (Float.floatToIntBits(this.y) != Float.floatToIntBits(other.y)) {
            return false;
        }
        if (Float.floatToIntBits(this.z) != Float.floatToIntBits(other.z)) {
            return false;
        }
        if (this.normalsDefined != other.normalsDefined) {
            return false;
        }
        if (!normalsDefined) {
            return true;
        }
        if (Float.floatToIntBits(this.nx) != Float.floatToIntBits(other.nx)) {
            return false;
        }
        if (Float.floatToIntBits(this.ny) != Float.floatToIntBits(other.ny)) {
            return false;
        }
        if (Float.floatToIntBits(this.nz) != Float.floatToIntBits(other.nz)) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 53 * hash + Float.floatToIntBits(this.x);
        hash = 53 * hash + Float.floatToIntBits(this.y);
        hash = 53 * hash + Float.floatToIntBits(this.z);
        return hash;
    }

    public float dist(Vertex v) {
        return (float) Math.sqrt(Math.pow(this.x - v.x, 2) + Math.pow(this.y - v.y, 2) + Math.pow(this.z - v.z, 2));
    }

    @Override
    public Vertex clone() {
        return new Vertex(this);
    }
}
