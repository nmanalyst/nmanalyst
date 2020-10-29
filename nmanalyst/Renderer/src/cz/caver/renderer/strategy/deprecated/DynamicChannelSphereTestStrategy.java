package cz.caver.renderer.strategy.deprecated;

import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.batch.ChannelSphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 * Strategy for rendering a channel as a set of spheres.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class DynamicChannelSphereTestStrategy extends StructureRenderingStrategy {

    /**
     * Number of division steps.
     */
    private int divSteps;
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Object of sphere batch for rendering.
     */
    private ChannelSphereBatch channelBatch;
    private float prevFrame = -1;
    private List<Vector4f> channelSpheres;

    /**
     * Strategy for rendering spheres of given division steps.
     *
     * @param divSteps Number of divisions of sphere.
     * @param batchSize Size of one batch.
     */
    public DynamicChannelSphereTestStrategy(int divSteps, int batchSize) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
    }

    /**
     * Generates buffer for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new SphereBuffer(divSteps, batchSize);
        geomBuffer.generateGLBuffers(gl);
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/channelSphere.vert",
                "/resources/shaders/channelSphere.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getProgram(gl);
    }

    /**
     * Rendering of batches of spheres.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//
//        super.prepareRendering(gl);
//
//        SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class);
//
//        channelBatch = new ChannelSphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize);
//        float currFrame = structure.getCurrentFrame();
//        if (currFrame != prevFrame) { // new key frame
//            TunnelSnapshot c1 = DynamicTunnelLoader.loadTestFrame((int) currFrame, 0, structure);
//            TunnelSnapshot c2 = DynamicTunnelLoader.loadTestFrame((int) (currFrame + 1) % structure.getSnapshotCount(), 0, structure);
//            TunnelSnapshot c0 = DynamicTunnelLoader.loadTestFrame((int) (currFrame + structure.getSnapshotCount() - 1) % structure.getSnapshotCount(), 0, structure);
//            TunnelSnapshot c3 = DynamicTunnelLoader.loadTestFrame((int) (currFrame + 2) % structure.getSnapshotCount(), 0, structure);
//            List<Gate>[] gates = new List[4];
//            gates[0] = c0.getGates();
//            gates[1] = c1.getGates();
//            gates[2] = c2.getGates();
//            gates[3] = c3.getGates();
//            channelSpheres = TunnelSpheresInterpolation.cubicInterpolateGates(
//                    gates, structure.getAtoms(), currFrame - (int) currFrame);
//        }
//        prevFrame = currFrame;
//        for (int i = 0; i < channelSpheres.size(); i++) {
//            if (channelBatch.isFull()) {
//                renderBatch(gl);
//            }
//            try {
//                channelBatch.add(channelSpheres.get(i), new Color(0, 0.75f, 0));
//            } catch (BatchOverflowException ex) {
//                System.err.println("Batch overflowed: " + ex.getMessage());
//            }
//        }
//
//
//        // render last batch - if there is something to render
//        if (!channelBatch.isEmpty()) {
//            renderBatch(gl);
//        }
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2 gl) {
        channelBatch.renderBatch(gl);
        channelBatch.clearBatch();
    }
}
