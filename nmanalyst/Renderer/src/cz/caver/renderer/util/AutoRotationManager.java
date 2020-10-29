package cz.caver.renderer.util;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLAnimatorControl;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingPreProcessor;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.renderable.RenderableStructure;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.vecmath.AxisAngle4f;
import javax.vecmath.Matrix4f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Enables auto-rotation of structures.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = AutoRotationManager.class)
public class AutoRotationManager implements RenderingPreProcessor, StructureListener {
    
    /**
     * Display manager.
     */
    private DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
    /**
     * Render manager.
     */
    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Auto-rotations.
     */
    private Set<AutoRotation> structureRotations = new HashSet<>();
    private AutoRotation cameraRotation = null;

    public AutoRotationManager() {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
    }
    
    /**
     * Starts rotation of current active structures.
     * 
     * @param rotation axis and angle of the rotation, the axis specifies view
     * space rotation, the angle describes rotation speed (radians per second). 
     */
    public void startActiveStructuresRotation(AxisAngle4f rotation) {
        structureRotations = rm.getRenderableStructures().stream()
                .filter(RenderableStructure::isVisible)
                .filter(RenderableStructure::isActive)
                .filter(s -> !s.isLocked())
                .map(rs -> new AutoRotation(rs.getRotation(), rotation, rs::setRotation))
                .collect(Collectors.toSet());
        
        structureRotations.forEach(AutoRotation::start);
    }
    
    /**
     * Stops structures rotation.
     */
    public void stopStructuresRotation() {
        structureRotations.forEach(AutoRotation::stop);
        structureRotations.clear();
    }
    
    /**
     * Starts camera rotation.
     * 
     * @param rotation axis and angle of the rotation, the {@code angle} is used
     * to describe rotation speed (turns per second)
     */
    public void startCameraRotation(AxisAngle4f rotation) {
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        
        cameraRotation = new AutoRotation(camera.getRotationMatrix(), rotation, r -> {
            camera.setRotationMatrixTo(r);
            camera.compute();
        });
        
        cameraRotation.start();
    }
    
    /**
     * Stops camera rotation.
     */
    public void stopCameraRotation() {
        if (cameraRotation != null) {
            cameraRotation.stop();
            cameraRotation = null;
        }
    }

    /**
     * Stops all rotations.
     */
    public void stopAllRotations() {
        stopStructuresRotation();
        stopCameraRotation();
    }
    
    /**
     * Implements automatic rotation of scene objects.
     * 
     * @param gl GL
     */
    @Override
    public void preProcess(GL2GL3 gl) {
        long last = rm.getLastFrameTime();
        long delta = rm.getFrameTimeDelta();
        // rotate structures
        structureRotations.forEach(ar -> ar.rotate(last, delta));
        // rotate camera
        if (cameraRotation != null) {
            cameraRotation.rotate(last, delta);
        }
    }
    
    @Override
    public void structureAdded(StructureEvent e) {
        stopAllRotations();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        stopAllRotations();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        stopAllRotations();
    }
    
    /**
     * Implements auto-rotation of rotatable objects.
     */
    private static class AutoRotation {
    
        /**
         * Animator.
         */
        GLAnimatorControl animator;
        /**
         * Last rotation.
         */
        Matrix4f lastRotation;
        /**
         * Auto-rotation.
         */
        AxisAngle4f autoRotation;
        /**
         * Rotation target, i.e., {@link cz.caver.renderer.display.Camera#setRotationMatrixTo}.
         */
        Consumer<Matrix4f> rotationSetter;
        /**
         * Auto-rotation start time (nanoseconds).
         */
        long started;
        /**
         * Auto-rotation time (nanoseconds).
         */
        long time;

        AutoRotation(Matrix4f lastRotation, AxisAngle4f autoRotation,
                Consumer<Matrix4f> rotationSetter) {
            
            this.lastRotation = new Matrix4f(lastRotation); // prevent overwriting
            this.autoRotation = new AxisAngle4f(autoRotation);
            this.rotationSetter = rotationSetter;
        }
        
        void start() {
            DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
            
            started = System.nanoTime();
            time = 0;
            
            animator = dm.getAnimator(DisplayType.DEFAULT);
            if (animator.isPaused()) {
                animator.resume();
            }
        }
        
        void stop() {
            if (animator.isAnimating()) {
                animator.pause();
            }
        }
        
        Matrix4f rotate(long last, long delta) {
            if (last >= started) {
                time += delta;
            } else {
                // clamp delta after started, probably animation was paused
                time += last + delta - started;
            }
            
            float t = time / (float) TimeUnit.SECONDS.toNanos(1);
            float period = 2f * (float) Math.PI / autoRotation.angle; // seconds
            float pt = t % period;

            AxisAngle4f periodRotation = new AxisAngle4f(autoRotation);
            periodRotation.angle = pt * autoRotation.angle;
            
            Matrix4f target = new Matrix4f(lastRotation);
            target.mul(VecmathUtils.toMatrix(periodRotation));

            rotationSetter.accept(target);
            
            return target;
        }
        
    }
    
}
