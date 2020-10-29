package cz.caver.renderer.glsl;

import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.core.utilities.DebugUtils;
import com.caversoft.log.Log;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.controller.ShaderDebuggerController;
import cz.caver.renderer.effect.Effect;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.openide.util.Lookup;

/**
 * GLSL program which enables recompilation.
 * <p>
 * Class {@link DebugGLSLProgram} is a facade for {@link DebugGLSLProgramImpl}.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class DebugGLSLProgram extends GLSLProgramAdapter<DebugGLSLProgram.DebugGLSLProgramImpl> {

    /**
     * Log.
     */
    private static final Log log = new Log(DebugGLSLProgram.class);
    
    protected static class DebugGLSLProgramImpl extends GLSLUsableProgram {

        /**
         * Name.
         */
        private String name;
        /**
         * Shaders.
         */
        private Set<GLSLShader> fragmentShaders = new LinkedHashSet<>();
        private Set<GLSLShader> geometryShaders = new LinkedHashSet<>();
        private Set<GLSLShader> vertexShaders = new LinkedHashSet<>();
        /**
         * Modified shaders.
         */
        private Map<GLSLShader, String> modified = new HashMap<>();

        public DebugGLSLProgramImpl(GL2GL3 gl, String name) {
            super(gl);
            this.name = name;
        }

        @Override
        public void addShader(GLSLShader shader) {
            super.addShader(shader);
            
            switch (shader.getType()) {
                case FRAGMENT:
                    fragmentShaders.add(shader);
                    break;
                    
                case VERTEX:
                    vertexShaders.add(shader);
                    break;
                
                case GEOMETRY:
                    geometryShaders.add(shader);
                    break;
            }
        }
        
        public void setShaderSource(GLSLShader shader, String source) {
            modified.put(shader, source);
        }

        @Override
        public boolean use() {
            if (!modified.isEmpty()) {
                for (Map.Entry<GLSLShader, String> mod : modified.entrySet()) {
                    GLSLShader shader = mod.getKey();
                    shader.attachSource(mod.getValue(), shader.getParams());
                }
                modified.clear();
                link();
            }
            if (!super.use()) {
                DebugGLSLProgram.log.error("Failed to use GLSL program " + name + " not found");
            }
            return true;
        }

        @Override
        public boolean link() {
            if (!super.link()) {
                DebugGLSLProgram.log.error("Failed to link GLSL program " + name + " not found");
            }
            return true;
        }

        @Override
        public int getUniformLocation(String name) {
            int location = super.getUniformLocation(name);
            if (location < 0) {
                DebugGLSLProgram.log.warn("Uniform " + name + " not found in GLSL program " + name);
            }
            return location;
        }

    }
    
    /**
     * Shader debugger controller.
     */
    private ShaderDebuggerController sdc = Lookup.getDefault().lookup(ShaderDebuggerController.class);
    /**
     * Used names.
     */
    private static Map<String, Integer> usedNames = new HashMap<>();
    /**
     * Whether the program was registered within shader debugger controller.
     */
    private boolean registered = false;

    /**
     * Creates an instance of debuggable GLSL program. The name for the program
     * is generated from the current call stack.
     * 
     * @param gl modern GL >= 3.0
     */
    public DebugGLSLProgram(GL2GL3 gl) {
        this(gl, "Default");
    }
    
    /**
     * Creates an instance of debuggable GLSL program. The name for the program
     * is provided explicitly.
     * 
     * @param gl modern GL >= 3.0
     */
    public DebugGLSLProgram(GL2GL3 gl, String name) {
        super(new DebugGLSLProgramImpl(
                CodeUtils.requireNonNull(gl, "gl"),
                getUniqueName(getCreatorClassName() + "." + CodeUtils.nonEmptyString(name, "name"))));
    }

    private static String getCreatorClassName() {
        String[] excludedPackages = {
            DebugGLSLProgram.class.getPackage().getName(),
            Effect.class.getPackage().getName()
        };
        
        return Arrays.stream(DebugUtils.getCallers())
                .filter(c -> !StringUtils.startsWithAny(c.getClassName(), excludedPackages))
                .findFirst().get()
                .getClassName();
    }
    
    private static String getUniqueName(String name) {
        Integer lastIndex = usedNames.get(name);
        if (lastIndex != null) {
            lastIndex++;
            usedNames.put(name, lastIndex);
            return String.format("%s#%3d", name, lastIndex);
        } else {
            usedNames.put(name, 0);
            return name;
        }
    }
    
    public String getName() {
        return impl.name;
    }

    public void addShader(GLSLShader shader) {
        impl.addShader(shader);
    }

    public Set<GLSLShader> getShaders() {
        return impl.shaders;
    }

    public Set<GLSLShader> getFragmentShaders() {
        return impl.fragmentShaders;
    }

    public int getFragmentShaderCount() {
        return impl.fragmentShaders.size();
    }

    public Set<GLSLShader> getGeometryShaders() {
        return impl.geometryShaders;
    }

    public int getGeometryShaderCount() {
        return impl.geometryShaders.size();
    }
    
    public Set<GLSLShader> getVertexShaders() {
        return impl.vertexShaders;
    }

    public int getVertexShaderCount() {
        return impl.vertexShaders.size();
    }

    public void setShaderSource(GLSLShader shader, String source) {
        impl.setShaderSource(shader, source);
    }
    
    public String getLog() {
        return impl.log;
    }

    public boolean link() {
        return impl.link();
    }

    @Override
    public boolean use() {
        if (registered == false) {
            registered = true;
            sdc.addProgram(this);
        }
        
        boolean modified = !impl.modified.isEmpty();
        boolean success = impl.use();
        
        if (modified) {
            sdc.fireProgramChanged(this);
        }
        
        return success;
    }

    @Override
    public String toString() {
        return impl.name;
    }
    
}
