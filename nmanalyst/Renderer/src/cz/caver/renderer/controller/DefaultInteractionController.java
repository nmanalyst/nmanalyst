package cz.caver.renderer.controller;

import com.caversoft.clipplane.ClipPlaneManager;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import cz.caver.controller.gizmo.Gizmo;
import cz.caver.controller.gizmo.GizmoController;
import cz.caver.renderer.RenderManager;
import static cz.caver.renderer.controller.InteractionController.keySet;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.pick.PickManager;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.util.ArcBall;
import cz.caver.renderer.util.AutoRotationManager;
import cz.caver.renderer.util.AutoRotationSupport;
import cz.caver.renderer.util.CameraZoomManager;
import cz.caver.renderer.util.HighlightManager;
import cz.caver.renderer.util.KeyboardRotationSupport;
import cz.caver.renderer.util.SceneUtils;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.HashSet;
import java.util.Set;
import javax.swing.SwingUtilities;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * This controller enables manipulation with all structure(s) or camera. It is
 * activated on empty shortcut, i.e., when no shortcut keys are pressed.
 * Alternatively, ALT+LMB can be used to emulate middle button dragging in order
 * to perform the xy-plane movement.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@KeyboardController({
    @Shortcut(), // keyboard rotation, no key pressed
    @Shortcut(KeyEvent.VK_SHIFT) // slow keyboard rotation
})
@MouseController({
    @Shortcut(), // mouse rotation, no key pressed
    @Shortcut(KeyEvent.VK_ALT), // emulates middle mouse button (Macs)
    @Shortcut(KeyEvent.VK_SHIFT) // slow mouse wheel zoom
})
public class DefaultInteractionController extends AbstractInteractionController {

    /**
     * Keyboard shortcuts which activate the controller.
     */
    public static final Shortcut SHORTCUT = Shortcut.noKeys();
    public static final Shortcut ALT_SHORTCUT = new Shortcut(KeyEvent.VK_ALT);
    public static final Shortcut SHIFT_SHORTCUT = new Shortcut(KeyEvent.VK_SHIFT);
    /**
     * Zoom keys.
     */
    private static final Set<Integer> ZOOM_KEYS
            = keySet(KeyEvent.VK_ADD, KeyEvent.VK_PLUS, KeyEvent.VK_SUBTRACT, KeyEvent.VK_MINUS);
    /**
     * All keys that are handled by this controller.
     */
    private static final Set<Integer> KEYS;
    /**
     * Keyboard zoom speed (Angstroms).
     */
    private static final float KEY_ZOOM_PER_SECOND = 30f;
    /**
     * Factor which enables more detailed rotation or zoom.
     */
    private static final float KEY_SLOWDOWN_FACTOR = 0.1f;
    /**
     * Mouse wheel camera zoom.
     */
    private static final float MOUSE_WHEEL_CAMERA_ZOOM = 20f;
    /**
     * Mouse wheel clip plane delta.
     */
    private static final float MOUSE_WHEEL_CLIP_PLANE_DELTA = 0.5f;
    /**
     * Render manager.
     */
    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Display manager.
     */
    private DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
    /**
     * Pick manager.
     */
    private PickManager pm = Lookup.getDefault().lookup(PickManager.class);
    /**
     * Clip plane manager.
     */
    private ClipPlaneManager cpm = Lookup.getDefault().lookup(ClipPlaneManager.class);
    /**
     * Highlight manager.
     */
    private HighlightManager hm = Lookup.getDefault().lookup(HighlightManager.class);
    /**
     * Gizmo controller.
     */
    private GizmoController gc = Lookup.getDefault().lookup(GizmoController.class);
    /**
     * Site controller.
     */
    private SiteController sc = Lookup.getDefault().lookup(SiteController.class);
    /**
     * Virtual scene track ball.
     */
    private ArcBall arcBall = new ArcBall();
    /**
     * Last rotation of camera when interaction started.
     */
    private Matrix4f lastCameraRotation = VecmathUtils.indentityMatrix4f();
    /**
     * Previous mouse position.
     */
    private Point lastMousePosition;
    /**
     * Auto-rotation support.
     */
    private AutoRotationSupport autoRotation
            = new AutoRotationSupport(AutoRotationManager::startCameraRotation);
    /**
     * Keyboard rotation support.
     */
    private KeyboardRotationSupport keyboardRotation
            = new KeyboardRotationSupport(
                AutoRotationManager::startCameraRotation,
                AutoRotationManager::stopCameraRotation);
    /**
     * Pressed zoom keys.
     */
    private Set<Integer> pressedZoomKeys = new HashSet<>();
    /**
     * Smooth camera zooming.
     */
    private CameraZoomManager cameraZoom = Lookup.getDefault().lookup(CameraZoomManager.class);
    /**
     * Whether gizmo control is active.
     */
    private boolean gizmoActive;
    /**
     * Whether any gizmo is highlighted
     */
    private boolean gizmoHighlighted;
    
