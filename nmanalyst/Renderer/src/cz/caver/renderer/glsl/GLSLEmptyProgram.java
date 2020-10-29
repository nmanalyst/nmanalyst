package cz.caver.renderer.glsl;

import com.jogamp.opengl.GL2GL3;

/**
 * Class representing an emptly GLSL program, i.e., fixed-function pipeline.
 *  <<singleton>>
 * 
 * @deprecated Will be replaced in order to make the rendered compatible with
 * OpenGL 3.2+ core
 */
@Deprecated
public class GLSLEmptyProgram extends GLSLUsableProgram {

    private static GLSLEmptyProgram instance;

    private GLSLEmptyProgram(GL2GL3 gl) {
        super(gl);
        linked = true;
    }

    /**
     * Returns an instance of empty GLSL program.
     * 
     * @param gl
     * @return empty GLSL program
     */
    public static GLSLEmptyProgram getInstance(GL2GL3 gl) {
        if (instance == null || instance.gl != gl) {
            instance = new GLSLEmptyProgram(gl);
        }
        return instance;
    }

    /**
     * Adding shader is not supported.
     * 
     * @param shader
     * @throws UnsupportedOperationException adding shader to empty program is
     * not supported.
     */
    @Override
    public void addShader(GLSLShader shader) {
        throw new UnsupportedOperationException("Can not add a shader to an empty program");
    }

    @Override
    public void delete(GL2GL3 gl) {
        // nothing to do
    }

    @Override
    public boolean link() {
        return true;
    }

    @Override
    public boolean use() {
        if (currentlyUsed == this) {
            return true;
        }
        gl.glUseProgram(0);
        currentlyUsed = this;
        return true;
    }
    
}
