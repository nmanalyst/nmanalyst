package cz.caver.renderer.glsl;

import com.jogamp.opengl.GL2GL3;
import java.nio.FloatBuffer;
import java.util.Map;

/**
 * {@link GLSLProgram} adapter which makes it easier to implement specific
 * {@link GLSLProgram}-s, such as {@link DebugGLSLProgram}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class GLSLProgramAdapter<P extends GLSLProgram> implements GLSLProgram {
    
    protected final P impl;

    public GLSLProgramAdapter(P impl) {
        this.impl = impl;
    }
    
    @Override
    public boolean use() {
        return impl.use();
    }
    
    @Override
    public Map<String, Integer> getAttributes() {
        return impl.getAttributes();
    }

    @Override
    public int getAttributeLocation(String name) {
        return impl.getAttributeLocation(name);
    }
    
    @Override
    public Map<String, Integer> getUniforms() {
        return impl.getUniforms();
    }
    
    @Override
    public int getUniformLocation(String name) {
        return impl.getUniformLocation(name);
    }

    @Override
    public void setUniform(String name, int value) {
        impl.setUniform(name, value);
    }

    @Override
    public void setUniform(String name, float value) {
        impl.setUniform(name, value);
    }
    
    @Override
    public void setUniform(String name, boolean value) {
        impl.setUniform(name, value);
    }
    
    @Override
    public void setUniform(String name, float x, float y) {
        impl.setUniform(name, x, y);
    }
    
    @Override
    public void setUniform(String name, float x, float y, float z) {
        impl.setUniform(name, x, y, z);
    }
    
    @Override
    public void setUniform(String name, float x, float y, float z, float w) {
        impl.setUniform(name, x, y, z, w);
    }

    @Override
    public void setUniformArray(String name, FloatBuffer buffer) {
        impl.setUniformArray(name, buffer);
    }
    
    @Override
    public void setUniformArray(String name, int length, FloatBuffer buffer) {
        impl.setUniformArray(name, length, buffer);
    }
    
    @Override
    public void setUniformArray3(String name, FloatBuffer buffer) {
        impl.setUniformArray3(name, buffer);
    }
    
    @Override
    public void setUniformArray3(String name, int length, FloatBuffer buffer) {
        impl.setUniformArray3(name, length, buffer);
    }
    
    @Override
    public void setUniformMatrix4(String name, float[] values) {
        impl.setUniformMatrix4(name, values);
    }
    
    @Override
    public void invalidate() {
        impl.invalidate();
    }
    
    @Override
    public void delete(GL2GL3 gl) {
        impl.delete(gl);
    }
    
}
