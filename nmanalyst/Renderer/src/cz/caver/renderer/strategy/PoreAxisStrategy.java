package cz.caver.renderer.strategy;

import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import cz.caver.controller.settings.SettingsController;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.LineBatch;
import cz.caver.renderer.buffer.LineBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering lines.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PoreAxisStrategy extends StructureRenderingStrategy implements StructureListener {

    /**
     * Size of one batch.
     */
    private int batchSize;
    private int defaultBatchSize;
    /**
     * Object of line batch for rendering.
     */
    private LineBatch lineBatch;
    /**
     * Frustum for lines culling.
     */
    //Frustum frustum;
    /**
     * Vector of line direction. Used for frustum culling.
     */
    //private Vector3f direction = new Vector3f();
    private int linesPerBatch;
    private DisplayManager displayManager;
    private Map<Structure, List<Vector4f>> points = new HashMap<>();
    private Map<Structure, List<Color>> colors = new HashMap<>();
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);

    /**
     * Strategy for rendering lines.
     *
     * @param linesPerBatch
     */
    public PoreAxisStrategy(int linesPerBatch) {
        if (linesPerBatch < 6) {
            throw new IllegalArgumentException("Double bonds require at least 6 lines per batch");
        }

        this.defaultBatchSize = linesPerBatch * 2;
        this.linesPerBatch = linesPerBatch;
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        structureController.addStructureListener(this);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new LineBuffer(linesPerBatch);
        geomBuffer.generateGLBuffers(gl);
    }
    
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        // ========================================================
        if (lineBatch == null) {
            IntBuffer buff = IntBuffer.allocate(1);
            gl.glGetIntegerv(GL2GL3.GL_MAX_VERTEX_UNIFORM_VECTORS, buff);
            batchSize = Math.max(this.defaultBatchSize, buff.get(0) / 2 - 20); // in shaders, there are 4 arrays + several vec3 variables
            lineBatch = new LineBatch(batchSize);
        }
        // ========================================================

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/line.vert",
                "/resources/shaders/line.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getProgram(gl);
    }

    public void clear(Structure structure) {
        if (points.containsKey(structure)) {
            points.get(structure).clear();
        }
        if (colors.containsKey(structure)) {
            colors.get(structure).clear();
        }
    }

    public void addPoint(Structure structure, Vector4f point, Color color) {
        if (!points.containsKey(structure)) {
            points.put(structure, new ArrayList<Vector4f>());
        }
        points.get(structure).add(point);
        if (!colors.containsKey(structure)) {
            colors.put(structure, new ArrayList<Color>());
        }
        colors.get(structure).add(color);
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        if (!points.containsKey(structure)) {
            return;
        }
        
        prepareRendering(gl);

        SettingsController sc = Lookup.getDefault().lookup(SettingsController.class);
        boolean interpEnabled = sc.isInterpolatedBondsVisualizationEnabled();
        
        GLSLProgram program = getProgram();
        program.setUniform("interpolationEnabled", interpEnabled);
        
        lineBatch.clearBatch();    

        //frustum = new Frustum();
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Matrix4f cr = new Matrix4f(renderableStructure.getRotation());
        cr.mul(camera.getRotationMatrix());
        Matrix4f icr = new Matrix4f(cr);
        icr.transpose();

        gl.glLineWidth(2f);

        List<Vector4f> structurePoints = points.get(structure);
        for (int i = 0; i < structurePoints.size() - 1; i += 2) {
            try {
                Vector3f v1 = new Vector3f(structurePoints.get(i).x, structurePoints.get(i).y, structurePoints.get(i).z);
                Vector3f v2 = new Vector3f(structurePoints.get(i + 1).x, structurePoints.get(i + 1).y, structurePoints.get(i + 1).z);
                lineBatch.add(v1, v2, colors.get(structure).get(i / 2));
            } catch (BatchOverflowException ex) {
                System.err.println("Batch overflowed:" + ex.getMessage());
            }
        }

        // render last batch - if there is something to render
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

    @Override
    public void structureAdded(StructureEvent e) {
        // no reaction
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        points.remove(e.getStructure());
        colors.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // no reaction
    }
    
}
