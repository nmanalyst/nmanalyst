package cz.caver.renderer.util;

import cz.caver.renderer.RenderManager;
import static cz.caver.renderer.controller.InteractionController.keySet;
import java.awt.event.KeyEvent;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.vecmath.AxisAngle4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Common implementation of object's rotation using keyboard.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class KeyboardRotationSupport {
    
    /**
     * Rotation keys.
     */
    public static final Set<Integer> ROTATION_KEYS = Collections.unmodifiableSet(
            keySet(KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_UP, KeyEvent.VK_DOWN));
    /**
     * All affecting keys, i.e., rotation keys and shift key.
     */
    public static final Set<Integer> KEYS;
    /**
     * Keyboard rotation speed (radians).
     */
    private static final float KEY_ROTATION_ANGLE_PER_SECOND = 3f;
    /**
     * Factor which enables more detailed rotation or zoom.
     */
    private static final float KEY_SLOWDOWN_FACTOR = 0.1f;
    /**
     * Auto-rotation manager.
     */
    private AutoRotationManager arm = Lookup.getDefault().lookup(AutoRotationManager.class);
    /**
     * Render manager.
     */
    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Rotation starter.
     */
    private BiConsumer<AutoRotationManager, AxisAngle4f> starter;
    private Consumer<AutoRotationManager> stopper;
    /**
     * Pressed keys.
     */
    private Set<Integer> pressedKeys = new HashSet<>();
    
    static {
        Set<Integer> keys = new HashSet<>();
        keys.addAll(ROTATION_KEYS);
        keys.add(KeyEvent.VK_SHIFT);
        KEYS = Collections.unmodifiableSet(keys);
    }
    
    public KeyboardRotationSupport(BiConsumer<AutoRotationManager, AxisAngle4f> starter,
            Consumer<AutoRotationManager> stopper) {
        
        this.starter = starter;
        this.stopper = stopper;
    }
    
    public boolean keyPressed(int key) {
        if (!KEYS.contains(key)) {
            return false;
        }
        
        boolean changed = pressedKeys.add(key);
        
        if (changed
                && (ROTATION_KEYS.contains(key) || key == KeyEvent.VK_SHIFT) // if arrow key or shift
                && ROTATION_KEYS.stream().anyMatch(pressedKeys::contains)) { // if arrow key is pressed
            // restart rotation due to updated parameters, i.e., key pressed
            restartKeyRotation();
            return true;
        }

        return false;
    }
    
    public boolean keyReleased(int key) {
        if (!KEYS.contains(key)) {
            return false;
        }
        
        boolean changed = pressedKeys.remove(key);
        
        if (changed
                && (ROTATION_KEYS.contains(key) || key == KeyEvent.VK_SHIFT) // if arrow key or shift
                && ROTATION_KEYS.stream().anyMatch(pressedKeys::contains)) { // if arrow key is pressed
            // restart rotation due to updated parameters, i.e., keys released
            restartKeyRotation();
            return true;
        }
        
        // no rotation key is pressed
        stopper.accept(arm);
        return false;
    }
    
    private void restartKeyRotation() {
        Vector3f axis = new Vector3f();
        if (pressedKeys.contains(KeyEvent.VK_LEFT)) {
            axis.y = -1;
        }
        if (pressedKeys.contains(KeyEvent.VK_RIGHT)) {
            axis.y = 1;
        }
        if (pressedKeys.contains(KeyEvent.VK_UP)) {
            axis.x = -1;
        }
        if (pressedKeys.contains(KeyEvent.VK_DOWN)) {
            axis.x = 1;
        }
        
        // FIXME Camera.setRotationMatrixTo accepts transposed matrix
        axis.negate();
        axis.normalize();

        float factor = pressedKeys.contains(KeyEvent.VK_SHIFT)
                ? KEY_SLOWDOWN_FACTOR : 1f;
        
        AxisAngle4f xyRotation
                = new AxisAngle4f(axis, factor * KEY_ROTATION_ANGLE_PER_SECOND);

        starter.accept(arm, xyRotation);
    }
    
}
