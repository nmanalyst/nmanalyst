package com.caversoft.core.vecmath;

import javax.vecmath.Tuple2i;

/**
 * A 2-element vector that is represented by signed integer x,y coordinates.
 *
 * @author <a href="author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Vector2i extends Tuple2i {

    /**
     * Constructs and initializes a new vector to 0,0.
     */
    public Vector2i() {
    }

    /**
     * Constructs and initializes a new vector from the specified x and y
     * coordinates.
     *
     * @param x The x coordinate.
     * @param y The y coordinate.
     */
    public Vector2i(int x, int y) {
        super(x, y);
    }

    /**
     * Constructs and initializes a new vector from the array of length 2.
     *
     * @param ints the array of length 2 containing x and y in order
     */
    public Vector2i(int[] ints) {
        super(ints);
    }

    /**
     * Constructs and initializes a new vector from the specified
     * {@link Tuple2i}.
     *
     * @param tpl the other {@link Tuple2i}
     */
    public Vector2i(Tuple2i tpl) {
        super(tpl);
    }
}
