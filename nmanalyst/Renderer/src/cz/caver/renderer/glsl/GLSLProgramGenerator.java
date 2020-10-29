package cz.caver.renderer.glsl;

import com.caversoft.core.utilities.DebugUtils;
import com.caversoft.log.Log;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;

/**
 * Class for loading GLSL shaders and creating & compiling GLSL programs.
 * Allows adding additional parameters to the shader source codes.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class GLSLProgramGenerator {

    public static final String SHADER_INCLUDE_PATH = "/resources/shaders/include/";
    public static final String SHADER_LIB_PATH = "/resources/shaders/lib/";
    
    private static final String SHADER_LIB_INDEX = "glsl.index";
    
    private static final String COMMON_GLSL_EXT = ".glsl";
    private static final String FRAGMENT_SHADER_EXT = ".frag";
    private static final String VERTEX_SHADER_EXT = ".vert";
    // String added for geom shader ending. - Marius
    private static final String GEOMETRY_SHADER_EXT = ".geom";
    
    /**
     * GLSL shader library.
     */
    private static Set<GLSLShader> libShaders;
    private static Set<DebugGLSLShader> libDebugShaders;
    
    private static final Log logger = new Log(GLSLProgramGenerator.class);
    
    /**
     * GLSL shaders loaded from resources.
     */
    private Set<String> vertexShaderPaths = new HashSet<>();
    private Set<String> fragmentShaderPaths = new HashSet<>();
    //geom shader -Marius
    private Set<String> geometryShaderPaths = new HashSet<>();
    
    /**
     * Directly added GLSL shader sources.
     */
    private Set<String> vertexShaderSources = new HashSet<>();
    private Set<String> fragmentShaderSources = new HashSet<>();
    
        // Not iomplemented yet, geom shader.
    private Set<String> geometryShaderSources = new HashSet<>();
    
    private StringBuilder params = new StringBuilder();
    
    private GLSLUsableProgram program;
    
    public GLSLProgramGenerator() {
        // Nothing
    }
    
    /**
     * @author Marius
     * 
     * Generates the GLSL program of specified versions using the given paths to vertes, 
     * fragment and geometry shaders.
     * 
     * @param vertexShaderPath Path to vertex shader source file
     * @param fragmentShaderPath Path to fragment shader source file
     * @param geometryShaderPath Path to geometry shader source file
     */
    public GLSLProgramGenerator(String vertexShaderPath, String fragmentShaderPath, String geometryShaderPath){
        vertexShaderPaths.add(vertexShaderPath);
        fragmentShaderPaths.add(fragmentShaderPath);
        geometryShaderPaths.add(geometryShaderPath);
    }
    
    /**
     * Generates the GLSL program of specified version using the given paths to
     * vertex and fragment shaders.
     * 
     * @param vertexShaderPath Path to vertex shader source file
     * @param fragmentShaderPath Path to fragment shader source file
     */
    public GLSLProgramGenerator(String vertexShaderPath, String fragmentShaderPath) {
        vertexShaderPaths.add(vertexShaderPath);
        fragmentShaderPaths.add(fragmentShaderPath);
    }
    
    /**
     * Generates the GLSL program of specified version using the given paths to
     * vertex and fragment shaders.
     * 
     * @param vertexShaderPath Path to vertex shader source file
     * @param fragmentShaderPaths Paths to fragment shaders source files
     * @param version GLSL version
     */
    public GLSLProgramGenerator(String vertexShaderPath, String[] fragmentShaderPaths) {
        this(new String[] { vertexShaderPath }, fragmentShaderPaths);
    }
    
    /**
     * Generates the GLSL program of specified version using the given paths to
     * vertex and fragment shaders.
     * 
     * @param vertexShaderPaths Paths to vertex shaders source files
     * @param fragmentShaderPaths Paths to fragment shaders source files
     * @param version GLSL version
     */
    public GLSLProgramGenerator(String[] vertexShaderPaths, String[] fragmentShaderPaths) {
        this(Arrays.asList(vertexShaderPaths), Arrays.asList(fragmentShaderPaths));
    }
    
    /**
     * Generates the GLSL program of specified version using the given paths to
     * vertex and fragment shaders.
     * 
     * @param vertexShaderPaths Paths to vertex shaders source files
     * @param fragmentShaderPaths Paths to fragment shaders source files
     * @param version GLSL version
     */
    public GLSLProgramGenerator(List<String> vertexShaderPaths, List<String> fragmentShaderPaths) {
        this.vertexShaderPaths.addAll(vertexShaderPaths);
        this.fragmentShaderPaths.addAll(fragmentShaderPaths);
    }
    
    private static Set<GLSLShader> initLibrary(GL2GL3 gl, String path) {
        Set<GLSLShader> shaders = new HashSet<>();
        // Load GLSL sources by names stored as lines in the library index file
        InputStream is = GLSLProgramGenerator.class.getResourceAsStream(path + SHADER_LIB_INDEX);
        if (is != null) {
            try {
                List<String> filenames = IOUtils.readLines(is, StandardCharsets.US_ASCII);
                for (String filename : filenames) {
                    String shaderPath = path + filename;
                    if (filename.endsWith(COMMON_GLSL_EXT)) {
                        GLSLShader fs = newFragmentShaderFromResource(gl, shaderPath);
                        GLSLShader gs = newGeometryShaderFromResource(gl, shaderPath);
                        GLSLShader vs = newVertexShaderFromResource(gl, shaderPath);  
                        shaders.add(fs);
                        shaders.add(gs);
                        shaders.add(vs);
                    } else if (filename.endsWith(FRAGMENT_SHADER_EXT)) {
                        GLSLShader shader = newFragmentShaderFromResource(gl, shaderPath);
                        shaders.add(shader);
                    } else if (filename.endsWith(VERTEX_SHADER_EXT)) {
                        GLSLShader shader = newVertexShaderFromResource(gl, shaderPath);
                        shaders.add(shader);
                    } else if (filename.endsWith(GEOMETRY_SHADER_EXT)) {
                        GLSLShader shader = newGeometryShaderFromResource(gl, shaderPath);
                        shaders.add(shader);
                    }
                }
            } catch (IOException ex) {
                logger.error("Error initializing GLSL library. " + ex.getMessage());
            }
        }
        // Return library shaders
        return shaders;
    }
    
    private static Set<DebugGLSLShader> initDebugLibrary(GL2GL3 gl, String path) {
        Set<DebugGLSLShader> shaders = new HashSet<>();
        // Load GLSL sources by names stored as lines in the library index file
        InputStream is = GLSLProgramGenerator.class.getResourceAsStream(path + SHADER_LIB_INDEX);
        if (is != null) {
            try {
                List<String> filenames = IOUtils.readLines(is, StandardCharsets.US_ASCII);
                for (String filename : filenames) {
                    String shaderPath = path + filename;
                    if (filename.endsWith(COMMON_GLSL_EXT)) {
                        DebugGLSLShader fs = newDebugFragmentShaderFromResource(gl, shaderPath);
                        DebugGLSLShader gs = newDebugGeometryShaderFromResource(gl, shaderPath);
                        DebugGLSLShader vs = newDebugVertexShaderFromResource(gl, shaderPath);
                        shaders.add(fs);
                        shaders.add(gs);
                        shaders.add(vs);
                    } else if (filename.endsWith(FRAGMENT_SHADER_EXT)) {
                        DebugGLSLShader shader = newDebugFragmentShaderFromResource(gl, shaderPath);
                        shaders.add(shader);
                    } else if (filename.endsWith(VERTEX_SHADER_EXT)) {
                        DebugGLSLShader shader = newDebugVertexShaderFromResource(gl, shaderPath);
                        shaders.add(shader);
                    } else if (filename.endsWith(GEOMETRY_SHADER_EXT)) {
                        DebugGLSLShader shader = newDebugGeometryShaderFromResource(gl, shaderPath);
                        shaders.add(shader);
                    }
                }
            } catch (IOException ex) {
                logger.error("Error initializing debug GLSL library. " + ex.getMessage());
            }
        }
        // Return library shaders
        return shaders;
    }
    
    /**
     * Adds additional parameter to both shaders source codes as:
     * <pre>{@code
     * #define <name> <value>
     * }</pre>
     * 
     * @param name parameter name
     * @param value parameter value
     * 
     * @return this program generator with added parameter
     */
    public GLSLProgramGenerator addParameter(String name, String value) {
        params.append("#define ").append(name).append(" ").append(value).append("\n");
        return this;
    }

    /**
     * Adds a fragment shader {@code source}.
     * 
     * @param source
     * 
     * @return this program generator with added fragment shader {@code source}
     */
    public GLSLProgramGenerator addFragmentShader(String source) {
        fragmentShaderSources.add(source);
        return this;
    }
    
    /**
     * Adds a geometry shader {@code source}.
     * 
     * @param source
     * 
     * @return this program generator with added geometry shader {@code source}
     */
    public GLSLProgramGenerator addGeometryShader(String path) {
        geometryShaderSources.add(path);
        return this;
    }
    
    /**
     * Adds a vertex shader {@code source}.
     * 
     * @param source
     * 
     * @return this program generator with added vertex shader {@code source}
     */
    public GLSLProgramGenerator addVertexShader(String source) {
        vertexShaderSources.add(source);
        return this;
    }
    
    /**
     * Adds a fragment shader resource which will be loaded from {@code path}.
     * 
     * @param path
     * 
     * @return this program generator with added fragment shader resource
     */
    public GLSLProgramGenerator addFragmentShaderResource(String path) {
        fragmentShaderPaths.add(path);
        return this;
    }
    
    /**
     * Adds a geometry shader resource which will be loaded from {@code path}.
     * 
     * @param path
     * 
     * @return this program generator with added geometry shader resource
     */
    public GLSLProgramGenerator addGeometryShaderResource(String path) {
        geometryShaderPaths.add(path);
        return this;
    }
    
    /**
     * Adds a vertex shader resource which will be loaded from {@code path}.
     * 
     * @param path
     * 
     * @return this program generator with added vertex shader resource
     */
    public GLSLProgramGenerator addVertexShaderResource(String path) {
        vertexShaderPaths.add(path);
        return this;
    }
    
    /**
     * Creates, compiles and returns GLSL program for future use.
     * <p>
     * Either release or debug program will created depending on whether the
     * property {@code caver_analyst.debug=true} is set.
     * 
     * @param gl modern GL >= 3.0
     * 
     * @return the program
     * 
     * @throws GLException when shaders can't be compiled or the program linked
     */
    public GLSLProgram getProgram(GL2GL3 gl) {
        if (DebugUtils.isDebugEnabled()) {
            // create debuggable program when debugging is enabled
            return getDebugProgram(gl);
        }
        
        return getReleaseProgram(gl);
    }
    
    private GLSLProgram getReleaseProgram(GL2GL3 gl) {
        if (libShaders == null) {
            libShaders = initLibrary(gl, SHADER_LIB_PATH);
        }
        
        if (program == null) {
            program = new GLSLUsableProgram(gl);
            
            // add library shaders
            for (GLSLShader shader : libShaders) {
                program.addShader(shader);
            }
            
            String strParams = params.toString();
            
            // create vertex shaders
            for (String source : vertexShaderSources) {
                GLSLShader shader = newVertexShader(gl, source, strParams);
                program.addShader(shader);
            }
            // create vertex shaders from resources
            for (String path : vertexShaderPaths) {
                GLSLShader shader = newVertexShaderFromResource(gl, path, strParams);
                program.addShader(shader);
            }
            
            // create geometry shaders
            for (String source : geometryShaderSources) {
                GLSLShader shader = newGeometryShader(gl, source, strParams);
                program.addShader(shader);
            }
            // create geometry shaders from resources
            for (String path : geometryShaderPaths) {
                GLSLShader shader = newGeometryShaderFromResource(gl, path, strParams);
                program.addShader(shader);
            }
            
            // create fragment shaders
            for (String source : fragmentShaderSources) {
                GLSLShader shader = newFragmentShader(gl, source, strParams);
                program.addShader(shader);
            }
            // create fragment shaders from resources
            for (String path : fragmentShaderPaths) {
                GLSLShader shader = newFragmentShaderFromResource(gl, path, strParams);
                program.addShader(shader);
            }
            
            // link program
            if (!program.link()) {
                throw new GLException(getLinkErrorMessage());
            }
        }
        
        return program;
    }
    
    /**
     * Creates, compiles and returns debuggable GLSL program for future use.
     * 
     * @param gl modern GL >= 3.0
     * 
     * @return the program
     * 
     * @throws GLException when shaders can't be compiled or the program linked
     */
    private DebugGLSLProgram getDebugProgram(GL2GL3 gl) {
        DebugGLSLProgram debugProgram = new DebugGLSLProgram(gl);
        return initDebugProgram(gl, debugProgram);
    }
    
    /**
     * Creates, compiles and returns debuggable GLSL program for future use.
     * Allows to assign the program an explicit name in order to make the
     * debugging easier.
     * 
     * @param gl modern GL >= 3.0
     * @param name name of the program
     * 
     * @return the program
     * 
     * @throws GLException when shaders can't be compiled or the program linked
     */
    public DebugGLSLProgram getDebugProgram(GL2GL3 gl, String name) {
        DebugGLSLProgram debugProgram = new DebugGLSLProgram(gl, name);
        return initDebugProgram(gl, debugProgram);
    }
    
    private DebugGLSLProgram initDebugProgram(GL2GL3 gl, DebugGLSLProgram program) {
        if (libDebugShaders == null) {
            libDebugShaders = initDebugLibrary(gl, SHADER_LIB_PATH);
        }
        
        // add debuggable library shaders
        for (DebugGLSLShader shader : libDebugShaders) {
            program.addShader(shader);
        }
        
        String strParams = params.toString();
        
        // create vertex shaders
        for (String source : vertexShaderSources) {
            GLSLShader shader = newVertexShader(gl, source, strParams);
            program.addShader(shader);
        }
        // create vertex shaders from resources
        for (String path : vertexShaderPaths) {
            GLSLShader shader = newVertexShaderFromResource(gl, path, strParams);
            program.addShader(shader);
        }
        
        // create geometry shaders
        for (String source : geometryShaderSources) {
            GLSLShader shader = newGeometryShader(gl, source, strParams);
            program.addShader(shader);
        }
        // create geometry shaders from resources
        for (String path : geometryShaderPaths) {
            GLSLShader shader = newGeometryShaderFromResource(gl, path, strParams);
            program.addShader(shader);
        }
        
        // create fragment shaders
        for (String source : fragmentShaderSources) {
            GLSLShader shader = newFragmentShader(gl, source, strParams);
            program.addShader(shader);
        }
        // create fragment shaders from resources
        for (String path : fragmentShaderPaths) {
            GLSLShader shader = newFragmentShaderFromResource(gl, path, strParams);
            program.addShader(shader);
        }

        // link program
        if (!program.link()) {
            throw new GLException(getLinkErrorMessage());
        }
        
        return program;
    }
    
    /** 
     * Returns an empty GLSL program.
     * 
     * @param gl GL2
     */
    public static GLSLProgram getEmptyProgram(GL2GL3 gl) {
        return GLSLEmptyProgram.getInstance(gl);
    }
    
    private static GLSLShader newShader(GL2GL3 gl, GLSLShader.Type type, String source, String params) {
        GLSLShader shader = new GLSLShader(gl, type);
        boolean success = shader.attachSource(source, params);
        if (!success) {
            throw new GLException("Error attaching shader source. " + shader.getLog());
        }
        return shader;
    }
    
    private static GLSLShader newShaderFromResource(GL2GL3 gl, GLSLShader.Type type, String path, String params) {
        GLSLShader shader = new GLSLShader(gl, type);
        boolean success = shader.attachSourceFromResource(path, params);
        if (!success) {
            throw new GLException("Error attaching shader source. " + shader.getLog());
        }
        return shader;
    }
    
    private static GLSLShader newFragmentShader(GL2GL3 gl, String source, String params) {
        return newShader(gl, GLSLShader.Type.FRAGMENT, source, params);
    }
    
    private static GLSLShader newFragmentShaderFromResource(GL2GL3 gl, String path) {
        return newFragmentShaderFromResource(gl, path, "");
    }
    
    private static GLSLShader newFragmentShaderFromResource(GL2GL3 gl, String path, String params) {
        return newShaderFromResource(gl, GLSLShader.Type.FRAGMENT, path, params);
    }
    
    private static GLSLShader newVertexShader(GL2GL3 gl, String source, String params) {
        return newShader(gl, GLSLShader.Type.VERTEX, source, params);
    }
    
    private static GLSLShader newVertexShaderFromResource(GL2GL3 gl, String path) {
        return newVertexShaderFromResource(gl, path, "");
    }
    
    private static GLSLShader newVertexShaderFromResource(GL2GL3 gl, String path, String params) {
        return newShaderFromResource(gl, GLSLShader.Type.VERTEX, path, params);
    }
    
    private static DebugGLSLShader newDebugShader(GL2GL3 gl, GLSLShader.Type type, String path, String params) {
        DebugGLSLShader shader = new DebugGLSLShader(gl, type);
        boolean success = shader.attachSourceFromResource(path, params);
        if (!success) {
            throw new GLException("Error attaching shader source. " + shader.getLog());
        }
        return shader;
    }
    
    private static DebugGLSLShader newDebugShaderFromResource(GL2GL3 gl, GLSLShader.Type type, String path, String params) {
        DebugGLSLShader shader = new DebugGLSLShader(gl, type);
        boolean success = shader.attachSourceFromResource(path, params);
        if (!success) {
            throw new GLException("Error attaching shader source. " + shader.getLog());
        }
        return shader;
    }
    
    private static DebugGLSLShader newDebugFragmentShader(GL2GL3 gl, String source, String params) {
        return newDebugShader(gl, GLSLShader.Type.FRAGMENT, source, params);
    }
    
    private static DebugGLSLShader newDebugFragmentShaderFromResource(GL2GL3 gl, String path) {
        return newDebugFragmentShaderFromResource(gl, path, "");
    }
    
    private static DebugGLSLShader newDebugFragmentShaderFromResource(GL2GL3 gl, String path, String params) {
        return newDebugShaderFromResource(gl, GLSLShader.Type.FRAGMENT, path, params);
    }
    
    private static GLSLShader newGeometryShader(GL2GL3 gl, String source, String params) {
        return newShader(gl, GLSLShader.Type.GEOMETRY, source, params);
    }
    
    private static GLSLShader newGeometryShaderFromResource(GL2GL3 gl, String path) {
        return newGeometryShaderFromResource(gl, path, "");
    }
    
    private static GLSLShader newGeometryShaderFromResource(GL2GL3 gl, String path, String params) {
        return newShaderFromResource(gl, GLSLShader.Type.GEOMETRY, path, params);
    }
    
    private static DebugGLSLShader newDebugGeometryShader(GL2GL3 gl, String source, String params) {
        return newDebugShader(gl, GLSLShader.Type.GEOMETRY, source, params);
    }
    
    private static DebugGLSLShader newDebugGeometryShaderFromResource(GL2GL3 gl, String path) {
        return newDebugGeometryShaderFromResource(gl, path, "");
    }
    
    private static DebugGLSLShader newDebugGeometryShaderFromResource(GL2GL3 gl, String path, String params) {
        return newDebugShaderFromResource(gl, GLSLShader.Type.GEOMETRY, path, params);
    }
    
    private static DebugGLSLShader newDebugVertexShader(GL2GL3 gl, String source, String params) {
        return newDebugShader(gl, GLSLShader.Type.VERTEX, source, params);
    }
    
    private static DebugGLSLShader newDebugVertexShaderFromResource(GL2GL3 gl, String path) {
        return newDebugVertexShaderFromResource(gl, path, "");
    }
    
    private static DebugGLSLShader newDebugVertexShaderFromResource(GL2GL3 gl, String path, String params) {
        return newDebugShaderFromResource(gl, GLSLShader.Type.VERTEX, path, params);
    }
    
    /**
     * Must be called to reinitialize the shader library when, for example,
     * main application window is minimized.
     */
    public static void invalidate() {
        if (libShaders != null) {
            for (GLSLShader shader : libShaders) {
                shader.invalidate();
            }
        }
        if (libDebugShaders != null) {
            for (GLSLShader shader : libDebugShaders) {
                shader.invalidate();
            }
        }
        libShaders = null;
        libDebugShaders = null;
    }
    
    private String getLinkErrorMessage() {
        StringBuilder sb = new StringBuilder();
        
        sb.append("Error linking a GPU program.\n");
        sb.append("Vertex shaders: ");
        sb.append(StringUtils.join(vertexShaderPaths, ", "));
        sb.append("\n");
        sb.append("Geometry shaders: ");
        sb.append(StringUtils.join(geometryShaderPaths, ", "));
        sb.append("\n");
        sb.append("Fragment shaders: ");
        sb.append(StringUtils.join(fragmentShaderPaths, ", "));
        
        return sb.toString();
    }
    
}
