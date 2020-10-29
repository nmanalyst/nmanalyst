package cz.caver.renderer.strategy.deprecated;

import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.controller.algorithm.surface.SurfaceBuilder;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering channel's reduced surface.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class ChannelReducedSurfaceStrategy extends TunnelRenderingStrategy {

    /**
     * Map of channel IDs and their attached geomBuffer.
     */
    private Map<Integer, GeomBuffer> geomBufferMap;
    /**
     * Radius of the rolling probe.
     */
    private float probeRadius;
    /**
     * Surface resolution.
     */
    private float resolution;
    private int minSpherePatchSegments;
    /**
     * For setting the depth bias.
     */
    private int biasUniformColorLocation;

    /**
     * Strategy for surface rendering.
     *
     * @param probeRadius radius of the probe
     * @param resolution surface resolution
     * @param minSpherePatchSegments
     */
    public ChannelReducedSurfaceStrategy(float probeRadius, float resolution, int minSpherePatchSegments) {
        if (probeRadius <= 0.0f) {
            throw new IllegalArgumentException("Parameter [probeRadius] is negative or zero.");
        }
        if (resolution <= 0.0f) {
            throw new IllegalArgumentException("Parameter [resolution] is negative or zero.");
        }
        if (minSpherePatchSegments <= 0) {
            throw new IllegalArgumentException("Parameter [minSpherePatchSegments] is negative or zero.");
        }
        geomBufferMap = new HashMap<>();
        this.probeRadius = probeRadius;
        this.resolution = resolution;
        this.minSpherePatchSegments = minSpherePatchSegments;
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
    }

    /**
     * Attaches the proper shaders for surface rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator programGenerator = new GLSLProgramGenerator("/resources/shaders/surface.vert", "/resources/shaders/surface.frag");
        programGenerator.addParameter("COLOR", "");
        programGenerator.addParameter("BIAS", "");
        
        GLSLProgram program = programGenerator.getProgram(gl);
        biasUniformColorLocation = program.getUniformLocation("bias");
        
        return program;
    }

    /**
     * Rendering of batches for surface.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//
//        prepareRendering(gl);
//
//        gl.glUniform1f(biasUniformColorLocation, (float) tunnel.getInternalId());
//        gl.glColor3f(tunnel.getColor().getR(), tunnel.getColor().getG(), tunnel.getColor().getB());
//        GeomBuffer buffer = getGeomBuffers(tunnel, gl);
//        buffer.employGLBuffers(employNormals);
//        gl.glDrawElements(GL2.GL_TRIANGLES, buffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
//        //gl.glDrawArrays(GL2.GL_POINTS, 0, buffers.getVerticesCount());
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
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
     * Returns the set of geomBuffers attached to given channel.
     *
     * @param channel channel of interest
     * @param gl OpenGL gl
     * @return GeomBuffer for given channel
     */
    private GeomBuffer getGeomBuffers(Tunnel channel, GL2 gl) {
        int channelID = channel.getInternalId();
        GeomBuffer result = geomBufferMap.get(channelID);
        if (result == null) {
            SurfaceBuilder surfaceBuilder = Lookup.getDefault().lookup(SurfaceBuilder.class);

            surfaceBuilder.cleanAtomSpheres();

            SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class);
            List<Vector4f> channelSpheres = channel.getTunnelsInSnapshot(0).get(0).getSpheres(settingsController.getChannelSphereRadiusLimit());
            for (int i = 0; i < channelSpheres.size(); i++) {
                surfaceBuilder.addAtomSphere(channelSpheres.get(i).x, channelSpheres.get(i).y, channelSpheres.get(i).z, channelSpheres.get(i).w);
            }

            surfaceBuilder.build(probeRadius, resolution, minSpherePatchSegments, false);
            result = new DefaultGeomBuffer(surfaceBuilder.getVerts(), surfaceBuilder.getNormals(), surfaceBuilder.getIndices());
            result.generateGLBuffers(gl);
            geomBufferMap.put(channelID, result);
        } else if (!result.hasGLBuffers()) {
            result.generateGLBuffers(gl);
        }
        return result;
    }
    
}
