package cz.caver.renderer.strategy.tunnel;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.math.Interpolation;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.jogamp.opengl.GL;
import cz.caver.renderer.tunnel.visualization.TunnelSpheresInterpolation;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.ChannelLineBatch;
import cz.caver.renderer.buffer.LineBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableTunnel;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Strategy for rendering channel centerline.
 */
public class TunnelCenterlineStrategy extends TunnelRenderingStrategy {

    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Object of line batch for rendering.
     */
    private ChannelLineBatch lineBatch;
    /**
     * Frustum for lines culling.
     */
    //Frustum frustum;
    /**
     * Vector of line direction. Used for frustum culling.
     */
    //private Vector3f direction = new Vector3f();
    private int linesPerBatch;
    /**
     * Defines the smoothnes of the transition between two lines.
     */
    private static final int subLevel = 3;
    /**
     * If set to true, all snapshots of the tunnel will be displayed in static
     * scene.
     */
    private boolean clustering = true;
    /**
     * Interpolated points of the tunnel.
     */
    private HashMap<Tunnel, List<LinkedHashMap<Vector3f, Color>>> tunnelCurves = new HashMap<>();

    /**
     * Strategy for rendering lines.
     *
     * @param length length of the line.
     * @param batchSize Size of one batch.
     */
    public TunnelCenterlineStrategy(int linesPerBatch, boolean clustering) {
        this.batchSize = -1; //linesPerBatch * 2;
        this.linesPerBatch = linesPerBatch;
        this.clustering = clustering;
        registerColorable(TunnelColoringGroup.SPHERES_AND_CENTERLINE, ColoringGlobalType.TUNNEL);
    }

    /**
     * Generates buffer for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new LineBuffer(linesPerBatch);
        geomBuffer.generateGLBuffers(gl);
    }

    /**
     * Attaches the proper shaders for lines rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        // estimation of the size of the buffer
        if (batchSize == -1) {
            IntBuffer b = IntBuffer.allocate(1);
            gl.glGetIntegerv(GL2GL3.GL_MAX_VERTEX_UNIFORM_VECTORS, b);
            this.batchSize = b.get(0) / 2 - 10;
            this.linesPerBatch = this.batchSize / 2;
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/line.vert",
                "/resources/shaders/line.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getProgram(gl);
    }

    @Override
    public void setTunnel(RenderableTunnel renderableTunnel) {
        super.setTunnel(renderableTunnel);
        if (renderableTunnel.isColorDirty(ColoringGlobalType.TUNNEL, this)) {
            tunnelCurves.remove(tunnel);
        }
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        List<List<Vector4f>> resultSpheres = null;
        if (clustering) {
            if (!tunnelCurves.containsKey(tunnel) || tunnel.getTunnelSnapshots().size() != tunnelCurves.get(tunnel).size()) {
                resultSpheres = new ArrayList<>();
                for (TunnelSnapshot snapshot : tunnel.getTunnelSnapshots()) {
                    resultSpheres.add(snapshot.getSpheres());
                }

                if (resultSpheres.isEmpty()) {
                    return;
                }

                List<LinkedHashMap<Vector3f, Color>> curves = new ArrayList<>();
                for (List<Vector4f> spheres : resultSpheres) {
                    if (!spheres.isEmpty()) {
                        curves.add(createCurve(spheres));
                    }
                }
                tunnelCurves.put(tunnel, curves);
            }

        } else {
            resultSpheres = TunnelSpheresInterpolation.calculateInterpolation(tunnel);
            if (resultSpheres == null || resultSpheres.isEmpty()) {
                return;
            }

            List<LinkedHashMap<Vector3f, Color>> curves = new ArrayList<>();
            for (List<Vector4f> spheres : resultSpheres) {
                if (!spheres.isEmpty()) {
                    curves.add(createCurve(spheres));
                }
            }
            tunnelCurves.put(tunnel, curves);
        }

        gl.glDisable(GL.GL_CULL_FACE);

        prepareRendering(gl);
        
        lineBatch = new ChannelLineBatch(batchSize);
        List<LinkedHashMap<Vector3f, Color>> curves = tunnelCurves.get(tunnel);

        for (int i = 0; i < curves.size(); i++) {
            Set<Map.Entry<Vector3f, Color>> points = curves.get(i).entrySet();
            Iterator<Map.Entry<Vector3f, Color>> iterator = points.iterator();
            if (points.isEmpty()) {
                continue;
            }
            // get last
            Map.Entry<Vector3f, Color> last = iterator.next();
            while (iterator.hasNext()) {
                Map.Entry<Vector3f, Color> current = iterator.next();
                if (lineBatch.isFull()) {
                    renderBatch(gl);
                }
                try {
                    lineBatch.add(last.getKey(), current.getKey(), last.getValue());
                } catch (BatchOverflowException ex) {
                    System.err.println("Batch overflowed: " + ex.getMessage());
                }
                last = current;
            }
        }

        /**
         * Render last batch - if there is something to render.
         */
        if (!lineBatch.isEmpty()) {
            renderBatch(gl);
        }
        
        geomBuffer.unbind();
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl) {
        lineBatch.renderBatch(gl);
        lineBatch.clearBatch();
    }

    private LinkedHashMap<Vector3f, Color> createCurve(List<Vector4f> tunnelSpheres) {
        Vector3f first, second, third, fourth;
        Color cFirst, cSecond;
        List<Vector4f> spheresCopy = new ArrayList<>();
        LinkedHashMap<Vector3f, Color> curve = new LinkedHashMap<>();
        // because of hermit interpolation, first and las points has to be inserted twice
        spheresCopy.add(tunnelSpheres.get(0));
        spheresCopy.addAll(tunnelSpheres);
        spheresCopy.add(tunnelSpheres.get(tunnelSpheres.size() - 1));
        spheresCopy.add(tunnelSpheres.get(tunnelSpheres.size() - 1));
        for (int i = 0; i < spheresCopy.size() - 3; i++) {
            first = new Vector3f(spheresCopy.get(i).x, spheresCopy.get(i).y, spheresCopy.get(i).z);
            second = new Vector3f(spheresCopy.get(i + 1).x, spheresCopy.get(i + 1).y, spheresCopy.get(i + 1).z);
            third = new Vector3f(spheresCopy.get(i + 2).x, spheresCopy.get(i + 2).y, spheresCopy.get(i + 2).z);
            fourth = new Vector3f(spheresCopy.get(i + 3).x, spheresCopy.get(i + 3).y, spheresCopy.get(i + 3).z);

            cFirst = colorProfile.getColor(spheresCopy.get(i + 1), tunnel);
            cSecond = colorProfile.getColor(spheresCopy.get(i + 2), tunnel);

            for (int j = 0; j < subLevel; j++) {
                float coef = j / (float) subLevel;
                Vector3f vec = Interpolation.hermitInterpolate(second, third, first, fourth, coef);
                curve.put(vec, Color.interpolate(cFirst, cSecond, coef));
            }
        }
        return curve;
    }
    
}
