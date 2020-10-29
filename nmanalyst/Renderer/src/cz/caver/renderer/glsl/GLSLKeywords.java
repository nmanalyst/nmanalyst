package cz.caver.renderer.glsl;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface GLSLKeywords {
    
    /**
     * GLSL storage qualifiers.
     */
    public static final String IN = "in";
    public static final String OUT = "out";
    
    /**
     * GLSL storage types.
     */
    public static final String CENTROID = "centroid";
    public static final String PATCH = "patch";
    
    /**
     * GLSL vector types.
     */
    public static final String VEC2 = "vec2";
    public static final String VEC3 = "vec3";
    public static final String VEC4 = "vec4";
    public static final String IVEC2 = "ivec2";
    public static final String IVEC3 = "ivec3";
    public static final String IVEC4 = "ivec4";
    
}
