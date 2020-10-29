package cz.caver.renderer.util;

import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.core.vecmath.VecmathUtils;
import cz.caver.controller.settings.SettingsController;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import javax.vecmath.AxisAngle4f;
import javax.vecmath.Matrix4f;
import org.openide.util.Lookup;

/**
 * Common code that activates auto-rotation.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class AutoRotationSupport {
    
    /**
     * Rotation factor.
     */
    private static final int FACTOR = 25;
    /**
     * Time threshold between the last matrix push and an auto-rotation start
     * trial. Forces auto-rotation to start in a reasonable time frame after
     * last matrix push.
     */
    private static final long THRESHOLD = TimeUnit.MILLISECONDS.toNanos(1);
    /**
     * Auto-rotation manager.
     */
    private AutoRotationManager arm = Lookup.getDefault().lookup(AutoRotationManager.class);
    /**
     * Settings controller.
     */
    private SettingsController sc = Lookup.getDefault().lookup(SettingsController.class);
    /**
     * Auto-rotation method.
     */
    private BiConsumer<AutoRotationManager, AxisAngle4f> starter;
    /**
     * Pushed rotations count.
     */
    private int count = 0;
    /**
     * Drag rotation.
     */
    private Matrix4f rotation = VecmathUtils.indentityMatrix4f();
    /**
     * Previous drag rotation.
     */
    private Matrix4f prevRotation = VecmathUtils.indentityMatrix4f();
    /**
     * Last time (nanoseconds).
     */
    private long lastTime;

    /**
     * Creates an auto-rotation support with the {@code starter} specified. The
     * starter employs {@link AxisAngle4f} instead of {@link Matrix4f} or {@link
     * Quat4f} as it enables to specify rotation speeds greater than 1 turn per
     * second.
     * 
     * @param starter auto-rotation starter
     */
    public AutoRotationSupport(BiConsumer<AutoRotationManager, AxisAngle4f> starter) {
        CodeUtils.requireNonNull(starter, "starter");
        this.starter = starter;
    }
    
    /**
     * Pushes a rotation to this auto-rotation support. The time of the last
     * pushed rotation is remembered and it is evaluated in the start
     * auto-rotation trial.
     * 
     * @param rotation rotation
     */
    public void pushRotation(Matrix4f rotation) {
        CodeUtils.requireNonNull(rotation, "rotation");
        
        prevRotation.set(this.rotation);
        this.rotation.set(rotation);
        
        lastTime = System.nanoTime();
        count++;
    }
    
    /**
     * Starts auto-rotation if at least two rotations were pushed after last
     * {@link #reset} and the delay between the last push and this trial is not
     * too long (i.e., less than 1 milisecond).
     * 
     * @return {@code true} if the auto-rotation was started, {@code false}
     * otherwise
     */
    public boolean tryStartRotation() {
        if (count < 2) {
            // at least two rotations have to be pushed
            return false;
        }
        
        Matrix4f diffRotation = new Matrix4f(prevRotation);
        diffRotation.transpose();
        diffRotation.mul(rotation);
        
        AxisAngle4f autoRotation = new AxisAngle4f();
        autoRotation.set(diffRotation);
        autoRotation.angle *= FACTOR;

        long delta = System.nanoTime() - lastTime;
        if (sc.isAutomaticStructureRotationEnabled() && delta < THRESHOLD) {
            // start auto-rotation
            starter.accept(arm, autoRotation);
            return true;
        }
        
        return false;
    }
    
    /**
     * Utility method which delegates to the service instance's
     * {@link AutoRotationManager#stopAllRotations()}.
     */
    public void stopAllRotations() {
        arm.stopAllRotations();
    }
    
    /**
     * Resets this support such that there will be no pushed rotations after the
     * operation is performed.
     */
    public void reset() {
        count = 0;
    }
    
}
