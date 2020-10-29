package cz.caver.renderer.util;

import com.caversoft.color.Color;
import com.caversoft.log.Log;
import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.buffer.ColoredGeomBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUniformManager;
import cz.caver.renderer.objects.GLFactory;
import cz.caver.renderer.objects.GLObject;
import cz.caver.renderer.pipeline.Framebuffer;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.strategy.LayeredRenderingStrategy;
import cz.caver.renderer.strategy.TransparentRenderingStrategy;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.imageio.ImageIO;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import org.openide.util.Exceptions;

/**
 * Utility class for rendering of common objects, e.g., a full screen quad or
 * for debugging purposes.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurcik</a>
 */
public class RenderingUtils {
    
    private static final Log log = new Log(RenderingUtils.class);
    
    // quad geometry data
    private static final Point3f[] QUAD_POSITIONS = new Point3f[] {
        new Point3f(-1f, -1f, 0f),
        new Point3f( 1f, -1f, 0f),
        new Point3f( 1f,  1f, 0f),
        new Point3f(-1f,  1f, 0f)
    };
    
    // OpenGL resources
    private Effect effect;
    private ColoredGeomBuffer buffer = new ColoredGeomBuffer(6, false);
    
    private static RenderingUtils instance;
    
    private static RenderingUtils getInstance(GL2GL3 gl) {
        if (instance == null) {
            instance = new RenderingUtils();
        }
        instance.validate(gl);
        return instance;
    }
    
    private void validate(GL2GL3 gl) {
        // validate resources
        if (buffer.hasGLBuffers() && buffer.getGL() != gl) {
            buffer.invalidateGLBuffers();
            effect.invalidate();
            effect = null;
        }
        // create buffers
        if (!buffer.hasGLBuffers()) {
            buffer.generateGLBuffers(gl);
        }
        // load effect
        if (effect == null) {
            try {
                effect = Effect.newEffectFromGLFX(gl, "/resources/effects/util.glfx");
            } catch (IOException ex) {
                // TODO log
            }
        }
    }
    
    /**
     * Renders a fullscreen quad from [-1, -1] to [1, 1] as two triangles.
     * A <code>ColoredGeomBuffer</code> without normals is used a source of
     * vertex data. It is supposed that a GLSL program is enabled before.
     * 
     * @param gl 
     * @param program 
     */
    public static void renderFullscreenQuad(GL2GL3 gl, GLSLProgram program) {
        getInstance(gl).renderFullscreenQuadImpl(gl, program);
    }
    
    private void renderFullscreenQuadImpl(GL2GL3 gl, GLSLProgram program) {
        // set quad geometry
        buffer.clear();
        buffer.addColoredVertex(QUAD_POSITIONS[0], Color.BLACK);
        buffer.addColoredVertex(QUAD_POSITIONS[1], Color.RED);
        buffer.addColoredVertex(QUAD_POSITIONS[2], Color.YELLOW);
        buffer.addColoredVertex(QUAD_POSITIONS[0], Color.BLACK);
        buffer.addColoredVertex(QUAD_POSITIONS[2], Color.YELLOW);
        buffer.addColoredVertex(QUAD_POSITIONS[3], Color.GREEN);
        
        // bind buffer attributes
        Map<String, Integer> attributes = new HashMap<>();
        attributes.put(ColoredGeomBuffer.ATTRIBUTE_POSITION,
                program.getAttributeLocation(GeomBuffer.Attribute.POSITION.getGLSLName()));
        buffer.bind(attributes);
        
        // draw quad
        gl.glDrawArrays(GL.GL_TRIANGLES, 0, 6);
        
        // unbind buffer
        buffer.unbind();
    }
    
    public static void renderFullscreenQuad(GL2GL3 gl, Color color) {
        getInstance(gl).renderFullscreenQuadImpl(gl, color);
    }
    
