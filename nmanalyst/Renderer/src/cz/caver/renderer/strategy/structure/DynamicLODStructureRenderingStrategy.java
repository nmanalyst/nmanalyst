package cz.caver.renderer.strategy.structure;

import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingQuality;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Framework to provide possibility of rendering in multiple levels of detail
 * to structure rendering strategies.
 */
public abstract class DynamicLODStructureRenderingStrategy extends StructureRenderingStrategy {
    
    protected final int lodLevels;
    protected int[] lodDistThresholds;
    protected final int[] lodDistThresholdsNormal;
    protected final int[] lodDistThresholdsHigh;
    
    private GeomBuffer[] geomBuffers = null;
    private Vector3f camPos;
    
    private DisplayManager displayManager;

    /**
     * See {@link #DynamicLODStructureRenderingStrategy(int, int[], int[])}.
     * @param lodLevels
     * @param lodDistThresholds
     * @deprecated Use
     * {@link #DynamicLODStructureRenderingStrategy(int, int[], int[])} instead.
     */
    @Deprecated
    public DynamicLODStructureRenderingStrategy(int lodLevels, int[] lodDistThresholds) {
        this(lodLevels, lodDistThresholds, lodDistThresholds);
    }
    
    /**
     * @param lodLevels number of levels of detail. (1 = dynamic LOD disabled)
     * 
     * @param lodDistThresholdsNQ distance thresholds to determine, when to
     * switch to lower level of detail. Size of the array must be
     * {@code lodLevels - 1}. Used for normal quality rendering.
     * 
     * @param lodDistThresholdsHQ distance thresholds to determine, when to
     * switch to lower level of detail. Size of the array must be
     * {@code lodLevels - 1}. Used for high quality rendering.
     */
    public DynamicLODStructureRenderingStrategy(int lodLevels, int[] lodDistThresholdsNQ, int[] lodDistThresholdsHQ) {
        this.lodLevels = lodLevels;
        this.lodDistThresholdsNormal = new int[lodLevels];
        this.lodDistThresholdsHigh = new int[lodLevels];
        for (int i = 0; i < lodLevels-1; i++) {
            this.lodDistThresholdsNormal[i] = lodDistThresholdsNQ[i] * lodDistThresholdsNQ[i];
            this.lodDistThresholdsHigh[i] = lodDistThresholdsHQ[i] * lodDistThresholdsHQ[i];
        }
        // set rendering quality to NORMAL
        this.lodDistThresholds = lodDistThresholdsNormal;
        // get display manager
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
    }
    
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        // method is called repeatedly by AbstractRenderingStrategy since its
        // geomBuffer property is null
        if (geomBuffers == null) {
            geomBuffers = new GeomBuffer[lodLevels];
            for (int i = 0; i < lodLevels; i++) {
                geomBuffers[i] = createGeomBuffer(i);
                geomBuffers[i].generateGLBuffers(gl);
            }
        }
    }
    
    /**
     * Override this method to provide various geomBuffers for various levels
     * of detail.
     * 
     * @param level Level of detail of provided buffer.
     * @return Corresponding geom buffer.
     */
    protected abstract GeomBuffer createGeomBuffer(int level);
    
    protected GeomBuffer getGeomBuffer(int level) {
        return geomBuffers[level];
    }

    /**
     * Generates geom buffers and shaders if they weren't already generated.
     * Warning: buffers are not employed in this method as usually because 
     * different geomBuffers are required for different objects! Use
     * {@link #bindBuffer} before rendering of each rendering.
     * 
     * Binds only program. The buffers have to be bound extending strategies
     * before rendering.
     * 
     * @param gl 
     */
    @Override
    public void prepareRendering(GL2GL3 gl) {
        super.prepareRendering(gl);
        
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Matrix4f structTransform = new Matrix4f(renderableStructure.getTransformation());
        
        structTransform.transpose();
        structTransform.invert();
        
        Vector4f cPos4 = new Vector4f(camera.getPos().x, camera.getPos().y, -camera.getPos().z, 1);   
        structTransform.transform(cPos4);
        camPos = new Vector3f(cPos4.x, cPos4.y, cPos4.z);
        
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        setRenderingQuality(rm.getQuality());
    }
    
    protected void setRenderingQuality(RenderingQuality quality) {
        if (quality == RenderingQuality.HIGH) {
            lodDistThresholds = lodDistThresholdsHigh;
        } else {
            lodDistThresholds = lodDistThresholdsNormal;
        }
    }
    
    /**
     * Calculates level of detail which should be used for object at given
     * position.
     * 
     * @param position Position of an object.
     * @return Corresponding level of detail.
     */
    protected int getLODofPoint(Vector3f position) {
        Vector3f diff = new Vector3f(position);
        diff.sub(camPos);
        float ls = diff.lengthSquared();
        int dist = 0;
        while (ls > lodDistThresholds[dist] && dist < lodLevels-1) {
            dist++;
        }
        //System.out.println("Dist: " + Math.sqrt(ls) + " LOD: " + dist);
        return lodLevels-1-dist;
    }
    
    protected void bindBuffer(int level) {
        GLSLProgram program = getProgram();
        bindBuffer(geomBuffers[level], program);
    }

    protected void bindGlobalAttributes(int level, GLSLProgram program) {
        bindBuffer(geomBuffers[level], program);
    }
    
    @Override
    public void invalidateGeomBuffers() {
        if (geomBuffers == null) {
            return;
        }
        for (int i = 0; i < lodLevels; i++) {
            geomBuffers[i].invalidateGLBuffers();
        }
        geomBuffers = null;
    }
    
}
