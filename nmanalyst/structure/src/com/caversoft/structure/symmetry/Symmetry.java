package com.caversoft.structure.symmetry;

import javax.vecmath.Matrix4f;

/**
 * Transformation of an asymmetric unit which enables to obtain the whole
 * biological unit.
 * <p>
 * This class is immutable.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Symmetry {
    
    /**
     * Id. In mmCIF and PDBML data formats, {@code id} can be of string type.
     */
    private String id;
    /**
     * Symmetry operation matrix.
     */
    private Matrix4f matrix;

    public Symmetry(String id, Matrix4f matrix) {
        this.id = id;
        this.matrix = matrix;
    }
    
    /**
     * Returns symmetry operation id.
     * 
     * @return symmery operation id
     */
    public String getId() {
        return id;
    }

    /**
     * Returns symmetry operation matrix.
     * 
     * @return symmetry operation matrix
     */
    public Matrix4f getMatrix() {
        return matrix;
    }
    
}
