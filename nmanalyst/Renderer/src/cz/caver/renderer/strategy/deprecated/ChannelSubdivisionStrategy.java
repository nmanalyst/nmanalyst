package cz.caver.renderer.strategy.deprecated;

import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import cz.caver.renderer.buffer.AtomColoredVertexBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableTunnel;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;

/**
 * Strategy for channel surface rendering using the loop subdivision method.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class ChannelSubdivisionStrategy extends TunnelRenderingStrategy {

    /**
     * Map of computed channels and their geomBuffers.
     */
    private Map<RenderableTunnel, AtomColoredVertexBuffer> geomBufferMap;
    /**
     * True if channel displayed by the set of points.
     */
    private boolean drawAsPoints = false;

    /**
     * Strategy for rendering channels using subdivision method.
     *
     * @param drawAsPoints true if channel visualized as a set of points, false
     * if visualized as a solid surface
     */
    public ChannelSubdivisionStrategy(boolean drawAsPoints) {
        geomBufferMap = new HashMap<>();
        this.drawAsPoints = drawAsPoints;
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
    }

    /**
     * Attaches the proper shaders for subdivided channel rendering.
     *
     * @param gl OpenGl gl
     */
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

    public void recolor(RenderableTunnel renderableChannel) {
        if (geomBufferMap.containsKey(renderableChannel)) {
            //geomBufferMap.get(renderableChannel).recolor(renderableChannel.getTunnel().getColorProfile());
            // FIXME use color controller and color profile
//            geomBufferMap.get(renderableChannel).recolor(renderableChannel.getTunnel().getColor());
        }
    }

    /**
     * Rendering of batches of triangles (or points if drawAsPoints is true).
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        gl.glPointSize(4.0f);
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glEnableClientState(GL2.GL_COLOR_ARRAY);
//
//        prepareRendering(gl);
//
//        AtomColoredVertexBuffer buffers = getGeomBuffer(renderableTunnel, gl);
//        //buffers.recolor(tunnel.getColorProfile());
//        buffers.recolor(tunnel.getColor());
//        buffers.employGLBuffers(employNormals);
//        gl.glColor3f(tunnel.getColor().getR(), tunnel.getColor().getG(), tunnel.getColor().getB());
//        if (!drawAsPoints) {
//            gl.glEnable(GL2.GL_BLEND);
//            gl.glEnable(GL2.GL_POINT_SMOOTH);
//            gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE_MINUS_SRC_ALPHA);
//
//            //gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_LINE);
//            gl.glDrawElements(GL2.GL_TRIANGLES, buffers.getFacetsCount() * 3,
//                    GL2.GL_UNSIGNED_INT, 0);
//            gl.glDisable(GL2.GL_POINT_SMOOTH);
//            gl.glDisable(GL2.GL_BLEND);
//        } else {
//            gl.glDrawArrays(GL2.GL_POINTS, 0, buffers.getVerticesCount());
//        }
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glDisableClientState(GL2.GL_COLOR_ARRAY);
    }

    /**
     * Deletes buffers and sets the gl to null.
     */
    @Override
    public void invalidateGeomBuffers() {
        for (GeomBuffer buffer : geomBufferMap.values()) {
            buffer.invalidateGLBuffers();
        }
    }

    /**
     * Returns the geomBuffers attached to given channel.
     *
     * @param channel
     * @param gl OpenGL gl
     * @return geomBuffers of given channel
     */
    private AtomColoredVertexBuffer getGeomBuffer(RenderableTunnel channel, GL2 gl) {
        AtomColoredVertexBuffer result = geomBufferMap.get(channel);
        if (result == null) {
            result = new AtomColoredVertexBuffer(channel.getMesh());
            geomBufferMap.put(channel, result);
            recolor(channel);
            result.generateGLBuffers(gl);
        } else if (!result.hasGLBuffers()) {
            result.generateGLBuffers(gl);
        }
        return result;
    }

    @Override
    public void removeTunnel(RenderableTunnel renderableChannel) {
        AtomColoredVertexBuffer buf = geomBufferMap.get(renderableChannel);
        if (buf != null) {
            buf.invalidateAndDeleteGLBuffers();
        }
        geomBufferMap.remove(renderableChannel);
    }
}
