package cz.caver.renderer.strategy.tunnel;

import com.caversoft.clipplane.ClipPlane;
import com.caversoft.clipplane.ClipPlaneManager;
import com.caversoft.clipplane.NearPlane;
import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.utilities.MatrixConverter;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.batch.ChannelSphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.tunnel.visualization.TunnelSpheresInterpolation;
import cz.caver.renderer.util.HighlightManager;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering a channel as a set of spheres.
 */
public class TunnelSphereStrategy extends TunnelRenderingStrategy {

    /**
     * Clip plane manager.
     */
    private ClipPlaneManager clipPlaneManager = Lookup.getDefault().lookup(ClipPlaneManager.class);
    /**
     * Pick manager.
     */
    private HighlightManager highlightManager;
    /**
     * Number of division steps.
     */
    private int divSteps;
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Tunnel spheres batch.
     */
    private ChannelSphereBatch sphereBatch;
    /**
     * Color addition of the highlighted atoms.
     */
    private float highlightedColorAdd;

    /**
     * Strategy for rendering spheres of given division steps.
     *
     * @param divEps Threshold for merging adjacent vertices.
     * @param divSteps Number of divisions of sphere.
     * @param batchSize Size of one batch.
     */
    public TunnelSphereStrategy(int divSteps, int batchSize, float highlightedColorAdd) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
        this.highlightedColorAdd = highlightedColorAdd;

        registerColorable(TunnelColoringGroup.SPHERES_AND_CENTERLINE, ColoringGlobalType.TUNNEL);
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

    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        Map<String, String> batchSizeParam = new HashMap<>();
        batchSizeParam.put("batchSize", Integer.toString(batchSize));

        Map<String, Map<String, String>> parameters = new HashMap<>();
        parameters.put("SphereProgram", batchSizeParam);
        parameters.put("SpherePatchProgram", batchSizeParam);

        return Effect.newEffectFromGLFX(gl, "/resources/effects/tunnelSpheres.glfx", parameters);
    }

    /**
     * Rendering of batches of spheres.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        if (colorProfile == null) {
            // color profile not computed yet
            return;
        }

        // get highlight manager lazily
        // FIXME strategy instance is created within constructor of RenderManager
        if (highlightManager == null) {
            highlightManager = Lookup.getDefault().lookup(HighlightManager.class);
        }

        // interpolate spheres
        List<List<Vector4f>> interpolated = TunnelSpheresInterpolation.calculateInterpolation(tunnel);
        if (interpolated == null) {
            return;
        }
        List<Vector4f> spheres = interpolated.stream()
                .flatMap(s -> s.stream())
                .collect(Collectors.toList());

        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setCullFaceEnabled(gl, false);

        // setup rendering of tunnel spheres
        prepareRendering(gl, 0);

        sphereBatch = new ChannelSphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize);

        // render all spheres
        renderSpheres(gl, spheres, null, null);

        // render sphere patches
        Camera camera = DisplayManager.getDefault().getCamera(DisplayType.DEFAULT);
        RenderableStructure structure = renderableTunnel.getRenderableStructure();

        // setup rendering of tunnel sphere patches (intersected spheres)
        prepareRendering(gl, 1);

        GLSLProgram program = GLSLUsableProgram.getCurrent();

        int cpLoc = program.getUniformLocation("clipPlane");
        int dLoc = program.getUniformLocation("zeroDepth");
        int mLoc = program.getUniformLocation("modelMatrix");
        int vLoc = program.getUniformLocation("viewMatrix");

        gl.glUniformMatrix4fv(mLoc, 1, false, MatrixConverter.toFloatArray(structure.getTransformation()), 0);
        gl.glUniformMatrix4fv(vLoc, 1, false, MatrixConverter.toFloatArray(camera.getMatrix()), 0);

        Matrix4f modelMatrix = new Matrix4f(structure.getTransformation());
        modelMatrix.transpose(); // TODO remove when MatrixConverter bug fixed

        // render patches on near plane
        NearPlane nearPlane = clipPlaneManager.getNearPlane(structure.getStructure());
        gl.glUniform1f(dLoc, .001f);
        gl.glUniform4fv(cpLoc, 1, nearPlane.getEquation4f(), 0);
        gl.glUniformMatrix4fv(vLoc, 1, false, MatrixConverter.toFloatArray(camera.getMatrix()), 0);
        renderSpheres(gl, spheres, modelMatrix, nearPlane.getEquation());

        // render patches on other planes
        List<ClipPlane> clipPlanes = clipPlaneManager.getEnabledClipPlanes(structure.getStructure());
        gl.glUniform1f(dLoc, 1);
        for (ClipPlane cp : clipPlanes) {
            if (!cp.isClipTunnels()) {
                continue;
            }

            rs.setClipDistanceEnabled(gl, cp.getId(), false);

            gl.glUniform4fv(cpLoc, 1, cp.getEquation4f(), 0);
            gl.glUniformMatrix4fv(vLoc, 1, false, MatrixConverter.toFloatArray(camera.getMatrix()), 0);
            renderSpheres(gl, spheres, modelMatrix, cp.getEquation());

            rs.setClipDistanceEnabled(gl, cp.getId(), true);
        }

        geomBuffer.unbind();
    }

    private void renderSpheres(GL2GL3 gl, List<Vector4f> spheres, Matrix4f modelMatrix, Vector4f cpEq) {
        Point3f pos = new Point3f();
        boolean highlight = modelMatrix == null;

        for (int i = 0; i < spheres.size(); i++) {
            if (sphereBatch.isFull()) {
                renderBatch(gl);
            }

            Vector4f sphere = spheres.get(i);
            Color color = colorProfile.getColor(sphere, tunnel);

            // render colliding spheres only when requested
            if (modelMatrix != null && cpEq != null) {
                pos.set(sphere.x, sphere.y, sphere.z);
                modelMatrix.transform(pos);

                // skip non-colliding spheres
                if (!(Math.abs(cpEq.x * pos.x
                        + cpEq.y * pos.y
                        + cpEq.z * pos.z
                        + cpEq.w) < sphere.w)) {
                    continue;
                }
            }

            if (highlight && highlightManager.isEnabled()
                    && highlightManager.getHighlightedTunnel() != null
                    && highlightManager.getHighlightedTunnel().equals(tunnel)) {

                int sphereIdx = highlightManager.getHighlightedTunnelSphere();
                if (sphereIdx == -1) {
                    // the whole tunnel is highlighted
                    sphereBatch.add(sphere, Color.addColor(color, highlightedColorAdd));
                } else if (sphereIdx == i) {
                    // only one sphere is highlighted
                    highlightManager.getHighlightedSphereList().add(i); /// TODO
                    sphereBatch.add(sphere, Color.addColor(color, highlightedColorAdd));
                } else {
                    sphereBatch.add(sphere, color);
                }
            } else if (highlightManager.getHighlightedSphereList().contains(i)) {
                sphereBatch.add(sphere, Color.addColor(color, highlightedColorAdd));
            } else {
                sphereBatch.add(sphere, color);
            }
        }

        // render last batch - if there is something to render
        if (!sphereBatch.isEmpty()) {
            renderBatch(gl);
        }
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl) {
        sphereBatch.renderBatch(gl);
        sphereBatch.clearBatch();
    }

}
