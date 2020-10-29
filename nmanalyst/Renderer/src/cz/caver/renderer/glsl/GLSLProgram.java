package cz.caver.renderer.glsl;

import com.jogamp.opengl.GL2GL3;
import java.nio.FloatBuffer;
import java.util.Map;

/**
 * Interface for GLSL program. It is supposed that the program is already
 * compiled and linked.
 */
public interface GLSLProgram {

    /**
     * Gives command to use the GLSL program.
     * 
     * @return true if program was successfully used, false otherwise
     */
    boolean use();
    
    Map<String, Integer> getAttributes();
    
    Map<String, Integer> getUniforms();
    
    /**
     * Gets the location of an uniform by its name. The program is used if it
     * has not been already.
     * 
     * @param name
     * @return uniform location
     */
    int getUniformLocation(String name);
    
    void setUniform(String name, int value);
    
    void setUniform(String name, float value);
    
    void setUniform(String name, boolean value);
    
    void setUniform(String name, float x, float y);
    
    void setUniform(String name, float x, float y, float z);
    
    void setUniform(String name, float x, float y, float z, float w);
    
    void setUniformArray(String name, FloatBuffer buffer);
    
    void setUniformArray(String name, int length, FloatBuffer buffer);
    
    void setUniformArray3(String name, FloatBuffer buffer);
    
    void setUniformArray3(String name, int lengh, FloatBuffer buffer);
    
    void setUniformMatrix4(String name, float[] values);
    
    /**
     * Invalidates the shader program. The program is marked to be deleted.
     */
    void invalidate();
    
    /**
     * Deletes the shader program. It won't be usable anymore.
     * 
     * @param gl
     */
    void delete(GL2GL3 gl);

    /**
     * Gets the location of an attribute by its name.
     * 
     * @param name
     * @return Attribute location
     */
    public int getAttributeLocation(String name);
    
}