    private void renderFullscreenQuadImpl(GL2GL3 gl, Color color) {
        // set quad geometry
        buffer.clear();
        buffer.addColoredVertex(QUAD_POSITIONS[0], color);
        buffer.addColoredVertex(QUAD_POSITIONS[1], color);
        buffer.addColoredVertex(QUAD_POSITIONS[2], color);
        buffer.addColoredVertex(QUAD_POSITIONS[0], color);
        buffer.addColoredVertex(QUAD_POSITIONS[2], color);
        buffer.addColoredVertex(QUAD_POSITIONS[3], color);
        
        // use program
        GLSLProgram program = effect.getTechnique("Background").getPass(0).getProgram();
        program.use();
        
        // bind buffer attributes
        Map<String, Integer> attributes = new HashMap<>();
        attributes.put(ColoredGeomBuffer.ATTRIBUTE_POSITION,
                program.getAttributeLocation(GeomBuffer.Attribute.POSITION.getGLSLName()));
        attributes.put(ColoredGeomBuffer.ATTRIBUTE_COLOR,
                program.getAttributeLocation(GeomBuffer.Attribute.COLOR.getGLSLName()));
        buffer.bind(attributes);
        
        // draw quad
        gl.glDrawArrays(GL.GL_TRIANGLES, 0, 6);
        
        // unbind buffer
        buffer.unbind();
    }
    
    /*
     * Debugging support
     */
    
    /**
     * Renders XYZ axes using RGB colors. Current MVP matrix from
     * <code>GLSLUniformManager</code> is used.
     * 
     * @param gl
     * @param length 
     */
    public static void debugRenderAxes(GL2GL3 gl, float length) {
        getInstance(gl).debugRenderAxesImpl(gl, length);
    }
    
    private void debugRenderAxesImpl(GL2GL3 gl, float length) {
        // setup OpenGL state
        FloatBuffer lineWidthData = FloatBuffer.allocate(1);
        gl.glGetFloatv(GL.GL_LINE_WIDTH, lineWidthData);
        gl.glLineWidth(2f);
        
        // set lines geometry
        buffer.clear();
        // X
        buffer.addColoredVertex(new Point3f(0f, 0f, 0f), Color.RED);
        buffer.addColoredVertex(new Point3f(length, 0f, 0f), Color.RED);
        // Y
        buffer.addColoredVertex(new Point3f(0f, 0f, 0f), Color.GREEN);
        buffer.addColoredVertex(new Point3f(0f, length, 0f), Color.GREEN);
        // Z
        buffer.addColoredVertex(new Point3f(0f, 0f, 0f), Color.BLUE);
        buffer.addColoredVertex(new Point3f(0f, 0f, length), Color.BLUE);
        
        // use program
        GLSLProgram program = effect.getTechnique("Solid").getPass(0).getProgram();
        program.use();
        
        // set MVP matrix
        Matrix4f mvp = GLSLUniformManager.getInstance().getModelViewProjectionMatrix();
        program.setUniformMatrix4("g_ModelViewProjectionMatrix", GLUtils.asArray(mvp));
        
        // bind buffer
        Map<String, Integer> attributes = new HashMap<>();
        attributes.put(ColoredGeomBuffer.ATTRIBUTE_POSITION,
                program.getAttributeLocation(GeomBuffer.Attribute.POSITION.getGLSLName()));
        attributes.put(ColoredGeomBuffer.ATTRIBUTE_COLOR,
                program.getAttributeLocation(GeomBuffer.Attribute.COLOR.getGLSLName()));
        buffer.bind(attributes);
        
        gl.glDrawArrays(GL.GL_LINES, 0, 6);
        
        // unbind buffer
        buffer.unbind();
        
        // restore OpenGL state
        gl.glLineWidth(lineWidthData.get());
    }
    
    /**
     * Renders "Hello World" triangle using RGB colors.
     * 
     * @param gl
     */
    public static void debugRenderTriangle(GL2GL3 gl) {
        getInstance(gl).debugRenderTriangleImpl(gl);
    }
    
