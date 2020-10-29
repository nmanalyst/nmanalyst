package cz.caver.renderer.util;

import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLAnimatorControl;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingPreProcessor;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import java.util.concurrent.TimeUnit;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Implements smooth camera zoom, i.e., animated zoom.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = CameraZoomManager.class)
public class CameraZoomManager implements RenderingPreProcessor {

    /**
     * Display manager.
     */
    private DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
    /**
     * Render manager.
     */
    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Camera zoom (Angstroms per second).
     */
    private float zoom;
    /**
     * Auto-ratation start time (nanoseconds).
     */
    private long started = -1;
    /**
     * Auto-rotation time (nanoseconds).
     */
    private long time;
    
    public void start(float zoom) {
        this.zoom = zoom;
        
        started = System.nanoTime();
        time = 0;

        GLAnimatorControl animator = dm.getAnimator(DisplayType.DEFAULT);
        if (animator.isPaused()) {
            animator.resume();
        }
    }

    public void stop() {
        if (started < 0) {
            // do not pause animator if we did not start it
            return;
        }
        
        started = -1;
        
        GLAnimatorControl animator = dm.getAnimator(DisplayType.DEFAULT);
        if (animator.isAnimating()) {
            animator.pause();
        }
    }
    
    @Override
    public void preProcess(GL2GL3 gl) {
        if (started < 0) {
            return;
        }
        
        long last = rm.getLastFrameTime();
        long delta = rm.getFrameTimeDelta();
        
        if (last >= started) {
            time += delta;
        } else {
            // clamp delta after started, probably animation was paused
            time += last + delta - started;
        }
        
        // zoom
        float t = time / (float) TimeUnit.SECONDS.toNanos(1);
        float dist = t * zoom;
        
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        camera.addCenterDistance(dist);
        camera.compute();
    }
    
}
