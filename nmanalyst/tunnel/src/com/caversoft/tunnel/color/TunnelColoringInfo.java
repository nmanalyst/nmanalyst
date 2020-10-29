package com.caversoft.tunnel.color;

import com.caversoft.structure.primary.Atom;

/**
 * Information needed for tunnel coloring - atoms and weights corresponding to
 * the vertices.
 *
 * @author Matúš Kotry <author16@nmanalyst.invalid>
 * @date $Id$
 */
public class TunnelColoringInfo {

    /**
     * Atoms assigned to the vertices, length = 3*vertexCount.
     */
    public Atom[] vertexAtoms;
    /**
     * Atom weights assigned to the vertices.
     */
    public float[] vertexAtomsWeights;
}