    private void debugRenderTriangleImpl(GL2GL3 gl) {
        // set triangle geometry
        buffer.clear();
        buffer.addColoredVertex(new Point3f( 0.0f,  0.5f, 0f), Color.RED);
        buffer.addColoredVertex(new Point3f(-0.5f, -0.5f, 0f), Color.GREEN);
        buffer.addColoredVertex(new Point3f( 0.5f, -0.5f, 0f), Color.BLUE);
        
        // set OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.beginRender(gl);
        
        rs.setDepthTestEnabled(gl, false);
        
        // use program
        GLSLProgram program = effect.getTechnique("Solid").getPass(0).getProgram();
        program.use();
        
        // set ortho matrix
        PMVMatrix pmv = new PMVMatrix();
        pmv.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
        pmv.glLoadIdentity();
        pmv.glOrthof(-1.0f, 1.0f, -1.0f, 1.0f, -1.0f, 1.0f);
        
        // set MVP matrix
        float[] projData = new float[16];
        pmv.multPMvMatrixf(projData, 0);
        program.setUniformMatrix4(GLSLUniformManager.Uniform.MODEL_VIEW_PROJECTION_MATRIX.getGLSLName(),
                projData);
        
        // bind buffer
        Map<String, Integer> attributes = new HashMap<>();
        attributes.put(ColoredGeomBuffer.ATTRIBUTE_POSITION,
                program.getAttributeLocation(GeomBuffer.Attribute.POSITION.getGLSLName()));
        attributes.put(ColoredGeomBuffer.ATTRIBUTE_COLOR,
                program.getAttributeLocation(GeomBuffer.Attribute.COLOR.getGLSLName()));
        buffer.bind(attributes);
        
        gl.glDrawArrays(GL.GL_TRIANGLES, 0, 3);
        
        // unbind buffer
        buffer.unbind();
        
        // restore OpenGL state
        rsm.endRender(gl);
    }
    
    /**
     * Saves a TEXTURE_2D texture in RGBA format to a file.
     * 
     * @param gl
     * @param pngFilename
     * @param texture 
     */
    public static void debugSaveTexture(GL2GL3 gl, String pngFilename, int texture) {
        gl.glBindTexture(GL.GL_TEXTURE_2D, texture);
        
        IntBuffer sizeBuf = IntBuffer.allocate(1);
        gl.glGetTexLevelParameteriv(GL.GL_TEXTURE_2D, 0, GL2GL3.GL_TEXTURE_WIDTH, sizeBuf);
        int width = sizeBuf.get(0);
        gl.glGetTexLevelParameteriv(GL.GL_TEXTURE_2D, 0, GL2GL3.GL_TEXTURE_HEIGHT, sizeBuf);
        int height = sizeBuf.get(0);
        
        int size = width * height;
        IntBuffer buffer = IntBuffer.allocate(size);
        IntBuffer red = IntBuffer.allocate(size);
        IntBuffer green = IntBuffer.allocate(size);
        IntBuffer blue = IntBuffer.allocate(size);
        IntBuffer alpha = IntBuffer.allocate(size);
        
        gl.glGetTexImage(GL.GL_TEXTURE_2D, 0, GL.GL_RGBA, GL2GL3.GL_UNSIGNED_INT_8_8_8_8, buffer);
        
        // restore OpenGL state
        gl.glBindTexture(GL.GL_TEXTURE_2D, 0);
        
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < size; i++) {
            int color = buffer.get(i);
            int r = (color >> 24) & 0xff;
            int g = (color >> 16) & 0xff;
            int b = (color >> 8) & 0xff;
            int a = color & 0xff;
            red.put(i, r);
            green.put(i, g);
            blue.put(i, b);
            alpha.put(i, a);
        }
        
