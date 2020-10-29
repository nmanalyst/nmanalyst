package cz.caver.renderer.strategy.deprecated;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.color.strategy.TunnelStructureColoringStrategy;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableTunnel;
import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import cz.caver.renderer.util.levelsetsurf.LSMSurfaceManager;
import cz.caver.renderer.util.levelsetsurf.TunnelIDAnalyzer;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.util.levelsetsurf.TunnelSurfaceBuffer;

/**
 * Strategy for rendering tunnel's surface.
 *
 * @author Matúš
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class TunnelSurfaceStrategy extends TunnelRenderingStrategy {

    protected LSMSurfaceManager<Tunnel, TunnelSurfaceBuffer> surfaceManager;
    private boolean outerSurface;

    public TunnelSurfaceStrategy(int subdivision, int smoothness, float probeSize, final boolean outerSurface) {
        this(outerSurface);

        surfaceManager = new LSMSurfaceManager<>(LevelSetSurfaceMode.STRUCTURE, subdivision, smoothness, subdivision / 4);
        TunnelIDAnalyzer tunnelIDAnalyzer = new TunnelIDAnalyzer();
        tunnelIDAnalyzer.probeSize = probeSize;
        surfaceManager.setAdapter(tunnelIDAnalyzer);
        registerColorable(TunnelColoringGroup.SURFACE, ColoringGlobalType.TUNNEL);
    }

    public LSMSurfaceManager<Tunnel, TunnelSurfaceBuffer> getSurfaceManager() {
        return surfaceManager;
    }

    protected TunnelSurfaceStrategy(final boolean outerSurface) {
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
                || (renderableTunnel.isColorDirty(ColoringGlobalType.STRUCTURE, this) && colorProfile.getColoringStrategy() instanceof TunnelStructureColoringStrategy)) {
            recolor(renderableTunnel);
        }
    }

    public void recolor(RenderableTunnel renderableTunnel) {
        surfaceManager.recolor(renderableTunnel.getTunnel());
        renderableTunnel.setColorDirty(ColoringGlobalType.TUNNEL, this, false);
        renderableTunnel.setColorDirty(ColoringGlobalType.STRUCTURE, this, false);
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/coloredSurface.vert",
                "/resources/shaders/coloredSurface.frag");
        
        return pg.getProgram(gl);
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        if (colorProfile == null) {
//            // color profile not computed yet
//            return;
//        }
//        geomBuffer = surfaceManager.getSurface(tunnel);
//        if (geomBuffer == null) {
//            // surface is not yet calculated.
//            return;
//        }
//        if (!geomBuffer.hasGLBuffers()) {
//            geomBuffer.generateGLBuffers(gl);
//        }
//
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_COLOR_ARRAY);
//        gl.glEnable(GL2.GL_CULL_FACE);
//        gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE_MINUS_SRC_ALPHA);
//
//        super.prepareRendering(gl);
//
//        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");
//        boolean toon = RenderingOptionsPanelController.isToonShadingEnabled();
//        gl.glUniform1i(unifLoc, toon ? 1 : 0);
//
//        unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "alpha");
//        gl.glUniform1f(unifLoc, outerSurface ? renderableTunnel.getSurfaceOpacity() : 1);
//
//        gl.glCullFace(GL2.GL_FRONT);
//        gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
//
//        if (outerSurface) {
//            gl.glEnable(GL2.GL_BLEND);
//        }
//        gl.glCullFace(GL2.GL_BACK);
//        gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glDisableClientState(GL2.GL_COLOR_ARRAY);
//        gl.glDisable(GL2.GL_BLEND);
//        gl.glDisable(GL2.GL_CULL_FACE);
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
