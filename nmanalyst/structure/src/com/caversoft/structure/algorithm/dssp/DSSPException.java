package com.caversoft.structure.algorithm.dssp;

import com.caversoft.structure.Structure;

/**
 * Thrown when DSSP algorithm for secondary structure detection fails for some
 * reason.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class DSSPException extends Exception {

    private Structure structure;

    /**
     * Creates a new instance of the exception.
     */
    public DSSPException(Structure structure, Throwable cause) {
        super("Computation of secondary structures failed for structure " + structure.getName() + "!", cause);
        this.structure = structure;
    }

    public Structure getStructure() {
        return structure;
    }
}