        image.getRaster().setSamples(0, 0, width, height, 0, red.array());
        image.getRaster().setSamples(0, 0, width, height, 1, green.array());
        image.getRaster().setSamples(0, 0, width, height, 2, blue.array());
        image.getRaster().setSamples(0, 0, width, height, 3, alpha.array());
        
        // flip image verticaly
        AffineTransform tx = AffineTransform.getScaleInstance(1, -1);
        tx.translate(0, -height);
        AffineTransformOp op = new AffineTransformOp(tx, AffineTransformOp.TYPE_NEAREST_NEIGHBOR);
        image = op.filter(image, null);
        
        try {
            ImageIO.write(image, "png", new File(pngFilename));
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }
    
    /**
     * Saves TEXTURE_2D texture in DEPTH_COMPONENT format to a file.
     * 
     * @param gl
     * @param pngFilename
     * @param texture 
     */
    public static void debugSaveDepthTexture(GL2GL3 gl, String pngFilename, int texture) {
        gl.glBindTexture(GL.GL_TEXTURE_2D, texture);
        
        IntBuffer sizeBuf = IntBuffer.allocate(1);
        gl.glGetTexLevelParameteriv(GL.GL_TEXTURE_2D, 0, GL2GL3.GL_TEXTURE_WIDTH, sizeBuf);
        int width = sizeBuf.get(0);
        gl.glGetTexLevelParameteriv(GL.GL_TEXTURE_2D, 0, GL2GL3.GL_TEXTURE_HEIGHT, sizeBuf);
        int height = sizeBuf.get(0);
        
        int size = width * height;
        IntBuffer buffer = IntBuffer.allocate(size);
        
        gl.glGetTexImage(GL.GL_TEXTURE_2D, 0, GL2GL3.GL_DEPTH_COMPONENT, GL.GL_UNSIGNED_INT, buffer);
        
        // restore OpenGL state
        gl.glBindTexture(GL.GL_TEXTURE_2D, 0);
        
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < size; i++) {
            int r = buffer.get(i) >> 24;
            buffer.put(i, r);
        }
        
        image.getRaster().setSamples(0, 0, width, height, 0, buffer.array());
        image.getRaster().setSamples(0, 0, width, height, 1, buffer.array());
        image.getRaster().setSamples(0, 0, width, height, 2, buffer.array());
        
        try {
            ImageIO.write(image, "png", new File(pngFilename));
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }
    
    /**
     * Saves a TEXTURE_2D_MULTISAMPLE texture with 4 samples in RGBA format to
     * a file.
     * 
     * @param gl
     * @param pngFilename
     * @param texture 
     */
    public static void debugSaveMultisampleTexture(GL4 gl, String pngFilename, int texture) {
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, texture);
        
