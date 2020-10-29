package cz.caver.renderer.strategy.tunnel;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.utilities.MathUtilities;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.color.strategy.TunnelStructureColoringStrategy;
import com.caversoft.tunnel.model.Tunnel;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.glsl.GLSLUniformManager;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.renderable.RenderableTunnel;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.CullFaceState;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.strategy.TransparentRenderingStrategy;
import cz.caver.renderer.util.levelsetsurf.LSMSurfaceManager;
import cz.caver.renderer.util.levelsetsurf.TunnelIDAnalyzer;
import cz.caver.renderer.util.levelsetsurf.TunnelSurfaceBuffer;
import java.io.IOException;
import javax.vecmath.Matrix4f;
import org.openide.util.Lookup;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TransparentTunnelSurfaceStrategy extends TunnelRenderingStrategy
        implements TransparentRenderingStrategy {
    
    protected LSMSurfaceManager<Tunnel, TunnelSurfaceBuffer> surfaceManager;
    private boolean outerSurface;

    public TransparentTunnelSurfaceStrategy(int subdivision, int smoothness, float probeSize, boolean outerSurface) {
        this(outerSurface);

        surfaceManager = new LSMSurfaceManager<>(LevelSetSurfaceMode.STRUCTURE, subdivision, smoothness, subdivision / 4);
        TunnelIDAnalyzer tunnelIDAnalyzer = new TunnelIDAnalyzer();
        tunnelIDAnalyzer.probeSize = probeSize;
        surfaceManager.setAdapter(tunnelIDAnalyzer);
        
        registerColorable(TunnelColoringGroup.SURFACE, ColoringGlobalType.TUNNEL);
    }

    protected TransparentTunnelSurfaceStrategy(boolean outerSurface) {
        this.outerSurface = outerSurface;
        registerColorable(TunnelColoringGroup.SURFACE, ColoringGlobalType.TUNNEL);
    }
    
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        if (geomBuffer != null) {
            geomBuffer.generateGLBuffers(gl);
        }
    }

    public GeomBuffer getGeomBuffer(Tunnel tunnel) {
        return surfaceManager.getSurface(tunnel);
    }

    @Override
    public void setTunnel(RenderableTunnel renderableTunnel) {
        super.setTunnel(renderableTunnel);
        surfaceManager.setCurrentId(renderableTunnel.getTunnel());
        if (renderableTunnel.isColorDirty(ColoringGlobalType.TUNNEL, this)
                || ((renderableTunnel.isColorDirty(ColoringGlobalType.STRUCTURE, this) && colorProfile.getColoringStrategy() instanceof TunnelStructureColoringStrategy))) {
            recolor(renderableTunnel);
        }
    }

    public void recolor(RenderableTunnel renderableTunnel) {
        surfaceManager.recolor(renderableTunnel.getTunnel());
        renderableTunnel.setColorDirty(ColoringGlobalType.TUNNEL, this, false);
        renderableTunnel.setColorDirty(ColoringGlobalType.STRUCTURE, this, false);
    }

    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        return Effect.newEffectFromGLFX(gl, "/resources/effects/coloredSurface.glfx");
    }

    @Override
    public void render(GL2GL3 gl) {
        if (colorProfile == null) {
            // color profile not computed yet
            return;
        }
        geomBuffer = surfaceManager.getSurface(tunnel);
        if (geomBuffer == null) {
            // surface is not calculated yet
            return;
        }
        if (!geomBuffer.hasGLBuffers()) {
            geomBuffer.generateGLBuffers(gl);
        }
        
        // setup OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();
        
        CullFaceState cfs = rs.setCullFaceEnabled(gl, true);

        // TODO move
        // model matrix of a structure containing the tunnel is used since the
        // coordinates of the tunnel are in space of its structure 
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        RenderableStructure rs2 = rm.getRenderableStructure(renderableTunnel.getTunnel().getStructure());
        Matrix4f model = new Matrix4f(rs2.getTransformation());
        model.transpose();
        GLSLUniformManager.getInstance().setModelMatrix(model);
        
        prepareRendering(gl, BASIC_TECHNIQUE);

        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        gl.glUniform1i(unifLoc, toon ? 1 : 0);

        unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "alpha");
        //gl.glUniform1f(unifLoc, outerSurface ? renderableTunnel.getSurfaceOpacity() : 1);
        gl.glUniform1f(unifLoc, renderableTunnel.getSurfaceOpacity());

        cfs.setMode(gl, GL.GL_FRONT);
        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);

        if (outerSurface) {
            rs.setBlendEnabled(gl, true);
            rs.getBlend().setFunc(gl, GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA);
        }
        cfs.setMode(gl, GL.GL_BACK);
        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);
        
        geomBuffer.unbind();
    }

    @Override
    public void renderTransparent(GL4 gl, int backDepthTex) {
        if (!prepareRenderingImpl(gl, DEPTH_PEELING_TECHNIQUE, 0)) {
            return;
        }

        gl.glActiveTexture(GL4.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);

        int backDepthTexLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "backDepthTex");
        gl.glUniform1i(backDepthTexLoc, 0);

        renderImpl(gl);
    }

    @Override
    public void renderTransparent(GL4 gl, int backDepthTex, int frontDepthTex) {
        if (!prepareRenderingImpl(gl, DEPTH_PEELING_TECHNIQUE, 1)) {
            return;
        }

        gl.glActiveTexture(GL4.GL_TEXTURE0);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);
        gl.glActiveTexture(GL4.GL_TEXTURE1);
        gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, frontDepthTex);

        int backDepthTexLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "backDepthTex");
        gl.glUniform1i(backDepthTexLoc, 0);
        int frontDepthTexLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "frontDepthTex");
        gl.glUniform1i(frontDepthTexLoc, 1);

        renderImpl(gl);
    }

    protected boolean prepareRenderingImpl(GL2GL3 gl, String techniqueName, int pass) {
        geomBuffer = surfaceManager.getSurface(tunnel);
        if (geomBuffer == null) {
            // surface is not yet calculated.
            return false;
        }
        if (!geomBuffer.hasGLBuffers()) {
            geomBuffer.generateGLBuffers(gl);
        }
        
        // TODO move
        // model matrix of a structure containing the tunnel is used since the
        // coordinates of the tunnel are in space of its structure 
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        RenderableStructure rs = rm.getRenderableStructure(renderableTunnel.getTunnel().getStructure());
        Matrix4f model = new Matrix4f(rs.getTransformation());
        model.transpose();
        GLSLUniformManager.getInstance().setModelMatrix(model);
        
        prepareRendering(gl, techniqueName, pass);
        return true;
    }

    private void renderImpl(GL2GL3 gl) {
        // setup OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.getRenderState();
        
        rs.setCullFaceEnabled(gl, false);

        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");
        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
        gl.glUniform1i(unifLoc, toon ? 1 : 0);

        unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "alpha");
        gl.glUniform1f(unifLoc, MathUtilities.sqrt(renderableTunnel.getSurfaceOpacity()));

        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);
        
        geomBuffer.unbind();
    }

    /**
     * Deletes buffers and sets the gl to null.
     */
    @Override
    public void invalidateGeomBuffers() {
        for (ColoredVertexBuffer buffers : surfaceManager.getAllBuffers()) {
            if (buffers != null) {
                buffers.invalidateGLBuffers();
            }
        }
    }

    @Override
    public void removeTunnel(RenderableTunnel renderableTunnel) {
        surfaceManager.refreshSurface(renderableTunnel.getTunnel());
    }

}
