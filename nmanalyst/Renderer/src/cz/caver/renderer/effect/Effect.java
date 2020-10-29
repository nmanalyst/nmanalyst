package cz.caver.renderer.effect;

import com.caversoft.core.utilities.resources.ResourceUtils;
import com.caversoft.log.Log;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLException;
import cz.caver.renderer.effect.xml.EffectRoot;
import cz.caver.renderer.effect.xml.PassNode;
import cz.caver.renderer.effect.xml.TechniqueNode;
import cz.caver.renderer.glfx.parse.GLFXEffect;
import cz.caver.renderer.glfx.parse.GLFXParser;
import cz.caver.renderer.glfx.parse.PassElement;
import cz.caver.renderer.glfx.parse.ProgramElement;
import cz.caver.renderer.glfx.parse.StateElement;
import cz.caver.renderer.glfx.parse.TechniqueElement;
import cz.caver.renderer.glsl.GLSLEmptyProgram;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLShader;
import cz.caver.renderer.util.GLUtils;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;

/**
 * {@code Effect} enables to encapsulate GLSL programs that are used during
 * multi-pass rendering algorithms. Moreover, {@code Effect} supports {@code
 * technique}-s so that an alternative rendering technique can be chosen when,
 * e.g., the main technique is not supported by the platform or GPU.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Effect {
    
    private static final Log log = new Log(Effect.class);
    
    private static Effect emptyEffect;
    
    private Map<String, Technique> techniques;
    private Technique defaultTechnique;

    public Effect(Technique technique) {
        this(Collections.singleton(technique), technique);
    }
    
    public Effect(Set<Technique> techniques, Technique defaultTechnique) {
        this.techniques = new HashMap<>();
        for (Technique technique : techniques) {
            this.techniques.put(technique.getName(), technique);
        }
        this.defaultTechnique = defaultTechnique;
    }
    
    public Technique getTechnique(String name) {
        return techniques.get(name);
    }

    public Map<String, Technique> getTechniques() {
        return Collections.unmodifiableMap(techniques);
    }

    public Technique getDefaultTechnique() {
        return defaultTechnique;
    }
    
    public void invalidate() {
        for (Technique technique : techniques.values()) {
            for (Pass pass : technique.getPasses()) {
                pass.getProgram().invalidate();
            }
        }
    }
    
    public static Effect emptyEffect(GL2GL3 gl) {
        if (emptyEffect == null) {
            GLSLProgram program = GLSLEmptyProgram.getInstance(gl);
            emptyEffect = newEffect(Technique.EMPTY_TECHNIQUE, program);
        }
        return emptyEffect;
    }
    
    public static Effect newEffect(GLSLProgram program) {
        Pass pass = new Pass(program);
        Technique technique = new Technique(Technique.DEFAULT_TECHNIQUE, Collections.singletonList(pass));
        return new Effect(technique);
    }
    
    public static Effect newEffect(String techniqueName, GLSLProgram program) {
        Pass pass = new Pass(program);
        Technique technique = new Technique(techniqueName, Collections.singletonList(pass));
        return new Effect(technique);
    }
    
    @Deprecated
    public static Effect newEffectFromXML(GL2GL3 gl, String filename) throws IOException {
        URL url = getResource(filename);
        EffectRoot effectXml;
        try {
            JAXBContext context = JAXBContext.newInstance("cz.caver.renderer.effect.xml",
                    Effect.class.getClassLoader());
            effectXml = (EffectRoot) context.createUnmarshaller().unmarshal(url);
        } catch (JAXBException e) {
            throw new RuntimeException(e);
        }
        // Load shaders and create effect
        Set<Technique> techniques = new LinkedHashSet<>();
        Technique defaultTechnique = null;
        for (TechniqueNode techniqueXml : effectXml.getTechniques()) {
            List<Pass> passes = new ArrayList<>();
            for (PassNode passXml : techniqueXml.getPasses()) {
                GLSLProgramGenerator pg = new GLSLProgramGenerator(
                        passXml.getVertexShaderPaths(), passXml.getFragmentShaderPaths());
                GLSLProgram program = pg.getProgram(gl);
                passes.add(new Pass(program));
            }
            Technique technique = new Technique(techniqueXml.getName(), passes);
            techniques.add(technique);
            if (techniqueXml.isDefault()) {
                defaultTechnique = technique;
            }
        }
        if (defaultTechnique == null) {
            defaultTechnique = techniques.iterator().next();
        }
        return new Effect(techniques, defaultTechnique);
    }
    
    /**
     * TODO comment
     * 
     * @param gl
     * @param filename
     * 
     * @return
     * 
     * @throws GLException
     * @throws IOException 
     */
    public static Effect newEffectFromGLFX(GL2GL3 gl, String filename) throws IOException {
        return newEffectFromGLFX(gl, filename, Collections.emptyMap());
    }
    
    /**
     * TODO comment
     * 
     * @param gl
     * @param filename
     * @param parameters per-program parameters
     * 
     * @return effect
     * 
     * @throws GLException
     * @throws IOException 
     */
    public static Effect newEffectFromGLFX(GL2GL3 gl, String filename, Map<String, Map<String, String>> parameters)
            throws IOException {
        
        URL url = getResource(filename);
        GLFXParser parser = new GLFXParser(url.openStream());
        if (!parser.parse()) {
            log.error("Failed to parse GLFX effect " + filename);
            throw new GLException("Failed to parse GLFX effect " + filename);
        }
        
        GLFXEffect effect = parser.getEffect();
        
        // load shaders and create effect
        Set<Technique> techniques = new LinkedHashSet<>();
        Technique defaultTechnique = null;
        for (TechniqueElement te : effect.getTechniques()) {
            boolean valid = true;
            List<Pass> passes = new ArrayList<>();
            for (PassElement pe : te.getPasses()) {
                // create GL states
                GLSLProgram program = null;
                for (StateElement state : pe.getStates()) {
                    if (state instanceof StateElement.Program) {
                        // assemble program state
                        try {
                            ProgramElement pge = ((StateElement.Program) state).getProgram();
                            Map<String, String> params = parameters.getOrDefault(
                                    pge.getName().getString(), Collections.emptyMap());
                            
                            program = newGLSLProgram(gl, effect, te, pe, pge, params);
                        } catch (GLSLVersionNotFoundException ex) {
                            log.error("GLSL version not found. " + passString(filename, te, pe));
                            valid = false;
                        } catch (UnsupportedGLSLVersionException ex) {
                            log.info(ex.getMessage() + ". " + passString(filename, te, pe));
                            valid = false;
                        } catch (GLException ex) {
                            log.error("Could not compile GLSL program. " + passString(filename, te, pe));
                            valid = false;
                        }
                    } else {
                        // TODO assemble other GL states
                    }
                }
                
                // end passes processing on error
                if (!valid) {
                    break;
                }
                
                passes.add(new Pass(program));
            }
            
            // add valid only technique
            if (valid) {
                Technique technique = new Technique(te.getNameAsString(), passes);
                techniques.add(technique);
//                if (techniqueElem.isDefault()) {
//                    defaultTechnique = technique;
//                }
            } else {
                log.info("GLFX technique is disabled. " + techniqueString(filename, te));
            }
        }
        
        // check presence of at least one valid technique
        if (techniques.isEmpty()) {
            log.error("No valid GLFX technique found. Effect: " + filename);
            throw new GLException("No valid GLFX technique found");
        }
        
        // make first technique default
        if (defaultTechnique == null) {
            defaultTechnique = techniques.stream().findFirst().get();
        }
        
        return new Effect(techniques, defaultTechnique);
    }
    
    private static GLSLProgram newGLSLProgram(GL2GL3 gl, GLFXEffect effect,
            TechniqueElement technique, PassElement pass, ProgramElement prog,
            Map<String, String> parameters) {
        
        // check GLSL version of shaders
        int glslVersion = GLUtils.getGLSLVersion(gl);
        for (ProgramElement.ShaderUsage shader : prog.getShaders()) {
            int version;
            if (shader.getShader().isResource()) {
                version = getGLSLVersion(shader.getShaderSource());
            } else {
                version = shader.getVersion();
            }

            if (version < 0) {
                throw new GLSLVersionNotFoundException("GLSL version not found");
            }

            if (glslVersion < version) {
                throw new UnsupportedGLSLVersionException("Supported GLSL version is "
                        + glslVersion + " but found version " + version);
            }
        }

        // create GLSL program for program state
        int fragmentShaderCount = 0;
        int geometryShaderCount = 0;
        int vertexShaderCount = 0;
        boolean fragmentShaderSource = false;
        boolean geometryShaderSource = false;
        boolean vertexShaderSource = false;
        GLSLProgramGenerator pg = new GLSLProgramGenerator();
        for (ProgramElement.ShaderUsage shader : prog.getShaders()) {
            switch (shader.getShaderType()) {
                case FRAGMENT:
                    pg.addFragmentShader(shader.getShaderSource());
                    fragmentShaderSource = fragmentShaderSource || shader.isSource();
                    fragmentShaderCount++;
                    break;
                case GEOMETRY:
                    pg.addGeometryShader(shader.getShaderSource());
                    geometryShaderSource = geometryShaderSource || shader.isSource();
                    geometryShaderCount++;
                    break;
                case VERTEX:
                    pg.addVertexShader(shader.getShaderSource());
                    vertexShaderSource = vertexShaderSource || shader.isSource();
                    vertexShaderCount++;
                    break;
            }
        }

        // we need to append shader code also when there is no shader
        // from source but there are some shaders from resources
        if (containsGLSLCode(effect.getSharedCode())) {
            if (fragmentShaderCount > 0 && !fragmentShaderSource) {
                // TODO add version directive to GLFX
                StringBuilder sb = new StringBuilder();
                sb.append("#version ").append(130).append('\n');
                sb.append(effect.getSharedCode());
                pg.addFragmentShader(sb.toString());
            }
            if (geometryShaderCount > 0 && !geometryShaderSource) {
                // TODO add version directive to GLFX
                StringBuilder sb = new StringBuilder();
                sb.append("#version ").append(130).append('\n');
                sb.append(effect.getSharedCode());
                pg.addGeometryShader(sb.toString());
            }
            if (vertexShaderCount > 0 && !vertexShaderSource) {
                // TODO add version directive to GLFX
                StringBuilder sb = new StringBuilder();
                sb.append("#version ").append(130).append('\n');
                sb.append(effect.getSharedCode());
                pg.addVertexShader(sb.toString());
            }
        }

        // set parameters, e.g., batchSize
        parameters.forEach(pg::addParameter);
        
        String name = technique.getNameAsString() + "(" + pass.getOrder() + ")";
        return pg.getDebugProgram(gl, name);
    }
    
    private static URL getResource(String path) {
        URL url = Effect.class.getResource(path);
        if (url == null) {
            url = ResourceUtils.getSystemResource(path);
        }
        return url;
    }
    
    private static boolean containsGLSLCode(String source) {
        String lines[] = source.split("\\r?\\n");
        
        boolean glslCode = false;
        for (String line : lines) {
            line = line.trim();
            if (!line.isEmpty() && !line.startsWith("#")) {
                glslCode = true;
            }
        }
        
        return glslCode;
    }
    
    private static int getGLSLVersion(String source) {
        String sourceNoComments = GLUtils.replaceGLSLCommentsWithSpaces(source);
        
        Matcher matcher = GLSLShader.VERSION_PATTERN.matcher(sourceNoComments);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group("number"));
        } else {
            // version not found
            return -1;
        }
    }
    
    private static String techniqueString(String filename, TechniqueElement te) {
        return String.format("Effect: %s technique %s",
                filename, te.getNameAsString());
    }
    
    private static String passString(String filename, TechniqueElement te, PassElement pe) {
        return String.format("Effect: %s technique %s pass %s",
                filename, te.getNameAsString(), pe.getOrder());
    }
    
    private static class GLSLVersionNotFoundException extends GLException {

        public GLSLVersionNotFoundException(String string) {
            super(string);
        }
        
    }
    
    private static class UnsupportedGLSLVersionException extends GLException {

        public UnsupportedGLSLVersionException(String string) {
            super(string);
        }
        
    }
    
}