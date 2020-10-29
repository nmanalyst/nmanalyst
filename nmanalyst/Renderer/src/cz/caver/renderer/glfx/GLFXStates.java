package cz.caver.renderer.glfx;

/**
 *
 * @author Adam Jurcik
 */
public interface GLFXStates {
    
    /**
     * Capability states
     */
    public static final String BLEND = "Blend";
    public static final String CULL_FACE = "CullFace";
    public static final String DEPTH_TEST = "DepthTest";
    
    /**
     * Program state
     */
    public static final String PROGRAM = "Program";
    
    /**
     * Blend states
     */
    public static final String BLEND_EQUATION = "BlendEquation";
    public static final String BLEND_EQUATION_SEPARATE = "BlendEquationSeparate";
    public static final String BLEND_FUNC = "BlendFunc";
    public static final String BLEND_FUNC_SEPARATE = "BlendFuncSeparate";
    
}