        IntBuffer sizeBuf = IntBuffer.allocate(1);
        gl.glGetTexLevelParameteriv(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0, GL2GL3.GL_TEXTURE_WIDTH, sizeBuf);
        int width = sizeBuf.get(0);
        gl.glGetTexLevelParameteriv(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0, GL2GL3.GL_TEXTURE_HEIGHT, sizeBuf);
        int height = sizeBuf.get(0);
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/dp/quad.vert",
                "/resources/shaders/dp/save.frag");
        GLSLProgram saveProgram = pg.getProgram(gl);
        
        Framebuffer saveFbo = new Framebuffer(gl, width, height);
        
        GLObject saveTexs[] = new GLObject[4];
        for (int i = 0; i < 4; i++) {
            saveTexs[i] = GLFactory.getInstance(gl).genTexture(gl);
            gl.glBindTexture(GL.GL_TEXTURE_2D, saveTexs[i].id());
            gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL.GL_RGBA8, width, height, 0, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, null);
            gl.glBindTexture(GL.GL_TEXTURE_2D, 0);
            saveFbo.addColorAttachment(gl, i, Framebuffer.AttachmentType.TEXTURE, saveTexs[i].id());
        }
        
        saveFbo.bind(gl);
        
        gl.glDisable(GL.GL_DEPTH_TEST);
        gl.glDrawBuffers(4, new int[] { GL4.GL_COLOR_ATTACHMENT0, GL4.GL_COLOR_ATTACHMENT1,
            GL4.GL_COLOR_ATTACHMENT2, GL4.GL_COLOR_ATTACHMENT3 }, 0);
        
        saveProgram.use();
        saveProgram.setUniform("tex", 0);
        
        renderFullscreenQuad(gl, saveProgram);
        
        Framebuffer.getDefault(gl).bind(gl);
        
        String filename = pngFilename.substring(0, pngFilename.length() - 4);
        for (int i = 0; i < 4; i++) {
            RenderingUtils.debugSaveTexture(gl, filename + i + ".png", saveTexs[i].id());
        }
        
        gl.glDrawBuffers(1, new int[] { GL4.GL_COLOR_ATTACHMENT0 }, 0);
        
        // restore OpenGL state
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        
        // delete OpenGL resources
        saveProgram.invalidate();
    }
    
    public static void debugSaveFloatBuffer(GL2GL3 gl, String filename, int target, int buffer) {
        gl.glBindBuffer(target, buffer);
        
        int size[] = new int[1];
        gl.glGetBufferParameteriv(target, GL.GL_BUFFER_SIZE, size, 0);
        
        int length = size[0] / Buffers.SIZEOF_FLOAT;
        FloatBuffer data = gl.glMapBuffer(target, GL2GL3.GL_READ_ONLY).asFloatBuffer();
        
        try (PrintWriter writer = new PrintWriter(filename)) {
            for (int i = 0; i < length; i++) {
                writer.println(data.get());
            }
        } catch (FileNotFoundException ex) {
            
        }
        
        gl.glUnmapBuffer(target);
    }
    
    public static <S extends LayeredRenderingStrategy> List<Rendering<S>> sort(List<Rendering<S>> strategies) {
        // sort strategies by layers
        Map<Integer, List<Rendering<S>>> layers = new TreeMap<>();
        for (Rendering<S> r : strategies) {
            List<Rendering<S>> layer = layers.get(r.getStrategy().getLayer());
            if (layer == null) {
                layer = new ArrayList<>();
                layers.put(r.getStrategy().getLayer(), layer);
            }
            layer.add(r);
        }
        
        // flatten layers
        List<Rendering<S>> sorted = new ArrayList<>();
        for (List<Rendering<S>> layer : layers.values()) {
            sorted.addAll(layer);
        }
        
        return sorted;
    }
    
    public static <S> List<Rendering<S>> getRenderings(Map<RenderingType, S> strategies) {
        List<Rendering<S>> renderings = new ArrayList<>(strategies.size());
        for (Map.Entry<RenderingType, S> rs : strategies.entrySet()) {
            if (rs.getValue() == null) {
                log.warn("Strategy for rendering " + rs.getKey() + " is null");
                continue;
            }
            renderings.add(new Rendering<>(rs.getKey(), rs.getValue()));
        }
        
        return renderings;
    }
    
    public static class Rendering<S> {
        
        private RenderingType rendering;
        private S strategy;

        public Rendering(RenderingType rendering, S strategy) {
            this.rendering = rendering;
            this.strategy = strategy;
        }

        public RenderingType getRendering() {
            return rendering;
        }

        public S getStrategy() {
            return strategy;
        }
        
        /**
         * Whether this rendering has a strategy that implements the
         * {@link TransparentRenderingStrategy} interface.
         * 
         * @return true if implements {@link TransparentRenderingStrategy},
         * false otherwise
         */
        public boolean hasTransparentStrategy() {
            return (strategy instanceof TransparentRenderingStrategy);
        }
        
        public TransparentRenderingStrategy getTransparentStrategy() {
            return (TransparentRenderingStrategy) strategy;
        }
        
    }
    
}
