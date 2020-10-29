package cz.caver.renderer.glsl;

import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLException;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class DebugGLSLShader extends GLSLShader {
    
    public DebugGLSLShader(GL2GL3 gl, Type type) {
        super(gl, type);
    }

    @Override
    public boolean attachSourceFromResource(String filename, String params) {
        if (!super.attachSourceFromResource(filename, params)) {
            throw new GLException(getLog());
        }
        return true;
    }

    @Override
    public boolean attachSource(String source, String params) {
        if (!super.attachSource(source, params)) {
            throw new GLException(getLog());
        }
        return true;
    }
    
}
