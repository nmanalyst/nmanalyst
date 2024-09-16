package cz.caver.renderer.controller;

import cz.caver.controller.gizmo.Gizmo;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.util.ArcBall;
import cz.caver.renderer.util.AutoRotationManager;
import cz.caver.renderer.util.AutoRotationSupport;
import cz.caver.renderer.util.KeyboardRotationSupport;
import cz.caver.renderer.util.SceneUtils;
import java.awt.Point;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.Set;
import javax.swing.SwingUtilities;
import javax.vecmath.AxisAngle4f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * This controller enables manipulation with currently active structure(s). It
 * is activated on {@code CTRL} shortcut. Alternatively, {@code CTRL+ALT+LMB}
 * can be used to emulate middle button dragging in order to perform the
 * xy-plane movement.
 * <p>
 * The shared instance of this class is added to {@link InteractionManager}
 * using {@link cz.caver.renderer.Installer#restored}.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@KeyboardController({
    @Shortcut(KeyEvent.VK_CONTROL), // keyboard rotation
    @Shortcut({KeyEvent.VK_CONTROL, KeyEvent.VK_SHIFT}) // slow keyboard rotation
})
@MouseController({
    @Shortcut(KeyEvent.VK_CONTROL), // mouse rotation, movement
    @Shortcut({KeyEvent.VK_CONTROL, KeyEvent.VK_ALT}) // emulates middle mouse button (Macs)
})
public class ActiveStructureController extends AbstractInteractionController {

    /**
     * Keyboard shortcuts which activate the controller.
     */
    public static final Shortcut SHORTCUT = new Shortcut(KeyEvent.VK_CONTROL);
    public static final Shortcut ALT_SHORTCUT = new Shortcut(KeyEvent.VK_CONTROL, KeyEvent.VK_ALT);
    /**
     * All keys that are handled by this controller.
     */
    private static final Set<Integer> KEYS = KeyboardRotationSupport.KEYS;
    /**
     * Render manager.
     */
    private RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
    /**
     * Display manager.
     */
    private DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
    /**
     * Virtual structure track ball.
     */
    private ArcBall arcBall = new ArcBall();
    /**
     * Previous mouse position.
     */
    private Point lastMousePosition;
    /**
     * Auto-rotation support.
     */
    private AutoRotationSupport autoRotation
            = new AutoRotationSupport(AutoRotationManager::startActiveStructuresRotation);
    /**
     * Keyboard rotation support.
     */
    private KeyboardRotationSupport keyboardRotation
            = new KeyboardRotationSupport(
                    this::startActiveStructuresRotation,
                    AutoRotationManager::stopStructuresRotation);

    @Override
    public boolean keyPressed(KeyEvent e) {
        int key = e.getKeyCode();
        if (!KEYS.contains(key)) {
            return noop();
        }

        boolean rotation = keyboardRotation.keyPressed(key);
        if (rotation) {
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
        if (rotation) {
            return doContinue();
        } else {
            return finish();
        }
    }

    @Override
    public boolean mousePressed(MouseEvent e) {
        // stop auto-rotation on LMB pressed
        if (SwingUtilities.isLeftMouseButton(e)) {
            autoRotation.stopAllRotations();
        }

        if (rm.getRenderableStructures().stream()
                .filter(RenderableStructure::isActive)
                .filter(RenderableStructure::isVisible)
                .noneMatch(rs -> !rs.isLocked())) {
            // manimulate only active, visible and unlocked structures
            return finish();
        }

        // set gizmos to default state (probably not needed) and set initial
        // rotations (necessary)
        for (RenderableStructure rs : rm.getRenderableStructures()) {
            rs.getGizmo().setState(Gizmo.State.DEFAULT);
            rs.getGizmo().setStartingRotation(new Matrix4f(rs.getRotation()));
            rs.getActiveSiteGizmo().setState(Gizmo.State.DEFAULT);
            rs.getActiveSiteGizmo().setStartingRotation(new Matrix4f(rs.getRotation()));
        }

        lastMousePosition = e.getPoint();
        arcBall.start(e.getComponent().getSize(), e.getPoint());

        return doContinue();
    }

    @Override
    public boolean mouseDragged(MouseEvent e) {
        Camera camera = dm.getCamera(DisplayType.DEFAULT);

        // alt key is used to emulate middle button dragging, xy-plane movement
        boolean alt = (e.getModifiersEx() & MouseEvent.ALT_DOWN_MASK) != 0;

        if (!alt && SwingUtilities.isLeftMouseButton(e)) {
            arcBall.move(e.getComponent().getSize(), e.getPoint());

            Matrix4f arcBallRotation = new Matrix4f();
            arcBallRotation.set(arcBall.getCurrent());

            Matrix4f newRotation = new Matrix4f(camera.getRotationMatrix());
            newRotation.mul(arcBallRotation);
            newRotation.mul(camera.getInvertedRotationMatrix());
            newRotation.transpose();

            autoRotation.pushRotation(newRotation);

            for (RenderableStructure rs : rm.getRenderableStructures()) {
                if (rs.isVisible() && rs.isActive() && !rs.isLocked()) {
                    Gizmo gizmo = rs.getGizmo();
                    Matrix4f rotation = new Matrix4f(gizmo.getStartingRotation());
                    rotation.mul(newRotation);
                    rs.setRotation(rotation);
                }
            }
        } else if ((!alt && SwingUtilities.isMiddleMouseButton(e))
                || (alt && SwingUtilities.isLeftMouseButton(e))) {
            // xy-plane movement of active (selected) structure(s)
            Vector3f right = new Vector3f(camera.getRightV());
            right.z = -right.z;
            int lastMousPositionX = 0;
            int lastMousePositionY = 0;
            if (lastMousePosition != null) {
                lastMousPositionX = lastMousePosition.x;
                lastMousePositionY = lastMousePosition.y;
            }
            right.scale((e.getPoint().x - lastMousPositionX) * .1f);

            Vector3f up = new Vector3f(camera.getUpV());
            up.z = -up.z;
            up.scale((e.getPoint().y - lastMousePositionY) * -.1f);

            Vector3f translation = new Vector3f();
            translation.add(up);
            translation.add(right);

            SceneUtils.translateStructures(translation, true, true, true);
        } else if (!alt && SwingUtilities.isRightMouseButton(e)) {
            // forward-backward movement of active (selected) structure(s)
            Vector3f forward = new Vector3f(camera.getLookV());
            forward.z = -forward.z;
            forward.scale((e.getPoint().y - lastMousePosition.y) * -.7f);

            SceneUtils.translateStructures(forward, true, true, true);
        }

        lastMousePosition = e.getPoint();

        return doContinue();
    }

    @Override
    public boolean mouseReleased(MouseEvent e) {
        // conditionally starts auto-rotation
        autoRotation.tryStartRotation();
        autoRotation.reset();

        return finish();
    }

    private void startActiveStructuresRotation(AutoRotationManager arm, AxisAngle4f r) {
        Camera camera = dm.getCamera(DisplayType.DEFAULT);

        // transform (rotate) R from view space to structure space
        // FIXME use inverse of camera rotation when matrices fixed
        Vector3f axis = new Vector3f(r.x, r.y, r.z);
        camera.getRotationMatrix().transform(axis);

        AxisAngle4f sr = new AxisAngle4f(axis, r.angle);

        arm.startActiveStructuresRotation(sr);
    }

}
