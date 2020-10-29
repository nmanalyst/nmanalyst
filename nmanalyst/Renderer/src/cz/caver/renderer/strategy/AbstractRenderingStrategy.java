package cz.caver.renderer.strategy;

import com.caversoft.color.ColorableRenderingStrategy;
import com.caversoft.core.utilities.CodeUtils;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLException;
import cz.caver.renderer.buffer.BatchedGeomBuffer;
import cz.caver.renderer.buffer.ColoredGeomBuffer;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.buffer.GeomBuffer.Attribute;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.effect.Pass;
import cz.caver.renderer.effect.Technique;
import cz.caver.renderer.glsl.GLSLProgram;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * The common ancestor of all specific rendering strategies.
 */
public abstract class AbstractRenderingStrategy extends ColorableRenderingStrategy implements LayeredRenderingStrategy {

    public static final String BASIC_TECHNIQUE = "Basic";
    public static final String DEPTH_PEELING_TECHNIQUE = "DepthPeeling";

    /**
     * The buffer for primitives used for rendering.
     */
    protected GeomBuffer geomBuffer = null;
    /**
     * The effect that is used for rendering the geometry.
     */
    protected Effect effect = null;
    /**
     * The map storing buffer bindings for GLSL programs.
     */
    protected Map<GLSLProgram, Map<String, Integer>> bindings = new HashMap<>();
    /**
     * The flag determining whether normals of the object, i.e., a normal buffer
     * should be involved in the rendering process.
     */
    protected boolean employNormals = true;

    /**
     * This method needs to be overridden if you desire to use custom shaders.
     * It should assign a valid Effect to the variable effect.
     *
     * @param gl Current GL2 gl
     */
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        GLSLProgram program = generateShaders(gl);
        if (program != null) {
            return Effect.newEffect(program);
        } else {
            throw new IllegalStateException("Method generateEffect not overriden nor GLSL program provided by generateShaders");
        }
    }

    /**
     * Generates a {@link GLSLProgram} in order to employ custom shaders.
     * <p>
     * This method has to be overridden in child class if you desire to use
     * custom shaders. The default implementation returns {@code null}.
     *
     * @param gl the OpenGl context
     * @return the generated GLSL program
     */
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        CodeUtils.requireNonNull(gl, "gl");
        return null;
    }

    /**
     * Automatically generates a {@link GeomBuffer}.
     * <p>
     * This method has to be overridden in child class since the default
     * implementation returns {@code null}.
     *
     * @param gl the OpenGl context
     */
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = null;
    }

    /**
     * Returns GLSL program for pass 0 of the default technique.
     *
     * @return
     */
    protected GLSLProgram getProgram() {
        return effect.getDefaultTechnique().getPass(0).getProgram();
    }

    private void prepareEffect(GL2GL3 gl) {
        if (effect == null) {
            try {
                effect = generateEffect(gl);
            } catch (IOException ex) {
                throw new GLException(ex);
            }
        }
    }
    
    /**
     * Renders geometry buffers using current shader program.
     *
     * @param gl Current GL2 gl
     */
    protected void prepareRendering(GL2GL3 gl) {
        prepareEffect(gl);
        prepareRendering(gl, geomBuffer, effect.getDefaultTechnique(), 0);
    }

    protected void prepareRendering(GL2GL3 gl, int pass) {
        prepareEffect(gl);
        prepareRendering(gl, geomBuffer, effect.getDefaultTechnique(), pass);
    }
    
    protected void prepareRendering(GL2GL3 gl, GeomBuffer buffer) {
        prepareEffect(gl);
        prepareRendering(gl, buffer, effect.getDefaultTechnique(), 0);
    }

    protected void prepareRendering(GL2GL3 gl, String techniqueName) {
        prepareRendering(gl, techniqueName, 0);
    }

    protected void prepareRendering(GL2GL3 gl, String techniqueName, int pass) {
        prepareEffect(gl);
        prepareRendering(gl, geomBuffer, effect.getTechnique(techniqueName), pass);
    }

    private void prepareRendering(GL2GL3 gl, GeomBuffer buffer, Technique technique, int passIdx) {
        if (buffer == null || !buffer.hasGLBuffers()) {
            generateGeomBuffers(gl);
            buffer = geomBuffer;
        }

        Pass pass = technique.getPass(passIdx);

        if (buffer != null) {
            bindBuffer(buffer, pass.getProgram());
        }

        pass.prepareRendering(gl);
    }

    protected void bindBuffer(GeomBuffer buffer) {
        bindBuffer(buffer, getProgram());
    }

    protected void bindBuffer(GeomBuffer buffer, GLSLProgram program) {
        // get or create buffer binding for program
        Map<String, Integer> binding = bindings.get(program);
        if (binding == null) {
            binding = createBufferBinding(buffer, program);
            bindings.put(program, binding);
        }
        // bind attributes
        if (!binding.isEmpty()) {
            buffer.bind(binding);
        }
    }

    /**
     * Creates binding for global attributes {
     *
     * @see GeomBuffer.Attribute}.
     *
     * @param buffer
     * @param program
     * @return
     */
    protected Map<String, Integer> createBufferBinding(GeomBuffer buffer, GLSLProgram program) {
        Map<String, String> globalMapping = new HashMap<>();
        // TODO move to some static or something like that and should be intialized from implementors
        globalMapping.put(Attribute.POSITION.getGLSLName(), DefaultGeomBuffer.ATTRIBUTE_POSITION);
        globalMapping.put(Attribute.NORMAL.getGLSLName(), DefaultGeomBuffer.ATTRIBUTE_NORMAL);
        globalMapping.put(Attribute.COLOR.getGLSLName(), ColoredGeomBuffer.ATTRIBUTE_COLOR);
        globalMapping.put(Attribute.ID.getGLSLName(), BatchedGeomBuffer.ATTRIBUTE_ID);

        Map<String, Integer> binding = new HashMap<>();
        for (Map.Entry<String, String> mapping : globalMapping.entrySet()) {
            Integer location = program.getAttributes().get(mapping.getKey());
            if (location != null) {
                binding.put(mapping.getValue(), location);
            }
        }

        if (binding.size() != program.getAttributes().size()) {
            // TODO log warning, some attributes will not be bound
        }

        return binding;
    }

    /**
     * Deletes geomBuffers, shaders and sets gl to null.
     */
    @Override
    public void invalidate() {
        invalidateGeomBuffers();
        invalidateShaders();
    }

    /**
     * Deletes geomBuffer and sets gl to null.
     */
    public void invalidateGeomBuffers() {
        if (geomBuffer == null) {
            return;
        }
        geomBuffer.invalidateGLBuffers();
        geomBuffer = null;
    }

    /**
     * Deletes shaders and GLSL program.
     */
    public void invalidateShaders() {
        // TODO maybe invalidate effect
        effect = null;
    }

    /*
     * Layered rendering strategy implementation.
     */
    @Override
    public int getLayer() {
        return DEFAULT_LAYER;
    }

}