    static {
        KEYS = new HashSet<>();
        KEYS.addAll(KeyboardRotationSupport.ROTATION_KEYS);
        KEYS.addAll(ZOOM_KEYS);
        KEYS.add(KeyEvent.VK_SHIFT);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int key = e.getKeyCode();
        if (!KEYS.contains(key)) {
            return noop();
        }
        
        boolean rotation = keyboardRotation.keyPressed(key);
        
        boolean zoom = false;
        if (ZOOM_KEYS.contains(key) || key == KeyEvent.VK_SHIFT) {
            boolean changed = pressedZoomKeys.add(key);
            if (changed
                    && ZOOM_KEYS.stream().anyMatch(pressedZoomKeys::contains)) {
                // restart zoom due to changed parameters, i.e., key pressed
                restartZoom();
                zoom = true;
            }
        }
        
        if (rotation || zoom) {
            return doContinue();
        } else {
            return noop();
        }
    }
    
    @Override
    public boolean keyReleased(KeyEvent e) {
        int key = e.getKeyCode();
        if (!KEYS.contains(key)) {
            return noop();
        }
        
        boolean rotation = keyboardRotation.keyReleased(key);
        
        boolean zoom = false;
        if (ZOOM_KEYS.contains(key) || key == KeyEvent.VK_SHIFT) {
            boolean changed = pressedZoomKeys.remove(key);
            if (changed
                    && ZOOM_KEYS.stream().anyMatch(pressedZoomKeys::contains)) {
                // restart zoom due to changed parameters, i.e., key released
                restartZoom();
                zoom = true;
            } else {
                cameraZoom.stop();
            }
        }
        
        if (rotation || zoom) {
            return doContinue();
        } else {
            return finish();
        }
    }
    
    private void restartZoom() {
        float dist = 0f;
        if (pressedZoomKeys.contains(KeyEvent.VK_ADD)
                || pressedZoomKeys.contains(KeyEvent.VK_PLUS)) {
            dist -= 1f;
        }
        if (pressedZoomKeys.contains(KeyEvent.VK_SUBTRACT)
                || pressedZoomKeys.contains(KeyEvent.VK_MINUS)) {
            dist += 1f;
        }

        float factor = pressedZoomKeys.contains(KeyEvent.VK_SHIFT)
                ? KEY_SLOWDOWN_FACTOR : 1f;
        
        cameraZoom.start(factor * dist * KEY_ZOOM_PER_SECOND);
    }

    @Override
    public boolean mouseClicked(MouseEvent e) {
        pm.doScreenPick(e.getX(), e.getY(),
                e.getComponent().getWidth(), e.getComponent().getHeight(),
                rm.getRenderableStructures(), true);
        
        return finish();
    }

    @Override
    public boolean mouseMoved(MouseEvent e) {
        for (RenderableStructure rs : rm.getRenderableStructures()) {
            rs.getGizmo().setState(Gizmo.State.DEFAULT);
            rs.getActiveSiteGizmo().setState(Gizmo.State.DEFAULT);
        }
        
        boolean picked = pm.doGizmoPick(e.getX(), e.getY(),
                e.getComponent().getWidth(), e.getComponent().getHeight(),
                rm.getRenderableStructures());
        
        if (picked) {
            gizmoHighlighted = true;
            return finish();
        } else if (gizmoHighlighted) {
            gizmoHighlighted = false;
            return finish();
        } else {
            // highlight structure elements
            boolean changed = hm.updateHighlight(e.getX(), e.getY());
            if (changed) {
                return finish();
            }
        }
        
        // defensive, not necessary but an opportunity to get mouse position
        lastMousePosition = e.getPoint();
        
        return noop();
    }
    
