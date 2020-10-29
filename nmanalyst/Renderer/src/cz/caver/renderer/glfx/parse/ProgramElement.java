package cz.caver.renderer.glfx.parse;

import cz.caver.renderer.glsl.GLSLShader;
import java.util.HashSet;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class ProgramElement extends Element {
    
    private Identifier name;
    private boolean separate;
    private Set<ShaderUsage> shaders = new HashSet<>();

    public ProgramElement() {
        // Error program element
    }
    
    public ProgramElement(int line, boolean separate) {
        super(line);
        this.separate = separate;
    }

    public Identifier getName() {
        return name;
    }

    public void setName(Identifier name) {
        this.name = name;
    }

    public boolean isSeparate() {
        return separate;
    }

    public void setSeparate(boolean separate) {
        this.separate = separate;
    }

    public Set<ShaderUsage> getShaders() {
        return shaders;
    }

    public void setShaders(Shaders shaders) {
        this.shaders = shaders.getShaders();
    }
    
    public static class Shaders extends Element {

        private Set<ShaderUsage> shaders = new HashSet<>();
        
        public Shaders(ShaderUsage shader) {
            super(shader.getLine());
            shaders.add(shader);
        }
        
        public void addShader(ShaderUsage shader) {
            shaders.add(shader);
        }

        public Set<ShaderUsage> getShaders() {
            return shaders;
        }
        
    }
    
    public static class ShaderUsage extends Element {
        
        private ShaderType type;
        private int version;
        private String sharedCode;
        private ShaderElement shader;

        public ShaderUsage(ShaderType type, int version, String sharedCode, ShaderElement shader) {
            super(type.getLine());
            this.type = type;
            this.version = version;
            this.sharedCode = sharedCode;
            this.shader = shader;
        }

        public ShaderType getType() {
            return type;
        }

        public int getVersion() {
            return version;
        }

        public ShaderElement getShader() {
            return shader;
        }
        
        public GLSLShader.Type getShaderType() {
            return type.getType();
        }
        
        public String getShaderSource() {
            StringBuilder sb = new StringBuilder();
            if (isSource()) {
                sb.append("#version ").append(version).append("\n");
                sb.append(sharedCode);
            }
            // TODO: sb.append(layout.getSource());
            sb.append(shader.getSource());
            return sb.toString();
        }
        
        public boolean isSource() {
            return shader.getType() == ShaderElement.Type.BLOCK;
        }
        
    }
    
    public static class ShaderType extends Element {
        
        private GLSLShader.Type type;

        public ShaderType(int line, GLSLShader.Type type) {
            super(line);
            this.type = type;
        }
        
        public GLSLShader.Type getType() {
            return type;
        }
        
    }
    
}
