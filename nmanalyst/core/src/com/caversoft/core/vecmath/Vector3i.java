package com.caversoft.core.vecmath;

import javax.vecmath.Tuple3i;

/**
 * A 3-element vector that is represented by signed integer x,y,z coordinates.
 *
 * @author <a href="author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Vector3i extends Tuple3i {

    /**
     * Constructs and initializes a new vector to 0,0,0.
     */
    public Vector3i() {
    }

    /**
     * Constructs and initializes a new vector from the specified x and y
     * coordinates.
     *
     * @param x The x coordinate.
     * @param y The y coordinate.
     * @param z The z coordinate.
     */
    public Vector3i(int x, int y, int z) {
        super(x, y, z);
    }

    /**
     * Constructs and initializes a new vector from the specified
     * {@link Tuple3i}.
     *
     * @param tpl the other {@link Tuple3i}
     */
    public Vector3i(Tuple3i v) {
        super(v.x, v.y, v.z);
    }

    /**
     * Computes the dot product of this vector and vector {@code v}.
     *
     * @param v the other vector
     * @return the dot product
     */
    public int dot(Vector3i v) {
        return x * v.x + y * v.y + z * v.z;
    }

    /**
     * Returns the squared length of this vector using dot product operation.
     *
     * @return the squared length
     */
    public int lengthSquared() {
        return dot(this);
    }

}