    @Override
    public boolean mousePressed(MouseEvent e) {
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        
        // stop auto-rotation on LMB pressed
        if (SwingUtilities.isLeftMouseButton(e)) {
            autoRotation.stopAllRotations();
        }
        
        // set gizmos to default state (probably not needed) and set initial
        // rotations (necessary)
        for (RenderableStructure rs : rm.getRenderableStructures()) {
            rs.getGizmo().setState(Gizmo.State.DEFAULT);
            rs.getGizmo().setStartingRotation(new Matrix4f(rs.getRotation()));
            rs.getActiveSiteGizmo().setState(Gizmo.State.DEFAULT);
            rs.getActiveSiteGizmo().setStartingRotation(new Matrix4f(rs.getRotation()));
        }
        
        lastCameraRotation.set(camera.getRotationMatrix());
        lastMousePosition = e.getPoint();
        
        arcBall.start(e.getComponent().getSize(), e.getPoint());
        
        gizmoActive = pm.doGizmoPick(e.getX(), e.getY(),
                e.getComponent().getWidth(), e.getComponent().getHeight(),
                rm.getRenderableStructures());
        
        return doContinue();
    }

    @Override
    public boolean mouseDragged(MouseEvent e) {
        if (gizmoActive) {
            handleGizmos(e);
        } else {
            handleCamera(e);
        }
        
        lastMousePosition = e.getPoint();
        
        return doContinue();
    }

    private void handleCamera(MouseEvent e) {
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        
        // alt key is used to emulate middle button dragging, xy-plane movement
        boolean alt = (e.getModifiersEx() & MouseEvent.ALT_DOWN_MASK) != 0;
        
        if (!alt && SwingUtilities.isLeftMouseButton(e)) {
            arcBall.move(e.getComponent().getSize(), e.getPoint());
            
            Matrix4f abRotation = new Matrix4f();
            abRotation.set(arcBall.getCurrent());
            abRotation.transpose();
            
            autoRotation.pushRotation(abRotation);
            
            Matrix4f rotation = new Matrix4f(lastCameraRotation);
            rotation.mul(abRotation);
            
            camera.setRotationMatrixTo(rotation);
            camera.compute();
        } else if ((!alt && SwingUtilities.isMiddleMouseButton(e))
                || (alt && SwingUtilities.isLeftMouseButton(e))) {
            // xy-plane movement of all structure(s)
            // TODO think about camera movement
            Vector3f right = new Vector3f(camera.getRightV());
            right.z = -right.z;
            right.scale((e.getPoint().x - lastMousePosition.x) * .1f);
            
            Vector3f up = new Vector3f(camera.getUpV());
            up.z = -up.z;
            up.scale((e.getPoint().y - lastMousePosition.y) * -.1f);
            
            Vector3f translation = new Vector3f();
            translation.add(up);
            translation.add(right);
            
            SceneUtils.translateStructures(translation, false, false, true);
        } else if (!alt && SwingUtilities.isRightMouseButton(e)) {
            // forward-backward movement of camera
            camera.addCenterDistance((e.getPoint().y - lastMousePosition.y) * -.7f);
            camera.compute();
        }
    }
    
