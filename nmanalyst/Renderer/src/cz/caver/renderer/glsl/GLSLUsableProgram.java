package cz.caver.renderer.glsl;

import com.caversoft.log.Log;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.objects.GLFactory;
import cz.caver.renderer.objects.GLObject;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Representation of the GLSL program.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class GLSLUsableProgram implements GLSLProgram {
    
    private static final String EMPTY_ERROR_LOG = "Unknown link error, empty log.";
    private static final String EMPTY_SUCCESS_LOG = "Vertex shader(s) linked, fragment shader(s) linked.";
    
    private static final Log logger = new Log(GLSLUsableProgram.class);
    
    /**
     * List of shaders used for rendering.
     */
    protected Set<GLSLShader> shaders = new HashSet<>();
    /**
     * Flag for setting the correct linking.
     */
    protected boolean linked = false;
    protected String log;
    /**
     * Current gl.
     */
    protected GL2GL3 gl;
    /**
     * ID of the created GLSL program.
     */
    public int id = -1;
    protected GLObject program;
    /**
     * Attributes with locations.
     */
    protected Map<String, Integer> attributes = new HashMap<>();
    /**
     * Uniform locations cache.
     */
    protected Map<String, Integer> uniforms = new HashMap<>();
    /**
     * Reference to the GLSLProgram that is currently in use.
     */
    protected static GLSLUsableProgram currentlyUsed = null;

    public GLSLUsableProgram(GL2GL3 gl) {
        this.gl = gl;
        program = GLFactory.getInstance(gl).createProgram(gl);
        id = program.id();
    }

    /**
     * Attaches the given shader to rendering process.
     * @param shader shader for adding
     */
    public void addShader(GLSLShader shader) {
        gl.glAttachShader(id, shader.getId());
        shaders.add(shader);
    }

    /**
     * Links the GLSL program of given ID.
     * @return true if linking was successful, false otherwise
     */
    public boolean link() {
        // link program
        gl.glLinkProgram(id);
        
        // get linkage log (if any)
        log = null;
        int[] value = new int[1];
        gl.glGetProgramiv(id, GL2GL3.GL_INFO_LOG_LENGTH, value, 0);
        if (value[0] > 0) {
            byte[] logBytes = new byte[value[0]];
            gl.glGetProgramInfoLog(id, value[0], value, 0, logBytes, 0);
            log = new String(logBytes, 0, value[0]);
            log = log.trim();
        }
        
        // check program linkage status
        gl.glGetProgramiv(id, GL2GL3.GL_LINK_STATUS, value, 0);
        if (value[0] == GL.GL_FALSE) {
            // linking failed
            logger.error(log);
            linked = false;
        } else {
            linked = true;
        }
        
        // set log if empty
        if (log == null) {
            log = linked ? EMPTY_SUCCESS_LOG : EMPTY_ERROR_LOG;
        }
        
        if (linked) {
            // query uniform names
            gl.glGetProgramiv(id, GL2GL3.GL_ACTIVE_UNIFORMS, value, 0);
            int count = value[0];
            gl.glGetProgramiv(id, GL2GL3.GL_ACTIVE_UNIFORM_MAX_LENGTH, value, 0);
            int maxLength = value[0];
            
            int[] length = new int[1];
            int[] size = new int[1];
            int[] type = new int[1];
            byte[] name = new byte[maxLength];
            for (int i = 0; i < count; i++) {
                gl.glGetActiveUniform(id, i, maxLength, length, 0, size, 0, type, 0, name, 0);
                String nameStr = new String(name, 0, length[0]);
                int location = gl.glGetUniformLocation(id, nameStr);
                uniforms.put(nameStr, location);
            }
            
            // query attributes
            gl.glGetProgramiv(id, GL2GL3.GL_ACTIVE_ATTRIBUTES, value, 0);
            count = value[0];
            gl.glGetProgramiv(id, GL2GL3.GL_ACTIVE_ATTRIBUTE_MAX_LENGTH, value, 0);
            maxLength = value[0];
            
            name = new byte[maxLength];
            for (int i = 0; i < count; i++) {
                gl.glGetActiveAttrib(id, i, maxLength, length, 0, size, 0, type, 0, name, 0);
                String nameStr = new String(name, 0, length[0]);
                int location = gl.glGetAttribLocation(id, nameStr);
                attributes.put(nameStr, location);
            }
        }
        
        return linked;
    }

    /**
     * Enables to use the currently linked GLSL program.
     * 
     * @return true if program was linked and used correctly, false if not
     * correctly linked
     */
    @Override
    public boolean use() {
        if (currentlyUsed == this) {
            return true;
        }
        if (!linked) {
            if (!link()) {
                return false;
            }
        }
        gl.glUseProgram(program.id());
        currentlyUsed = this;
        return true;
    }
    
    @Override
    public Map<String, Integer> getAttributes() {
        return attributes;
    }

    @Override
    public int getAttributeLocation(String name) {
        return attributes.getOrDefault(name, -1);
    }
    
    @Override
    public Map<String, Integer> getUniforms() {
        return uniforms;
    }
    
    @Override
    public int getUniformLocation(String name) {
        use();
        Integer location = uniforms.get(name);
        if (location == null) {
            location = gl.glGetUniformLocation(program.id(), name);
            uniforms.put(name, location);
        }
        return location;
    }
    
    @Override
    public void setUniform(String name, int value) {
        gl.glUniform1i(getUniformLocation(name), value);
    }
    
    @Override
    public void setUniform(String name, float value) {
        gl.glUniform1f(getUniformLocation(name), value);
    }
    
    @Override
    public void setUniform(String name, boolean value) {
        gl.glUniform1i(getUniformLocation(name), value ? 1 : 0);
    }

    @Override
    public void setUniform(String name, float x, float y) {
        gl.glUniform2f(getUniformLocation(name), x, y);
    }
    
    @Override
    public void setUniform(String name, float x, float y, float z) {
        gl.glUniform3f(getUniformLocation(name), x, y, z);
    }
    
    @Override
    public void setUniform(String name, float x, float y, float z, float w) {
        gl.glUniform4f(getUniformLocation(name), x, y, z, w);
    }

    @Override
    public void setUniformArray(String name, FloatBuffer buffer) {
        setUniformArray(name, buffer.capacity(), buffer);
    }
    
    @Override
    public void setUniformArray(String name, int length, FloatBuffer buffer) {
        gl.glUniform1fv(getUniformLocation(name), length, buffer);
    }

    @Override
    public void setUniformArray3(String name, FloatBuffer buffer) {
        setUniformArray3(name, buffer.capacity() / 3, buffer);
    }
    
    @Override
    public void setUniformArray3(String name, int length, FloatBuffer buffer) {
        gl.glUniform3fv(getUniformLocation(name), length, buffer);
    }
    
    @Override
    public void setUniformMatrix4(String name, float[] values) {
        int location = getUniformLocation(name);
        gl.glUniformMatrix4fv(location, 1, false, values, 0);
    }
    
    @Override
    public void invalidate() {
        program = null;
        id = -1;
    }

    /**
     * Deletes the program and used shaders.
     */
    @Override
    public void delete(GL2GL3 gl) {
        gl.glUseProgram(0);
        for (GLSLShader shader : shaders) {
            gl.glDetachShader(program.id(), shader.getId());
            shader.delete(gl);
        }
        linked = false;
        gl.glDeleteProgram(program.release());
        if (this == currentlyUsed) {
            currentlyUsed = GLSLEmptyProgram.getInstance(gl);
        }
        currentlyUsed.use();
    }

    /**
     * Returns the currently used GLSL program.
     * @return GLSL program used
     */
    public static GLSLUsableProgram getCurrent() {
        return currentlyUsed;
    }
    
}
