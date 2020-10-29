package cz.caver.renderer.pipeline;

import com.jogamp.opengl.GL;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.glsl.GLSLUniformManager;
import cz.caver.renderer.objects.GLFactory;
import cz.caver.renderer.objects.GLObject;
import cz.caver.renderer.pipeline.Framebuffer.AttachmentType;
import cz.caver.renderer.renderable.Renderable;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.strategy.EmptyStructureRenderingStrategy;
import cz.caver.renderer.util.RenderingUtils;
import java.util.Collection;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;
import org.openide.util.Lookup;

/**
 * Rendering pipeline supporting OIT using Depth Peeling algorithm.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class DepthPeelingPipeline extends AbstractPipeline {

    private static DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
    
    private GLObject colorTex;
    private GLObject blendTex;
    private Framebuffer backFbo;
    private Framebuffer blendFbo;
    private Framebuffer dpFbos[] = new Framebuffer[2];
    private Framebuffer frontFbo;
    private Framebuffer transparentDepthFbo;
    private GLSLProgram blendProgram;
    private GLSLProgram finalProgram;
    private GLSLProgram copyProgram;
    
    // TODO fix & remove - for jogamp bug workaround
    private EmptyStructureRenderingStrategy emptyStrategy = new EmptyStructureRenderingStrategy();

    @Override
    public void init(GL2GL3 gl2gl3, int width, int height) {
        super.init(gl2gl3, width, height);
        
        GL4 gl = gl2gl3.getGL4();
        //gl = new DebugGL4(gl);
        
        GLFactory factory = GLFactory.getInstance(gl);
        
        // shaders
        GLSLProgramGenerator pg = new GLSLProgramGenerator("/resources/shaders/dp/quad.vert",
                "/resources/shaders/dp/blend.frag");
        blendProgram = pg.getDebugProgram(gl, "Depth peeling - blend");
        
        pg = new GLSLProgramGenerator("/resources/shaders/dp/quad.vert",
                "/resources/shaders/dp/final.frag");
        finalProgram = pg.getDebugProgram(gl, "Depth peeling - final");
        
        pg = new GLSLProgramGenerator("/resources/shaders/dp/quad.vert",
                "/resources/shaders/dp/copy.frag");
        copyProgram = pg.getDebugProgram(gl, "Depth peeling - copy");
        
        // offscreen rendering
        backFbo = new Framebuffer(gl, width, height, 4,
                AttachmentType.TEXTURE, GL.GL_RGBA8,
                AttachmentType.TEXTURE, GL4.GL_DEPTH_COMPONENT32F);
        
        colorTex = factory.genTexture(gl);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, colorTex.id());
        gl.glTexImage2DMultisample(GL4.GL_TEXTURE_2D_MULTISAMPLE, 4, GL.GL_RGBA8, width, height, true);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        
        dpFbos[0] = Framebuffer.newDepthFramebuffer(gl, width, height, 4, AttachmentType.TEXTURE, GL4.GL_DEPTH_COMPONENT32F);
        dpFbos[0].addColorAttachment(gl, 0, AttachmentType.TEXTURE, colorTex.id());
        
        dpFbos[1] = Framebuffer.newDepthFramebuffer(gl, width, height, 4, AttachmentType.TEXTURE, GL4.GL_DEPTH_COMPONENT32F);
        dpFbos[1].addColorAttachment(gl, 0, AttachmentType.TEXTURE, colorTex.id());
        
        blendTex = factory.genTexture(gl);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, blendTex.id());
        gl.glTexImage2DMultisample(GL4.GL_TEXTURE_2D_MULTISAMPLE, 4, GL.GL_RGBA8, width, height, true);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);

        blendFbo = new Framebuffer(gl, width, height, 4);
        blendFbo.addColorAttachment(gl, 0, AttachmentType.TEXTURE, blendTex.id());
        blendFbo.addDepthAttachment(gl, AttachmentType.TEXTURE, dpFbos[0].getDepthAttachment().getAttachmentObject());
        
        frontFbo = Framebuffer.newColorFramebuffer(gl, width, height, 4, AttachmentType.TEXTURE, GL4.GL_R32F);
        transparentDepthFbo = Framebuffer.newColorFramebuffer(gl, width, height, 4, AttachmentType.TEXTURE, GL4.GL_R32F);
    }
    
    @Override
    public void render(GL2GL3 gl2gl3, Framebuffer framebuffer, Collection<? extends Renderable> renderables) {
        GL4 gl = gl2gl3.getGL4();
        //gl = new DebugGL4(gl);
        
        // opaque background pass
        backFbo.bind(gl);

        clear(gl);
        renderOpaque(gl, renderables);

        // first front transparent pass, renderables WILL receive fog
        blendFbo.bind(gl);
        
        gl.glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
        gl.glClear(GL.GL_COLOR_BUFFER_BIT | GL.GL_DEPTH_BUFFER_BIT);
        
        renderTransparent(gl, renderables, backFbo.getDepthAttachment().getAttachmentObject(), true);
        
        // first front transparent depth copy pass (fragments will receive fog)
        transparentDepthFbo.bind(gl);
        
        gl.glDisable(GL.GL_DEPTH_TEST);
        gl.glEnable(GL4.GL_SAMPLE_SHADING);
        gl.glMinSampleShading(1f);
        
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, blendFbo.getDepthAttachment().getAttachmentObject());
        
        copyProgram.use();
        copyProgram.setUniform("depthTex", 0);
        
        RenderingUtils.renderFullscreenQuad(gl, copyProgram);
        
        gl.glMinSampleShading(0f);
        gl.glDisable(GL4.GL_SAMPLE_SHADING);
        
        // second front transparent pass, renderables WILL NOT receive fog
        blendFbo.bind(gl);
        
        gl.glEnable(GL.GL_DEPTH_TEST);
        
        renderTransparent(gl, renderables, backFbo.getDepthAttachment().getAttachmentObject(), false);
        
        // second front transparent depth copy pass (fragments will receive fog)
        frontFbo.bind(gl);
        
        gl.glDisable(GL.GL_DEPTH_TEST);
        gl.glEnable(GL4.GL_SAMPLE_SHADING);
        gl.glMinSampleShading(1f);
        
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, blendFbo.getDepthAttachment().getAttachmentObject());
        
        copyProgram.use();
        copyProgram.setUniform("depthTex", 0);
        
        RenderingUtils.renderFullscreenQuad(gl, copyProgram);
        
        gl.glMinSampleShading(0f);
        gl.glDisable(GL4.GL_SAMPLE_SHADING);
        
        // unbind textures
        gl.glActiveTexture(GL.GL_TEXTURE1);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        
        // depth peeling and blending passes
        for (int index = 1; index < 4; index++) {
            int current = index % 2;
            int previous = 1 - current;
            
            // depth peeling
            dpFbos[current].bind(gl);

            gl.glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
            gl.glClear(GL.GL_COLOR_BUFFER_BIT | GL.GL_DEPTH_BUFFER_BIT);

            gl.glEnable(GL.GL_DEPTH_TEST);

            renderTransparent(gl, renderables,
                    backFbo.getDepthAttachment().getAttachmentObject(),
                    dpFbos[previous].getDepthAttachment().getAttachmentObject());

            gl.glDisable(GL.GL_DEPTH_TEST);
            
            // blending
            blendFbo.bind(gl);

            gl.glEnable(GL.GL_BLEND);

            gl.glBlendEquation(GL.GL_FUNC_ADD);
            gl.glBlendFuncSeparate(GL.GL_ONE_MINUS_DST_ALPHA, GL.GL_DST_ALPHA,
                    GL.GL_ONE_MINUS_DST_ALPHA, GL.GL_ONE);

            gl.glActiveTexture(GL.GL_TEXTURE0);
            gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, colorTex.id());

            blendProgram.use();
            blendProgram.setUniform("colorTex", 0);

            RenderingUtils.renderFullscreenQuad(gl, blendProgram);

            gl.glDisable(GL.GL_BLEND);
        }
        
        // final pass (including fog)
        framebuffer.bind(gl);
        
        gl.glDisable(GL.GL_DEPTH_TEST);
        gl.glEnable(GL4.GL_SAMPLE_SHADING);
        gl.glMinSampleShading(1f);
        
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backFbo.getColorAttachment(0).getAttachmentObject());
        gl.glActiveTexture(GL.GL_TEXTURE1);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backFbo.getDepthAttachment().getAttachmentObject());
        gl.glActiveTexture(GL.GL_TEXTURE2);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, blendTex.id());
        gl.glActiveTexture(GL.GL_TEXTURE3);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, transparentDepthFbo.getColorAttachment(0).getAttachmentObject());
        gl.glActiveTexture(GL.GL_TEXTURE4);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, frontFbo.getColorAttachment(0).getAttachmentObject());
        
        finalProgram.use();
        
        GLSLUniformManager.getInstance().setGlobalUniforms(gl, finalProgram);
        
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        finalProgram.setUniform("invWidth", 1f / framebuffer.getWidth());
        finalProgram.setUniform("invHeight", 1f / framebuffer.getHeight());
        finalProgram.setUniform("ortho", camera.isOrtho());
        // set projection uniforms
        finalProgram.setUniform("zNear", camera.getNearPlane());
        finalProgram.setUniform("zFar", camera.getFarPlane());
        if (camera.isOrtho()) {
            // ortho projection
            finalProgram.setUniform("rightNear", camera.getAspect() * camera.getOrthoYdiv2());
            finalProgram.setUniform("topNear", camera.getOrthoYdiv2());
        } else {
            // perspective projection
            float yTan = (float) Math.tan(camera.getFovyRadians() / 2f);
            float xTan = camera.getAspect() * yTan;
            finalProgram.setUniform("rightNear", xTan * camera.getNearPlane());
            finalProgram.setUniform("topNear", yTan * camera.getNearPlane());
        }
        
        finalProgram.setUniform("backColorTex", 0);
        finalProgram.setUniform("backDepthTex", 1);
        finalProgram.setUniform("transparentColorTex", 2);
        finalProgram.setUniform("transparentDepthTex", 3);
        finalProgram.setUniform("frontDepthTex", 4);
        
        RenderingUtils.renderFullscreenQuad(gl, finalProgram);
        
        // unbind textures
        gl.glActiveTexture(GL.GL_TEXTURE4);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        gl.glActiveTexture(GL.GL_TEXTURE3);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        gl.glActiveTexture(GL.GL_TEXTURE2);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        gl.glActiveTexture(GL.GL_TEXTURE1);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        gl.glActiveTexture(GL.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        
        // TODO some construct that will wrap gl.glUseProgram(0)
        gl.glUseProgram(0);
        
        gl.glMinSampleShading(0f);
        gl.glDisable(GL4.GL_SAMPLE_SHADING);
        
        finalizeRendering(gl, framebuffer);
    }
    
    private void renderOpaque(GL2GL3 gl, Collection<? extends Renderable> renderables) {
        // support for debugging
        if (rm.debugIsRenderWireframeEnabled()) {
            gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL4.GL_LINE);
            gl.glLineWidth(RenderingOptionsPanelController.getLineWidthParam());
        }
        // all currently registered renderables are displayed
        for (Renderable renderable : renderables) {
            if (renderable instanceof RenderableStructure) {
                ((RenderableStructure) renderable).renderOpaque(gl);
            }
        }
        // support for debugging
        if (rm.debugIsRenderWireframeEnabled()) {
            gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL4.GL_FILL);
        }
    }

    private void renderTransparent(GL4 gl, Collection<? extends Renderable> renderables,
            int backDepthTex, boolean fogPass) {
        // TODO fix & remove - for jogamp bug workaround
        emptyStrategy.render(gl);
        
        // support for debugging
        if (rm.debugIsRenderWireframeEnabled()) {
            gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL4.GL_LINE);
        }
        
        // all currently registered renderables are displayed
        for (Renderable renderable : renderables) {
            if (renderable instanceof RenderableStructure) {
                ((RenderableStructure) renderable).renderTransparent(gl, backDepthTex, fogPass);
            }
        }
        
        // support for debugging
        if (rm.debugIsRenderWireframeEnabled()) {
            gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL4.GL_FILL);
        }
    }

    private void renderTransparent(GL4 gl, Collection<? extends Renderable> renderables,
            int backDepthTex, int frontDepthTex) {
        // TODO fix & remove - for jogamp bug workaround
        emptyStrategy.render(gl);
        
        // support for debugging
        if (rm.debugIsRenderWireframeEnabled()) {
            gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL4.GL_LINE);
        }
        
        // all currently registered renderables are displayed
        for (Renderable renderable : renderables) {
            if (renderable instanceof RenderableStructure) {
                ((RenderableStructure) renderable).renderTransparent(gl, backDepthTex, frontDepthTex);
            }
        }
        
        // support for debugging
        if (rm.debugIsRenderWireframeEnabled()) {
            gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL4.GL_FILL);
        }
    }
    
    @Override
    public void reshape(GL2GL3 gl2gl3, int width, int height) {
        super.reshape(gl2gl3, width, height);
        
        GL4 gl = gl2gl3.getGL4();
        //gl = new DebugGL4(gl);
        
        GLFactory factory = GLFactory.getInstance(gl);
        
        backFbo.reshape(gl, width, height);
        
        gl.glDeleteTextures(1, new int[] { colorTex.release() }, 0);
        colorTex = factory.genTexture(gl);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, colorTex.id());
        gl.glTexImage2DMultisample(GL4.GL_TEXTURE_2D_MULTISAMPLE, 4, GL.GL_RGBA8, width, height, true);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        
        dpFbos[0].reshape(gl, width, height);
        dpFbos[0].setColorAttachment(gl, 0, AttachmentType.TEXTURE, colorTex.id());
        
        dpFbos[1].reshape(gl, width, height);
        dpFbos[1].setColorAttachment(gl, 0, AttachmentType.TEXTURE, colorTex.id());
        
        gl.glDeleteTextures(1, new int[] { blendTex.release() }, 0);
        blendTex = factory.genTexture(gl);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, blendTex.id());
        gl.glTexImage2DMultisample(GL4.GL_TEXTURE_2D_MULTISAMPLE, 4, GL.GL_RGBA8, width, height, true);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, 0);
        
        blendFbo.reshape(gl, width, height);
        blendFbo.setColorAttachment(gl, 0, AttachmentType.TEXTURE, blendTex.id());
        blendFbo.setDepthAttachment(gl, AttachmentType.TEXTURE, dpFbos[0].getDepthAttachment().getAttachmentObject());
        
        frontFbo.reshape(gl, width, height);
        transparentDepthFbo.reshape(gl, width, height);
    }

    @Override
    public void invalidate() {
        emptyStrategy.invalidate();
        
        blendProgram.invalidate();
        finalProgram.invalidate();
        copyProgram.invalidate();
        
        colorTex = null;
        blendTex = null;
        
        // TODO delete the resources
        //backFbo.invalidate();
        //dpFbos[0].invalidate();
        //dpFbos[1].invalidate();
        //blendFbo.invalidate();
        //frontFbo.invalidate();
        //frontDepthFbo.invalidate();
    }
    
}