    private void handleGizmos(MouseEvent e) {
        pm.doGizmoTransform(e.getX(), e.getY(),
                e.getComponent().getWidth(), e.getComponent().getHeight(),
                rm.getRenderableStructures());
        
        // structure gizmos
        for (RenderableStructure rs : rm.getRenderableStructures()) {
            Vector3f translate = null;
            Matrix4f rotate = null;
            
            Gizmo gizmo = rs.getGizmo();
            switch (gizmo.getState()) {
                case TRANSLATE_X:
                    translate = new Vector3f(gizmo.getDistance(), 0f, 0f);
                    break;
                case TRANSLATE_Y:
                    translate = new Vector3f(0f, gizmo.getDistance(), 0f);
                    break;
                case TRANSLATE_Z:
                    translate = new Vector3f(0f, 0f, gizmo.getDistance());
                    break;
                case ROTATE_X:
                    rotate = new Matrix4f();
                    rotate.rotX(gizmo.getAngle());
                    break;
                case ROTATE_Y:
                    rotate = new Matrix4f();
                    rotate.rotY(gizmo.getAngle());
                    break;
                case ROTATE_Z:
                    rotate = new Matrix4f();
                    rotate.rotZ(gizmo.getAngle());
                    break;
                case TRANSLATE_YZ:
                    translate = new Vector3f(0f, gizmo.getDistance(), gizmo.getSecondaryDistance());
                    break;
                case TRANSLATE_ZX:
                    translate = new Vector3f(gizmo.getSecondaryDistance(), 0f, gizmo.getDistance());
                    break;
                case TRANSLATE_XY:
                    translate = new Vector3f(gizmo.getDistance(), gizmo.getSecondaryDistance(), 0f);
                    break;
            }
            
            if (translate != null) {
                Matrix4f rotation = new Matrix4f(rs.getRotation());
                rotation.transpose();
                rotation.transform(translate);
                Vector3f translation = new Vector3f(gizmo.getStartingTranslation());
                translation.add(translate);
                rs.setTranslation(translation);
            } else if (rotate != null) {
                Matrix4f rotation = new Matrix4f(gizmo.getStartingRotation());
                rotate.mul(rotation);
                rs.setRotation(rotate);
            }
        }
        
        // active site gizmos
        for (RenderableStructure rs : rm.getRenderableStructures()) {
            Gizmo asGizmo = rs.getActiveSiteGizmo();
            Site bs = sc.getCurrentSite();
            Vector3f translation = new Vector3f();
            Vector3f position = new Vector3f(bs.getPosition());
            
            switch (asGizmo.getState()) {
                case TRANSLATE_X:
                    translation = new Vector3f(asGizmo.getDistance(), 0f, 0f);
                    break;
                case TRANSLATE_Y:
                    translation = new Vector3f(0f, asGizmo.getDistance(), 0f);
                    break;
                case TRANSLATE_Z:
                    translation = new Vector3f(0f, 0f, asGizmo.getDistance());
                    break;
                case TRANSLATE_YZ:
                    translation = new Vector3f(0f, asGizmo.getDistance(), asGizmo.getSecondaryDistance());
                    break;
                case TRANSLATE_ZX:
                    translation = new Vector3f(asGizmo.getSecondaryDistance(), 0f, asGizmo.getDistance());
                    break;
                case TRANSLATE_XY:
                    translation = new Vector3f(asGizmo.getDistance(), asGizmo.getSecondaryDistance(), 0f);
                    break;
            }
            
            if (asGizmo.getState() != Gizmo.State.DEFAULT) {
                position.add(translation);
                bs.setPosition(position);
                asGizmo.setCenter(position);
                sc.setCurrentSiteAbsolutePosition(position);
            }
        }
        
        // general gizmos
        for (Gizmo gizmo : gc.getAllGizmos()) {
            if (!gc.isGizmoVisible(gizmo)) {
                continue;
            }

            Vector3f translation = new Vector3f();
            Vector3f position = gizmo.getCenter();
            switch (gizmo.getState()) {
                case TRANSLATE_X:
                    translation = new Vector3f(gizmo.getDistance(), 0f, 0f);
                    break;
                case TRANSLATE_Y:
                    translation = new Vector3f(0f, gizmo.getDistance(), 0f);
                    break;
                case TRANSLATE_Z:
                    translation = new Vector3f(0f, 0f, gizmo.getDistance());
                    break;
                case TRANSLATE_YZ:
                    translation = new Vector3f(0f, gizmo.getDistance(), gizmo.getSecondaryDistance());
                    break;
                case TRANSLATE_ZX:
                    translation = new Vector3f(gizmo.getSecondaryDistance(), 0f, gizmo.getDistance());
                    break;
                case TRANSLATE_XY:
                    translation = new Vector3f(gizmo.getDistance(), gizmo.getSecondaryDistance(), 0f);
                    break;
            }
            
            if (gizmo.getState() != Gizmo.State.DEFAULT) {
                position.add(translation);
                gizmo.setCenter(position);
                gc.fireGizmoChange(gizmo);
            }
        }
    }
    
    @Override
    public boolean mouseReleased(MouseEvent e) {
        // conditionally starts auto-rotation
        autoRotation.tryStartRotation();
        autoRotation.reset();
        
        return finish();
    }

    @Override
    public boolean mouseWheelMoved(MouseWheelEvent e) {
        float dist = Math.signum(e.getWheelRotation());
        // not using pressedZoomKeys, since these are accurate only when main window is active
        float factor = e.isShiftDown() ? KEY_SLOWDOWN_FACTOR : 1f;
        
        float delta = factor * dist * MOUSE_WHEEL_CLIP_PLANE_DELTA;
        boolean changed = cpm.addSelectedClipPlaneDistance(delta);
        
        if (!changed) {
            Camera camera = dm.getCamera(DisplayType.DEFAULT);
            camera.addCenterDistance(factor * dist * MOUSE_WHEEL_CAMERA_ZOOM);
            camera.compute();
        }
        
        return finish();
    }
    
}
