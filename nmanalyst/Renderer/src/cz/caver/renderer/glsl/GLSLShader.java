package cz.caver.renderer.glsl;

import com.caversoft.log.Log;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL3;
import com.jogamp.opengl.GL4;
import com.jogamp.opengl.GLException;
import cz.caver.renderer.objects.GLFactory;
import cz.caver.renderer.objects.GLObject;
import cz.caver.renderer.util.GLUtils;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.io.IOUtils;
import org.openide.util.Lookup;

/**
 * Representation of the GLSL shader.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class GLSLShader {

    protected static final String EMPTY_ERROR_LOG = "%s, unknown compile error, empty log.";
    protected static final String EMPTY_SUCCESS_LOG = "%s was successfully compiled to run on hardware.";
    
    public static final Pattern VERSION_PATTERN = Pattern.compile("#version\\s+(?<number>\\d+)\\s+(?<type>(?:core|compatibility|es)?)");
    public static final Pattern INCLUDE_PATTERN = Pattern.compile("#pragma\\s+include\\s*\\(\\s*\"(?<path>.+)\"\\s*\\)");
    
    private static final Log logger = new Log(GLSLShader.class);
    
    /**
     * Enumeration defining the possible types of shader.
     */
    public static enum Type {
        
        VERTEX(GL2GL3.GL_VERTEX_SHADER, "Vertex shader"),
        TESS_CONTROL(GL4.GL_TESS_CONTROL_SHADER, "Tesselation control shader"),
        TESS_EVALUATION(GL4.GL_TESS_EVALUATION_SHADER, "Tesselation evaluation shader"),
        GEOMETRY(GL3.GL_GEOMETRY_SHADER, "Geometry shader"),
        FRAGMENT(GL2GL3.GL_FRAGMENT_SHADER, "Fragment shader"),
        COMPUTE(GL4.GL_COMPUTE_SHADER, "Compute shader");
        
        private int glType;
        private String name;
        
        private Type(int glType, String name) {
            this.glType = glType;
            this.name = name;
        }

        public int getGLType() {
            return glType;
        }
        
        public String getName() {
            return name;
        }

        @Override
        public String toString() {
            return name;
        }
        
    };
    
    /**
     * Shader type.
     */
    protected Type type;
    /**
     * GL identifier of the shader.
     */
    protected int id = -1;
    protected GLObject shader;
    /**
     * Current gl.
     */
    protected GL2GL3 gl;
    /**
     * Shader source.
     */
    protected String source;
    protected String params;
    protected String log;

    public GLSLShader(GL2GL3 gl, Type type) throws GLException {
        this.gl = gl;
        this.type = type;
        // Create shader
        shader = GLFactory.getInstance(gl).createShader(gl, type.getGLType());
        id = shader.id();
        if (id < 0) {
            logger.error("Can not create shader, type: " + type);
        }
    }

    public Type getType() {
        return type;
    }
    
    /**
     * Returns the ID of linked shader.
     *
     * @return ID of shader
     */
    public int getId() {
        return id;
    }

    public String getSource() {
        return source;
    }
    
    public String getParams() {
        return params;
    }
    
    public String getLog() {
        return log;
    }
    
    public void invalidate() {
        shader = null;
    }
    
    /**
     * If some shader linked, it deletes it.
     * 
     * @param gl
     */
    public void delete(GL2GL3 gl) {
        if (id >= 0) {
            gl.glDeleteShader(shader.release());
        }
    }
    
    /**
     * Loads the shader source code, assembles it with additional parameters and
     * compiles it using specified version of GLSL.
     *
     * @param filename Path to shader's source code
     * @param params Additional parameters defined by user
     * @return true if compilation was successful.
     */
    public boolean attachSourceFromResource(String filename, String params) {
        try {
            URL url = getResource(filename);
            String code = IOUtils.toString(url, StandardCharsets.US_ASCII);
            if (code.isEmpty()) {
                return false;
            }
            return attachSource(code, params);
        } catch (IOException ex) {
            logger.error("Error reading resource, " + ex.getMessage());
            return false;
        }
    }
    
    /**
     * Loads the shader source code, assembles it with additional parameters and
     * compiles it using specified version of GLSL.
     *
     * @param source Shader's source code 
     * @param params Additional parameters defined by user
     * @return true if compilation was successful.
     */
    public boolean attachSource(String source, String params) {
        this.source = source;
        this.params = params;
        
        StringBuilder shaderSource = new StringBuilder();
        
        // replace comments with spaces for version and include patterns to work
        String sourceNoComments = GLUtils.replaceGLSLCommentsWithSpaces(source);
        
        // match and append version in the code
        Matcher matcher = VERSION_PATTERN.matcher(sourceNoComments);
        int versionEnd;
        if (matcher.find()) {
            versionEnd = matcher.end();
            
            int version = Integer.parseInt(matcher.group("number"));
            int glslVersion = GLUtils.getGLSLVersion(gl);
            if (glslVersion < version) {
                logger.error("GLSL version not supported: " + version);
            }
//            shaderSource.append(source.substring(0, versionEnd));
            shaderSource.append("#version ").append(glslVersion).append(" ")
                    .append(matcher.group("type")).append("\n");
        } else {
            versionEnd = 0;
            logger.warn("GLSL version not specified in a shader:\n" + source);
        }
        
        // append additional parameters
        shaderSource.append(params);
        shaderSource.append("\n");
        
        // TODO move somewhere
        if (type == Type.VERTEX) {
            // append redeclaration of gl_ClipDistance
            shaderSource.append("const int g_MaxClipPlanes = 6;\n");
            shaderSource.append("out float gl_ClipDistance[g_MaxClipPlanes];\n");
            shaderSource.append("\n");
        }

        // match, load and append includes
        matcher = INCLUDE_PATTERN.matcher(sourceNoComments);
        int lastIncludeEnd = versionEnd;
        while (matcher.find()) {
            lastIncludeEnd = matcher.end();
            String includePath = matcher.group("path");
            if (!includePath.startsWith("/")) {
                // TODO query GLSLProgramGenerator library
                includePath = GLSLProgramGenerator.SHADER_INCLUDE_PATH + includePath;
            }
            URL includeUrl = getResource(includePath);
            if (includeUrl == null) {
                return false;
            }
            try {
                String include = IOUtils.toString(includeUrl, StandardCharsets.US_ASCII);
                shaderSource.append(include);
                shaderSource.append("\n");
            } catch (IOException ex) {
                logger.error("Error reading shader include " + includeUrl + "." + ex.getMessage());
                return false;
            }
        }

        // append shader code
        shaderSource.append(source.substring(lastIncludeEnd));
        
        // compile shader
        String[] sources = new String[] { shaderSource.toString() };
        int[] length = new int[] { sources[0].length() };
        gl.glShaderSource(id, sources.length, sources, length, 0);
        gl.glCompileShader(id);
        
        // get compilation log (if any)
        log = null;
        int[] value = new int[1];
        gl.glGetShaderiv(id, GL2GL3.GL_INFO_LOG_LENGTH, value, 0);
        if (value[0] > 0) {
            byte[] logBytes = new byte[value[0]];
            gl.glGetShaderInfoLog(id, value[0], value, 0, logBytes, 0);
            log = new String(logBytes, 0, value[0]);
            log = log.trim();
        }
        
        // check shader compile status
        boolean compiled;
        gl.glGetShaderiv(id, GL2GL3.GL_COMPILE_STATUS, value, 0);
        if (value[0] == GL.GL_FALSE) {
            // Compilation failed
            logger.error(log);
            compiled = false;
        } else {
            compiled = true;
        }
        
        // set log if empty
        if (log == null) {
            if (compiled) {
                log = String.format(EMPTY_SUCCESS_LOG, type.getName());
            } else {
                log = String.format(EMPTY_ERROR_LOG, type.getName());
            }
        }
        
        return compiled;
    }
    
    protected URL getResource(String path) {
        URL url = getClass().getResource(path);
        if (url == null) {
            // use the system class loader to discover resources in other modules
            ClassLoader cl = Lookup.getDefault().lookup(ClassLoader.class);
            if (cl != null) {
                // avoid "WARNING Should not use initial / ... "
                if (path.startsWith("/")) {
                    path = path.substring(1);
                }
                url = cl.getResource(path);
            }
        }
        return url;
    }
    
}
