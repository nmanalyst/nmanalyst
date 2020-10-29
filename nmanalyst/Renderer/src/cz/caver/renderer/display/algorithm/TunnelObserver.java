package cz.caver.renderer.display.algorithm;

import com.caversoft.core.math.Interpolation;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.renderable.RenderableStructure;
import java.util.Set;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import weka.core.DistanceFunction;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class TunnelObserver implements Runnable {

    private Camera camera;
    private RenderManager renderManager;
    private StructureController structureController;
    private TunnelSnapshot ts = null;
    private int interSteps = 5;
    private int speed = 10;
    private boolean pause = false;
    private boolean interrupt = false;

    public TunnelObserver(TunnelSnapshot tunnel) {
        this.ts = tunnel;

        DisplayManager displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);

        this.camera = displayManager.getCamera(DisplayType.DEFAULT);
    }

    @Override
    public void run() {
        try {
            this.pause = false;
            this.interrupt = false;

            this.storeParams();

            this.start();
        } catch (InterruptedException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    private void start() throws InterruptedException {
        for (int i = ts.getSphereCount() - 2; i >= 0; i++) {
            Vector4f s1 = ts.getSphere(i + 1);
            Vector4f s2 = ts.getSphere(i);

            this.setCameraPosition(new Vector3f(s1.x, s1.y, s1.z));
            
            for (int s = 0; s < interSteps; s++) {

                while (pause && !interrupt) {
                    Thread.sleep(100);
                }

                if (interrupt) {
                    break;
                }
                
                // TODO: interpolation
                //this.setCameraPosition(Interpolation.linear(s1, s2, (1f / interSteps) * s));

                Thread.sleep(speed);
            }

            if (interrupt) {
                break;
            }
        }
    }

    private void pause() {
        this.pause = true;
    }

    private void stop() {
        this.interrupt = true;

        reloadParams();
    }

    private void setCameraPosition(Vector3f position) {
        Set<Structure> structures = structureController.getActiveStructures();

        for (Structure struct : structures) {
            RenderableStructure rs = this.renderManager.getRenderableStructure(struct);

            Vector3f translation = new Vector3f();
            
            translation.x = position.x - rs.getTranslation().x;
            translation.y = position.y - rs.getTranslation().y;
            translation.z = position.z - rs.getTranslation().z;
            
            this.renderManager.setRenderableStructureTransformation(struct, rs.getRotation(), translation);
        }
        
        RenderingRefresher.requestRefresh();
        //Vector3f translation = new Vector3f();
        // TODO: camera movement
    }

    private void storeParams() {
        // TODO: store modelview matrix
    }

    private void reloadParams() {
        // TODO: reload modelview matrix
    }
}
