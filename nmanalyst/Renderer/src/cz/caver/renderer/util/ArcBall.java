package cz.caver.renderer.util;

import java.awt.Dimension;
import java.awt.Point;
import javax.vecmath.Quat4f;
import javax.vecmath.Vector3f;

/**
 * Representation of virtual trackball for scene exploration.
 */
public class ArcBall {

    /**
     * Radius of the trackball.
     */
    public static final float TRACK_RADIUS = 0.7f;
    /**
     * Previous position of mouse cursor.
     */
    private Vector3f start = new Vector3f();
    private Quat4f current = new Quat4f();
    private Vector3f currentMousePosition = new Vector3f();

    /**
     * Returns the current mouse position.
     *
     * @return current mouse position
     */
    public Quat4f getCurrent() {
        return current;
    }
    
    public Vector3f getCurrentMousePosition() {
        return currentMousePosition;
    }

    /**
     * Computes the position on the trackball according to the mouse position.
     *
     * @param e mouse event
     * @return vector with position
     */
    private Vector3f computePoint(Dimension viewPortSize, Point pointerPosition) {
        Vector3f v = new Vector3f();
        float width = (float) (viewPortSize.width) / 2f;
        float height = (float) (viewPortSize.height) / 2f;

        float x = pointerPosition.x / width - 1f;
        float y = pointerPosition.y / height - 1f;
        y = -y;
        //x = -x;

        float x2y2 = x * x + y * y;
        float curRad = (float) Math.sqrt(x2y2);

        if (curRad > TRACK_RADIUS) {
            float q = TRACK_RADIUS / curRad;
            v.x = x * q;
            v.y = y * q;
            v.z = 0f;
        } else {
            v.x = x;
            v.y = y;
            v.z = (float) Math.sqrt(TRACK_RADIUS * TRACK_RADIUS - x2y2);
        }
        v.normalize();
        
        currentMousePosition = v;
        
        return v;
    }

    public void start(Dimension viewPortSize, Point pointerPosition) {
        Vector3f v = computePoint(viewPortSize, pointerPosition);
        start = v;
    }

    public void move(Dimension viewPortSize, Point pointerPosition) {
//        Quat4f cur = new Quat4f();
//        Vector3f v = computePoint(viewPortSize, pointerPosition);
//        cur.x = v.x;
//        cur.y = v.y;
//        cur.z = v.z;
//        current.mul(cur, previous);
//        current.negate();
        //previous = cur;
        Vector3f v = computePoint(viewPortSize, pointerPosition);
        Vector3f perp = new Vector3f();
        perp.cross(start, v);
        if (perp.lengthSquared() > 0f) {
            current.x = perp.x;
            current.y = perp.y;
            current.z = perp.z;
            current.w = start.dot(v);
        } else {
            current.x = current.y = current.z = current.w = 0f;
        }
    }
}
