package cz.caver.renderer.strategy.selection;

import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingQuality;
import cz.caver.renderer.glsl.GLSLProgram;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 *  Framework to provide posibility of rendering in multiple levels of detail
 *  to structure rendering strategies.
 */
public abstract class DynamicLODSelectionRenderingStrategy extends SelectionRenderingStrategy {
    
    protected final int lodLevels;
    private int[] lodDistThresholds;
    private final int[] lodDistThresholdsNormal;
    private final int[] lodDistThresholdsHigh;
    
    private GeomBuffer[] geomBuffers = null;
    private Vector3f camPos;
    
    private DisplayManager displayManager;

    /**
     * @param lodLevels number of levels of detail. (1 = dynamic LOD disabled)
     * @param lodDistThresholds distance thresholds to determine, when to switch
     * to lower level of detail. Size of this array must be
     * {@code lodLevels - 1}. Used for normal quality rendering
     * @param lodDistThresholdsHQ distance thresholds to determine, when to
     * switch to lower level of detail. Size of this array must be
     * {@code lodLevels - 1}. Used for high quality rendering
     */
    public DynamicLODSelectionRenderingStrategy(int lodLevels, int[] lodDistThresholds, int[] lodDistThresholdsHQ) {
        this.lodLevels = lodLevels;
        this.lodDistThresholdsNormal = new int[lodLevels];
        this.lodDistThresholdsHigh = new int[lodLevels];
        for (int i = 0; i < lodLevels-1; i++) {
            this.lodDistThresholdsNormal[i] = lodDistThresholds[i]*lodDistThresholds[i];
            this.lodDistThresholdsHigh[i] = lodDistThresholdsHQ[i]*lodDistThresholdsHQ[i];
        }
        // set rendering quality to NORMAL
        this.lodDistThresholds = lodDistThresholdsNormal;
        // get display manager
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
    }

    /**
     * Override this method to provide vaious geomBuffers for various levels
     * of detail.
     * @param level Level of detail of provided buffer.
     * @return Corresponding geom buffer.
     */
    protected abstract GeomBuffer createGeomBuffer(int level);

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        if (geomBuffers == null) {
            geomBuffers = new GeomBuffer[lodLevels];
            for (int i = 0; i < lodLevels; i++) {
                geomBuffers[i] = createGeomBuffer(i);
                geomBuffers[i].generateGLBuffers(gl);
            }
        }
    }
    
    protected GeomBuffer getGeomBuffer(int level) {
        return geomBuffers[level];
    }

    /**
     * Generates geom buffers and shaders if they weren't already generated.
     * Warning: buffers are not employed in this method as usualy because 
     * different geomBuffers are required for different objects! Use 
     * employGLBuffers() before rendering of each rendering.
     * 
     * @param gl 
     */
    @Override
    public void prepareRendering(GL2GL3 gl) {        
        super.prepareRendering(gl);
        
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        Matrix4f structTransform = new Matrix4f(renderableStructureSelection.getRenderableStructure().getTransformation());
        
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
