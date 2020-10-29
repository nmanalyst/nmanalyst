package com.caversoft.core.vecmath;

import javax.vecmath.Tuple3i;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Size3i extends Tuple3i {

    public Size3i() {
    }

    public Size3i(Tuple3i other) {
        super(other);
    }

    public Size3i(int[] sv) {
        super(sv);
    }

    public Size3i(int s0, int s1, int s2) {
        super(s0, s1, s2);
    }
    
}
