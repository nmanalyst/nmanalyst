package cz.caver.renderer.pick;

import com.caversoft.clipplane.ClipPlaneManager;
import com.caversoft.clipplane.ClipPlane;
import com.caversoft.clipplane.NearPlane;
import com.caversoft.core.math.geometry.utilities.Ray;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.algorithm.dssp2.DSSP2;
import com.caversoft.structure.algorithm.dssp2.DSSPException;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.secondary.SecondaryStructure;
import com.caversoft.structure.secondary.SecondaryStructureElement;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.controller.gizmo.Gizmo;
import cz.caver.controller.gizmo.GizmoController;
import cz.caver.controller.selection.SelectionController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.controller.window.text.WindowTextController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.renderable.RenderableTunnel;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector2f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Manages the picking of atoms using a mouse click directly from the displaying
 * window.
 */
@ServiceProvider(service = PickManager.class)
public class PickManager {

    /**
     * Log.
     */
    private Log log = new Log(PickManager.class);
    
    private StructureController structureController;
    private SelectionController selectionController;
    private GizmoController gizmoController;
    private ClipPlaneManager clipPlaneManager = Lookup.getDefault().lookup(ClipPlaneManager.class);
    private WindowTextController windowTextController = Lookup.getDefault().lookup(WindowTextController.class);
    private DisplayManager dm;
    private Camera camera;
    private PickMode pickMode;
    private final TunnelController tunnelController;
    private List<PickListener> pickListeners;
    /**
     * Default structure picker.
     */
    private final StructurePicker structurePicker = new StructurePicker();
    /**
     * Default tunnel picker.
     */
    private final TunnelPicker tunnelPicker = new TunnelPicker();

    public PickManager() {
        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        gizmoController = Lookup.getDefault().lookup(GizmoController.class);
        
        dm = Lookup.getDefault().lookup(DisplayManager.class);
        camera = dm.getCamera(DisplayType.DEFAULT);
        
        pickMode = PickMode.RESIDUE;
        pickListeners = new ArrayList<>();

        windowTextController.addTextObject("center", "", 10, 10);
        
        addPickListener(structurePicker);
        addPickListener(tunnelPicker);
    }
    
    public PickMode getPickMode() {
        return pickMode;
    }

    public void setPickMode(PickMode pickMode) {
        this.pickMode = pickMode;
        firePickModeChanged();
    }
    
    public final void addPickListener(PickListener listener){
        pickListeners.add(listener);
    }

    public StructurePicker getStructurePicker() {
        return structurePicker;
    }

    public TunnelPicker getTunnelPicker() {
        return tunnelPicker;
    }
    
    private void firePickModeChanged() {
        for (PickListener listener : pickListeners){
            listener.pickModeChanged(pickMode);
        }
    }
    
    private void fireItemPicked(PickResult result) {
        for (PickListener listener : pickListeners){
            listener.itemPicked(result);
        }
    }

    public static float lineSphereIntersection(Vector3f center, float radius, Ray line) {
        Vector3f v = new Vector3f(center.x - line.getOrigin().x,
                center.y - line.getOrigin().y,
                center.z - line.getOrigin().z);
        float b = v.dot(line.getDirection()), disc = b * b - v.dot(v) + radius * radius;
        if (disc < 0) {
            return -1;
        }
        float d = (float) Math.sqrt(disc), t2 = b + d;
        if (t2 < 0) {
            return -1;
        }
        double t1 = b - d;
        return (float) (t1 > 0f ? t1 : t2 > 0f ? t2 : -Float.POSITIVE_INFINITY);
    }

    //returns both parameters, returns null if no intersection
    public static Vector2f dualLineSphereIntersection(Vector3f center, float radius, Ray line) {
        Vector3f v = new Vector3f(center.x - line.getOrigin().x,
                center.y - line.getOrigin().y,
                center.z - line.getOrigin().z);
        float b = v.dot(line.getDirection()), disc = b * b - v.dot(v) + radius * radius;
        if (disc < 0) {
            return null;
        }
        float d = (float) Math.sqrt(disc), t2 = b + d;
        float t1 = b - d;
        return new Vector2f(t1, t2);
    }

    //min-maxvalid ray parameter - for rejecting negative directions etc
    public static float lineLineDistance(Ray line1, Ray line2, float minValidRay1Parameter, float maxValidRay1Parameter, float minValidRay2Parameter, float maxValidRay2Parameter, Vector2f outParameters) {
        Vector3f w0 = new Vector3f(line1.getOrigin());
        w0.sub(line2.getOrigin());
        float a = line1.getDirection().dot(line1.getDirection());
        float b = line1.getDirection().dot(line2.getDirection());
        float c = line2.getDirection().dot(line2.getDirection());
        float d = w0.dot(line1.getDirection());
        float e = w0.dot(line2.getDirection());

        float over = a * c - b * b;
        if (over == 0f) {
            return Float.POSITIVE_INFINITY;
        }
        over = 1f / over;

        float us = b * e - c * d;
        float vs = a * e - b * d;
        float p1 = over * us;
        float p2 = over * vs;
        if (outParameters != null) {
            outParameters.x = p1;
            outParameters.y = p2;
        }
        if (p1 < minValidRay1Parameter || p2 < minValidRay2Parameter || p1 > maxValidRay1Parameter || p2 > maxValidRay2Parameter) {
            return Float.POSITIVE_INFINITY;
        }
        Vector3f u = new Vector3f(line1.getDirection());
        u.scale(us);
        Vector3f v = new Vector3f(line2.getDirection());
        v.scale(vs);
        u.sub(v);
        u.scale(over);
        u.add(w0);

        return u.length();
    }

    public static float lineLineDistance(Ray line1, Ray line2, float minValidRay1Parameter, float maxValidRay1Parameter, float minValidRay2Parameter, float maxValidRay2Parameter) {
        return lineLineDistance(line1, line2, minValidRay1Parameter, maxValidRay1Parameter, minValidRay2Parameter, maxValidRay2Parameter, null);
    }

    //returns parameter for the ray
    public static float linePlaneIntersection(Ray ray, Ray planeRay) {
        float ldotn = ray.getDirection().dot(planeRay.getDirection());
        if (ldotn == 0f) {
            return Float.POSITIVE_INFINITY;
        }
        Vector3f dif = new Vector3f(planeRay.getOrigin());
        dif.sub(ray.getOrigin());
        return dif.dot(planeRay.getDirection()) / ldotn;
    }

    /**
     * Handles gizmo picking.
     *
     * @param x x coordinate of the cursor
     * @param y y coordinate of the cursor
     * @param width viewport width
     * @param height viewport height
     * @param structures structures in question
     * 
     * @return {@code true} if a gizmo has been picked and its state has changed
     */
    public boolean doGizmoPick(int x, int y, int width, int height,
            Collection<RenderableStructure> structures) {
        
        return doGizmoPick(x, y, width, height, structures, true)
                || doGizmoPick(x, y, width, height, structures, false)
                || doGeneralGizmoPick(x, y, width, height, structures);
    }

    private boolean doGizmoPick(int mouseX, int mouseY, int width, int height,
            Collection<RenderableStructure> structures, boolean activeSiteGizmo) {
        
        Ray cameraRay = camera.computeRay(mouseX, mouseY, width, height);

        boolean picked = false;

        for (RenderableStructure rs : structures) {
            boolean gizmoActive = activeSiteGizmo ? rs.isActiveSiteGizmoActive() : rs.isGizmoActive();
            if (rs.isVisible() && (!rs.isLocked()) && gizmoActive) {
                Matrix4f transformation = new Matrix4f(rs.getTransformation());
                transformation.transpose();
                transformation.invert();
                Vector3f origin = new Vector3f(cameraRay.getOrigin());
                Vector3f direction = new Vector3f(cameraRay.getDirection());
                Vector4f origin4 = new Vector4f(origin.x, origin.y, origin.z, 1f);
                Vector4f direction4 = new Vector4f(direction.x, direction.y, direction.z, 0f);
                transformation.transform(origin4);
                rs.getRotation().transform(direction4);
                origin.set(origin4.x, origin4.y, origin4.z);
                direction.set(direction4.x, direction4.y, direction4.z);

                Ray transformedRay = new Ray();
                transformedRay.setDirection(direction);
                transformedRay.setOrigin(origin);

                Gizmo gizmo = activeSiteGizmo ? rs.getActiveSiteGizmo() : rs.getGizmo();
                //active site / structure scaling
                float gScale = activeSiteGizmo ? Gizmo.ACTIVE_SITE_GIZMO_SCALE : 1f;
                float gizmoDist = lineSphereIntersection(gizmo.getCenter(), (Gizmo.ARROW_BASE + Gizmo.ARROW_LENGTH) * gizmo.getScale() * gScale, transformedRay);
                boolean gizmoPicked;
                gizmo.setState(Gizmo.State.DEFAULT);
                if (gizmoDist > 0f) {
                    Gizmo.State oldState = gizmo.getState();
                    gizmoPicked = true;
                    Ray x = new Ray(gizmo.getCenter(), new Vector3f(1f, 0f, 0f));
                    Ray y = new Ray(gizmo.getCenter(), new Vector3f(0f, 1f, 0f));
                    Ray z = new Ray(gizmo.getCenter(), new Vector3f(0f, 0f, 1f));
                    float checkDist = 1.5f * Gizmo.ARROW_RADIUS * gizmo.getScale() * gScale;
                    float rotArcDist = Gizmo.CIRCLE_RADIUS * gizmo.getScale() * gScale;
                    float arcTolerance = checkDist;
                    float altRotTolerance = checkDist;
                    float transPlaneCheckDist = Gizmo.TRANSLATE_SQUARE_SIZE * gizmo.getScale() * gScale;

                    //2 planes for tolerance
                    int closestSquareIndex = -1;
                    Vector3f ix = new Vector3f(transformedRay.getDirection());
                    float dts = linePlaneIntersection(transformedRay, x);
                    float minDts = Float.MAX_VALUE;
                    ix.scale(dts);
                    ix.add(transformedRay.getOrigin());
                    ix.sub(gizmo.getCenter());
                    float dx = ix.length();
                    if (dts < minDts && ix.y < transPlaneCheckDist && ix.z < transPlaneCheckDist && ix.y > 0f && ix.z > 0f) {
                        closestSquareIndex = 0;
                        minDts = dts;
                    }
                    Vector3f iy = new Vector3f(transformedRay.getDirection());
                    dts = linePlaneIntersection(transformedRay, y);
                    iy.scale(dts);
                    iy.add(transformedRay.getOrigin());
                    iy.sub(gizmo.getCenter());
                    float dy = iy.length();
                    if (dts < minDts && iy.z < transPlaneCheckDist && iy.x < transPlaneCheckDist && iy.z > 0f && iy.x > 0f) {
                        closestSquareIndex = 1;
                        minDts = dts;
                    }
                    Vector3f iz = new Vector3f(transformedRay.getDirection());
                    dts = linePlaneIntersection(transformedRay, z);
                    iz.scale(dts);
                    iz.add(transformedRay.getOrigin());
                    iz.sub(gizmo.getCenter());
                    float dz = iz.length();
                    if (dts < minDts && iz.x < transPlaneCheckDist && iz.y < transPlaneCheckDist && iz.x > 0f && iz.y > 0f) {
                        closestSquareIndex = 2;
                        minDts = dts;
                    }

                    float maxT = (Gizmo.ARROW_BASE + Gizmo.ARROW_LENGTH) * gizmo.getScale() * gScale;
                    Vector2f paramsX = new Vector2f();
                    Vector2f paramsY = new Vector2f();
                    Vector2f paramsZ = new Vector2f();
                    float xDist = lineLineDistance(x, transformedRay, 0f, maxT, 0f, Float.POSITIVE_INFINITY, paramsX);
                    float yDist = lineLineDistance(y, transformedRay, 0f, maxT, 0f, Float.POSITIVE_INFINITY, paramsY);
                    float zDist = lineLineDistance(z, transformedRay, 0f, maxT, 0f, Float.POSITIVE_INFINITY, paramsZ);

                    //alternative circle picking
                    Vector2f rotIntersections = dualLineSphereIntersection(gizmo.getCenter(), (Gizmo.CIRCLE_RADIUS) * gizmo.getScale() * gScale, transformedRay);
                    boolean altRotX = false;
                    boolean altRotY = false;
                    boolean altRotZ = false;
                    if (rotIntersections != null) {
                        Vector3f s1 = new Vector3f(transformedRay.getDirection());
                        s1.scale(rotIntersections.x);
                        Vector3f s2 = new Vector3f(transformedRay.getDirection());
                        s2.scale(rotIntersections.y);
                        Vector3f i1 = new Vector3f(transformedRay.getOrigin());
                        i1.add(s1);
                        Vector3f i2 = new Vector3f(transformedRay.getOrigin());
                        i2.add(s2);

                        if (Math.abs(i1.x - gizmo.getCenter().x) < altRotTolerance || Math.abs(i2.x - gizmo.getCenter().x) < altRotTolerance) {
                            altRotX = true;
                        }

                        if (Math.abs(i1.y - gizmo.getCenter().y) < altRotTolerance || Math.abs(i2.y - gizmo.getCenter().y) < altRotTolerance) {
                            altRotY = true;
                        }

                        if (Math.abs(i1.x - gizmo.getCenter().z) < altRotTolerance || Math.abs(i2.z - gizmo.getCenter().z) < altRotTolerance) {
                            altRotZ = true;
                        }
                    }
                    if (closestSquareIndex == 0) {
                        gizmo.setState(Gizmo.State.TRANSLATE_YZ);
                        gizmo.setStartingDistance(ix.y);
                        gizmo.setStartingSecondaryDistance(ix.z);
                    } else if (closestSquareIndex == 1) {
                        gizmo.setState(Gizmo.State.TRANSLATE_ZX);
                        gizmo.setStartingDistance(iy.z);
                        gizmo.setStartingSecondaryDistance(iy.x);
                    } else if (closestSquareIndex == 2) {
                        gizmo.setState(Gizmo.State.TRANSLATE_XY);
                        gizmo.setStartingDistance(iz.x);
                        gizmo.setStartingSecondaryDistance(iz.y);
                    } else if (xDist < checkDist) {
                        gizmo.setState(Gizmo.State.TRANSLATE_X);
                        gizmo.setStartingDistance(paramsX.x);
                    } else if (yDist < checkDist) {
                        gizmo.setState(Gizmo.State.TRANSLATE_Y);
                        gizmo.setStartingDistance(paramsY.x);
                    } else if (zDist < checkDist) {
                        gizmo.setState(Gizmo.State.TRANSLATE_Z);
                        gizmo.setStartingDistance(paramsZ.x);
                    } else if (!activeSiteGizmo && (Math.abs(dx - rotArcDist) < arcTolerance || altRotX)) {
                        gizmo.setState(Gizmo.State.ROTATE_X);
                        gizmo.setStartingAngle((float) Math.atan2(ix.y, ix.z));
                    } else if (!activeSiteGizmo && (Math.abs(dy - rotArcDist) < arcTolerance || altRotY)) {
                        gizmo.setState(Gizmo.State.ROTATE_Y);
                        gizmo.setStartingAngle((float) Math.atan2(iy.z, iy.x));
                    } else if (!activeSiteGizmo && (Math.abs(dz - rotArcDist) < arcTolerance || altRotZ)) {
                        gizmo.setState(Gizmo.State.ROTATE_Z);
                        gizmo.setStartingAngle((float) Math.atan2(iz.x, iz.y));
                    } else {
                        gizmo.setState(Gizmo.State.DEFAULT);
                        gizmoPicked = false;
                    }

                    gizmoPicked = gizmoPicked && !oldState.equals(gizmo.getState());

                    if (gizmoPicked) {
                        gizmo.setStartingRotation(new Matrix4f(rs.getRotation()));
                        gizmo.setStartingInverseTransformation(transformation);
                        gizmo.setStartingTranslation(new Vector3f(rs.getTranslation()));
                    }
                    gizmo.setSelected(gizmoPicked);

                    picked = picked || gizmoPicked;
                }
            }
        }

        return picked;
    }

    private boolean doGeneralGizmoPick(int mouseX, int mouseY, int width, int height,
            Collection<RenderableStructure> structures) {
        
        Ray cameraRay = camera.computeRay(mouseX, mouseY, width, height);

        boolean picked = false;

        for (RenderableStructure rs : structures) {
            Set<Gizmo> gizmos = gizmoController.getStructureGizmos(rs.getStructure());

            if (gizmos == null) {
                continue;
            }

            for (Gizmo gizmo : gizmos) {
                if (rs.isVisible() && (!rs.isLocked()) && gizmo.isActive()) {
                    Matrix4f transformation = new Matrix4f(rs.getTransformation());
                    transformation.transpose();
                    transformation.invert();
                    Vector3f origin = new Vector3f(cameraRay.getOrigin());
                    Vector3f direction = new Vector3f(cameraRay.getDirection());
                    Vector4f origin4 = new Vector4f(origin.x, origin.y, origin.z, 1f);
                    Vector4f direction4 = new Vector4f(direction.x, direction.y, direction.z, 0f);
                    transformation.transform(origin4);
                    rs.getRotation().transform(direction4);
                    origin.set(origin4.x, origin4.y, origin4.z);
                    direction.set(direction4.x, direction4.y, direction4.z);

                    Ray transformedRay = new Ray();
                    transformedRay.setDirection(direction);
                    transformedRay.setOrigin(origin);

                    //active site / structure scaling
                    float gScale = 1f;
                    float gizmoDist = lineSphereIntersection(gizmo.getCenter(), (Gizmo.ARROW_BASE + Gizmo.ARROW_LENGTH) * gizmo.getScale() * gScale, transformedRay);
                    boolean gizmoPicked;
                    gizmo.setState(Gizmo.State.DEFAULT);
                    if (gizmoDist > 0f) {
                        Gizmo.State oldState = gizmo.getState();
                        gizmoPicked = true;
                        Ray x = new Ray(gizmo.getCenter(), new Vector3f(1f, 0f, 0f));
                        Ray y = new Ray(gizmo.getCenter(), new Vector3f(0f, 1f, 0f));
                        Ray z = new Ray(gizmo.getCenter(), new Vector3f(0f, 0f, 1f));
                        float checkDist = 1.5f * Gizmo.ARROW_RADIUS * gizmo.getScale() * gScale;
                        float transPlaneCheckDist = Gizmo.TRANSLATE_SQUARE_SIZE * gizmo.getScale() * gScale;

                        //2 planes for tolerance
                        int closestSquareIndex = -1;
                        Vector3f ix = new Vector3f(transformedRay.getDirection());
                        float dts = linePlaneIntersection(transformedRay, x);
                        float minDts = Float.MAX_VALUE;
                        ix.scale(dts);
                        ix.add(transformedRay.getOrigin());
                        ix.sub(gizmo.getCenter());
                        float dx = ix.length();
                        if (dts < minDts && ix.y < transPlaneCheckDist && ix.z < transPlaneCheckDist && ix.y > 0f && ix.z > 0f) {
                            closestSquareIndex = 0;
                            minDts = dts;
                        }
                        Vector3f iy = new Vector3f(transformedRay.getDirection());
                        dts = linePlaneIntersection(transformedRay, y);
                        iy.scale(dts);
                        iy.add(transformedRay.getOrigin());
                        iy.sub(gizmo.getCenter());
                        float dy = iy.length();
                        if (dts < minDts && iy.z < transPlaneCheckDist && iy.x < transPlaneCheckDist && iy.z > 0f && iy.x > 0f) {
                            closestSquareIndex = 1;
                            minDts = dts;
                        }
                        Vector3f iz = new Vector3f(transformedRay.getDirection());
                        dts = linePlaneIntersection(transformedRay, z);
                        iz.scale(dts);
                        iz.add(transformedRay.getOrigin());
                        iz.sub(gizmo.getCenter());
                        float dz = iz.length();
                        if (dts < minDts && iz.x < transPlaneCheckDist && iz.y < transPlaneCheckDist && iz.x > 0f && iz.y > 0f) {
                            closestSquareIndex = 2;
                            minDts = dts;
                        }

                        float maxT = (Gizmo.ARROW_BASE + Gizmo.ARROW_LENGTH) * gizmo.getScale() * gScale;
                        Vector2f paramsX = new Vector2f();
                        Vector2f paramsY = new Vector2f();
                        Vector2f paramsZ = new Vector2f();
                        float xDist = lineLineDistance(x, transformedRay, 0f, maxT, 0f, Float.POSITIVE_INFINITY, paramsX);
                        float yDist = lineLineDistance(y, transformedRay, 0f, maxT, 0f, Float.POSITIVE_INFINITY, paramsY);
                        float zDist = lineLineDistance(z, transformedRay, 0f, maxT, 0f, Float.POSITIVE_INFINITY, paramsZ);

                        if (closestSquareIndex == 0) {
                            gizmo.setState(Gizmo.State.TRANSLATE_YZ);
                            gizmo.setStartingDistance(ix.y);
                            gizmo.setStartingSecondaryDistance(ix.z);
                        } else if (closestSquareIndex == 1) {
                            gizmo.setState(Gizmo.State.TRANSLATE_ZX);
                            gizmo.setStartingDistance(iy.z);
                            gizmo.setStartingSecondaryDistance(iy.x);
                        } else if (closestSquareIndex == 2) {
                            gizmo.setState(Gizmo.State.TRANSLATE_XY);
                            gizmo.setStartingDistance(iz.x);
                            gizmo.setStartingSecondaryDistance(iz.y);
                        } else if (xDist < checkDist) {
                            gizmo.setState(Gizmo.State.TRANSLATE_X);
                            gizmo.setStartingDistance(paramsX.x);
                        } else if (yDist < checkDist) {
                            gizmo.setState(Gizmo.State.TRANSLATE_Y);
                            gizmo.setStartingDistance(paramsY.x);
                        } else if (zDist < checkDist) {
                            gizmo.setState(Gizmo.State.TRANSLATE_Z);
                            gizmo.setStartingDistance(paramsZ.x);
                        } else {
                            gizmo.setState(Gizmo.State.DEFAULT);
                            gizmoPicked = false;
                        }

                        gizmoPicked = gizmoPicked && !oldState.equals(gizmo.getState());

                        picked = picked || gizmoPicked;

                        if (gizmoPicked) {
                            gizmo.setStartingRotation(new Matrix4f(rs.getRotation()));
                            gizmo.setStartingInverseTransformation(transformation);
                            gizmo.setStartingTranslation(new Vector3f(rs.getTranslation()));
                            break;
                        }
                    }
                }
            }
        }

        return picked;
    }

    /**
     * Handles mouse movement with gizmo selected.
     *
     * @param x x coordinate of the cursor
     * @param y y coordinate of the cursor
     * @param width viewport width
     * @param height viewport height
     * @param structures structures in question
     */
    public void doGizmoTransform(int x, int y, int width, int height, Collection<RenderableStructure> structures) {
        doGizmoTransform(x, y, width, height, structures, true);
        doGizmoTransform(x, y, width, height, structures, false);
        doGeneralGizmoTransform(x, y, width, height, structures);
    }

    private void doGizmoTransform(int mouseX, int mouseY, int width, int height, Collection<RenderableStructure> renderableStructures, boolean activeSiteGizmo) {
        Ray cameraRay = camera.computeRay(mouseX, mouseY, width, height);

        for (RenderableStructure rs : renderableStructures) {
            Gizmo gizmo = activeSiteGizmo ? rs.getActiveSiteGizmo() : rs.getGizmo();

            //Matrix4f transformation = new Matrix4f(rs.getTransformation());
            //transformation.transpose();
            //transformation.setInverted();
            Matrix4f transformation = gizmo.getStartingInverseTransformation();
            Vector3f origin = new Vector3f(cameraRay.getOrigin());
            Vector3f direction = new Vector3f(cameraRay.getDirection());
            Vector4f origin4 = new Vector4f(origin.x, origin.y, origin.z, 1f);
            Vector4f direction4 = new Vector4f(direction.x, direction.y, direction.z, 0f);
            transformation.transform(origin4);
            //rs.getRotation().transform(direction4);
            Matrix4f rot = new Matrix4f(gizmo.getStartingRotation());
            //rot.transpose();
            rot.transform(direction4);
            origin.set(origin4.x, origin4.y, origin4.z);
            direction.set(direction4.x, direction4.y, direction4.z);

            Ray transformedRay = new Ray();
            transformedRay.setDirection(direction);
            transformedRay.setOrigin(origin);

            Ray x = new Ray(gizmo.getCenter(), new Vector3f(1f, 0f, 0f));
            Ray y = new Ray(gizmo.getCenter(), new Vector3f(0f, 1f, 0f));
            Ray z = new Ray(gizmo.getCenter(), new Vector3f(0f, 0f, 1f));

            Vector3f ix = new Vector3f(transformedRay.getDirection());
            ix.scale(linePlaneIntersection(transformedRay, x));
            ix.add(transformedRay.getOrigin());
            ix.sub(gizmo.getCenter());

            Vector3f iy = new Vector3f(transformedRay.getDirection());
            iy.scale(linePlaneIntersection(transformedRay, y));
            iy.add(transformedRay.getOrigin());
            iy.sub(gizmo.getCenter());

            Vector3f iz = new Vector3f(transformedRay.getDirection());
            iz.scale(linePlaneIntersection(transformedRay, z));
            iz.add(transformedRay.getOrigin());
            iz.sub(gizmo.getCenter());

            Vector2f params = new Vector2f();
            switch (gizmo.getState()) {
                case TRANSLATE_X:
                    lineLineDistance(x, transformedRay, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, params);
                    gizmo.computeDistance(params.x);
                    break;
                case TRANSLATE_Y:
                    lineLineDistance(y, transformedRay, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, params);
                    gizmo.computeDistance(params.x);
                    break;
                case TRANSLATE_Z:
                    lineLineDistance(z, transformedRay, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, params);
                    gizmo.computeDistance(params.x);
                    break;
                case ROTATE_X:
                    gizmo.computeAngle((float) Math.atan2(ix.y, ix.z));
                    break;
                case ROTATE_Y:
                    gizmo.computeAngle((float) Math.atan2(iy.z, iy.x));
                    break;
                case ROTATE_Z:
                    gizmo.computeAngle((float) Math.atan2(iz.x, iz.y));
                    break;
                case TRANSLATE_YZ:
                    gizmo.computeDistance(ix.y);
                    gizmo.computeSecondaryDistance(ix.z);
                    break;
                case TRANSLATE_ZX:
                    gizmo.computeDistance(iy.z);
                    gizmo.computeSecondaryDistance(iy.x);
                    break;
                case TRANSLATE_XY:
                    gizmo.computeDistance(iz.x);
                    gizmo.computeSecondaryDistance(iz.y);
                    break;
            }


        }
    }

    private void doGeneralGizmoTransform(int mouseX, int mouseY, int width, int height, Collection<RenderableStructure> renderableStructures) {
        Ray cameraRay = camera.computeRay(mouseX, mouseY, width, height);

        for (RenderableStructure rs : renderableStructures) {
            Set<Gizmo> gizmos = gizmoController.getStructureGizmos(rs.getStructure());

            if (gizmos == null) {
                continue;
            }

            for (Gizmo gizmo : gizmos) {
                //Matrix4f transformation = new Matrix4f(rs.getTransformation());
                //transformation.transpose();
                //transformation.setInverted();
                Matrix4f transformation = gizmo.getStartingInverseTransformation();
                Vector3f origin = new Vector3f(cameraRay.getOrigin());
                Vector3f direction = new Vector3f(cameraRay.getDirection());
                Vector4f origin4 = new Vector4f(origin.x, origin.y, origin.z, 1f);
                Vector4f direction4 = new Vector4f(direction.x, direction.y, direction.z, 0f);
                transformation.transform(origin4);
                //rs.getRotation().transform(direction4);
                Matrix4f rot = new Matrix4f(gizmo.getStartingRotation());
                //rot.transpose();
                rot.transform(direction4);
                origin.set(origin4.x, origin4.y, origin4.z);
                direction.set(direction4.x, direction4.y, direction4.z);

                Ray transformedRay = new Ray();
                transformedRay.setDirection(direction);
                transformedRay.setOrigin(origin);

                Ray x = new Ray(gizmo.getCenter(), new Vector3f(1f, 0f, 0f));
                Ray y = new Ray(gizmo.getCenter(), new Vector3f(0f, 1f, 0f));
                Ray z = new Ray(gizmo.getCenter(), new Vector3f(0f, 0f, 1f));

                Vector3f ix = new Vector3f(transformedRay.getDirection());
                ix.scale(linePlaneIntersection(transformedRay, x));
                ix.add(transformedRay.getOrigin());
                ix.sub(gizmo.getCenter());

                Vector3f iy = new Vector3f(transformedRay.getDirection());
                iy.scale(linePlaneIntersection(transformedRay, y));
                iy.add(transformedRay.getOrigin());
                iy.sub(gizmo.getCenter());

                Vector3f iz = new Vector3f(transformedRay.getDirection());
                iz.scale(linePlaneIntersection(transformedRay, z));
                iz.add(transformedRay.getOrigin());
                iz.sub(gizmo.getCenter());

                Vector2f params = new Vector2f();
                switch (gizmo.getState()) {
                    case TRANSLATE_X:
                        lineLineDistance(x, transformedRay, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, params);
                        gizmo.computeDistance(params.x);
                        break;
                    case TRANSLATE_Y:
                        lineLineDistance(y, transformedRay, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, params);
                        gizmo.computeDistance(params.x);
                        break;
                    case TRANSLATE_Z:
                        lineLineDistance(z, transformedRay, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, params);
                        gizmo.computeDistance(params.x);
                        break;
                    case ROTATE_X:
                        gizmo.computeAngle((float) Math.atan2(ix.y, ix.z));
                        break;
                    case ROTATE_Y:
                        gizmo.computeAngle((float) Math.atan2(iy.z, iy.x));
                        break;
                    case ROTATE_Z:
                        gizmo.computeAngle((float) Math.atan2(iz.x, iz.y));
                        break;
                    case TRANSLATE_YZ:
                        gizmo.computeDistance(ix.y);
                        gizmo.computeSecondaryDistance(ix.z);
                        break;
                    case TRANSLATE_ZX:
                        gizmo.computeDistance(iy.z);
                        gizmo.computeSecondaryDistance(iy.x);
                        break;
                    case TRANSLATE_XY:
                        gizmo.computeDistance(iz.x);
                        gizmo.computeSecondaryDistance(iz.y);
                        break;
                }
            }
        }
    }

    private boolean isControlDown() {
        // TODO:
        return false;
    }

    /**
     * Picks an atom from scene, according to cursor position on the screen.
     * Selects an element based on picked atom and currently active pick mode.
     *
     * @param x x coordinate of the cursor
     * @param y y coordinate of the cursor
     * @param width viewport width
     * @param height viewport height
     * @param structures structures to consider
     * @param select whether the picked atom should be selected
     * 
     * @return pick result
     */
    public PickResult doScreenPick(int x, int y, int width, int height,
            Collection<RenderableStructure> structures, boolean select) {
        
        float minDist = Float.MAX_VALUE;
        PickResult result = new PickResult();
        Ray cameraRay = camera.computeRay(x, y, width, height);

        for (RenderableStructure rs : structures) {
            if (!rs.isVisible()) {
                continue;
            }
            
            Structure structure = rs.getStructure();
            
            if (!structureController.tryLockStructureRead(structure)) {
                // structure is being modified
                continue;
            }
            try {
                Matrix4f transformation = new Matrix4f(rs.getTransformation());
                transformation.transpose();
                transformation.invert();
                Vector3f origin = new Vector3f(cameraRay.getOrigin());
                Vector3f direction = new Vector3f(cameraRay.getDirection());
                Vector4f origin4 = new Vector4f(origin.x, origin.y, origin.z, 1f);
                Vector4f direction4 = new Vector4f(direction.x, direction.y, direction.z, 0f);
                transformation.transform(origin4);
                rs.getRotation().transform(direction4);
                origin.set(origin4.x, origin4.y, origin4.z);
                direction.set(direction4.x, direction4.y, direction4.z);

                Ray transformedRay = new Ray();
                transformedRay.setDirection(direction);
                transformedRay.setOrigin(origin);

                List<ClipPlane> clipPlanes = clipPlaneManager.getEnabledClipPlanes(structure);
                NearPlane nearPlane = clipPlaneManager.getNearPlane(structure);

                Matrix4f modelMatrix = new Matrix4f(rs.getTransformation());
                modelMatrix.transpose();

                if (tunnelController.hasTunnels(structure)) {
                    RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
                    for (TunnelResult tRes : tunnelController.getTunnelResults(structure)) {
                        for (Tunnel tunnel : tRes.getTunnels()) {
                            RenderableTunnel rt = renderManager.getRenderableTunnel(tunnel);
                            if (rt == null || !rt.isVisible()) {
                                continue;
                            }

                            // TODO: Zahrnut jemnu interpolaciu, ak sa pri tuneloch bude pouzivat
                            for (TunnelSnapshot tsn : tunnel.getTunnelsInSnapshot(structure.getNearestSnaphotId())) {
                                for (int s = 0; s < tsn.getSphereCount(); s++) {
                                    Vector4f sphr = tsn.getSpheres().get(s);
                                    Vector3f center = new Vector3f(sphr.x, sphr.y, sphr.z);
                                    float r = sphr.w;
                                    Point3f p = new Point3f(sphr.x, sphr.y, sphr.z);
                                    modelMatrix.transform(p);

                                    boolean clipped = false;
                                    for (ClipPlane cp : clipPlanes) {
                                        if (clipped = cp.getEquation().dot(new Vector4f(p.x, p.y, p.z, 1)) < 0f) {
                                            break;
                                        }
                                    }
                                    if (clipped || nearPlane.getEquation().dot(new Vector4f(p.x, p.y, p.z, 1)) > 0f) {
                                        continue;
                                    }

                                    float dist = lineSphereIntersection(center, r, transformedRay);

                                    if (dist > 0 && dist < minDist) {
                                        minDist = dist;
                                        result.setItem(tunnel);
                                        result.setType(PickResult.TUNNEL);

                                        if (isControlDown()) {
                                            result.setIndex(s);
                                        } else {
                                            result.setIndex(-1);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (result.getType() == PickResult.TUNNEL) {
                    if (select) {
                        fireItemPicked(result);
                    }
                    
                    return result;
                }

                // VDW / balls and sticks
                float scale = rs.getMaxAtomRadiusScale();
                List<Vector3f> atomPositions = structure.getCurrentAtomPositions();
                
                for (Atom atom : structure.getAtoms()) {
                    float r = Chemistry.getElementVDWRadius(atom) * scale;
                    
                    Vector3f pos = atomPositions.get(atom.getId());
                    if (pos == null) {
                        continue;
                    }
                    
                    Point3f p = new Point3f(pos);
                    modelMatrix.transform(p);

                    // don't pick clipped atoms
                    boolean clipped = false;
                    for (ClipPlane cp : clipPlanes) {
                        clipped = cp.getEquation().dot(new Vector4f(p.x, p.y, p.z, 1)) < 0f;
                        if (clipped) {
                            break;
                        }
                    }
                    if (clipped || nearPlane.getEquation().dot(new Vector4f(p.x, p.y, p.z, 1)) > 0f) {
                        continue;
                    }

                    float dist = lineSphereIntersection(pos, r, transformedRay);
                    if (dist > 0 && dist < minDist) {
                        minDist = dist;
                        result.setItem(atom);
                        result.setType(PickResult.ATOM);
                    }
                }
            } finally {
                structureController.unlockStructureRead(structure);
            }
        }
        
        if (select) {
            fireItemPicked(result);
        }
        
        return result;
    }
    
    public class StructurePicker extends AbstractPicker {

        @Override
        protected void itemPickedImpl(PickResult result) {
            if (result.getType() != PickResult.ATOM) {
                return;
            }
            
            // related element based on current pick mode is selected
            Atom pickedAtom = (Atom) result.getItem();
            switch (pickMode) {
                case ATOM:
                    selectionController.invert(pickedAtom);
                    break;
                case RESIDUE:
                    selectionController.invert(pickedAtom.getResidue());
                    break;
                case CHAIN:
                    selectionController.invert(pickedAtom.getChain());
                    break;
                case SECONDARY_STRUCTURE:
                    Residue r = pickedAtom.getResidue();
                    Chain ch = r.getChain();
                    if (ch != null) {
                        SecondaryStructure ss = ch.getSecondaryStructure(r.getStructure().getCurrentKeyFrameSafe());
                        if (ss == null) {
                            try {
                                DSSP2.computeDSSP(r.getStructure(), r.getStructure().getCurrentKeyFrameSafe(), false);
                                ss = ch.getSecondaryStructure(r.getStructure().getCurrentKeyFrameSafe());
                            } catch (DSSPException ex) {
                                log.error("Computation of secondary structure failed", ex);
                                break;
                            }
                        }

                        SecondaryStructureElement elem = ss.getSecondaryStructureElement(r);

                        if (elem != null) {
                            Collection<Residue> resids = ch.getResiduesRange(elem.getStartIndex(), elem.getEndIndex());
                            selectionController.invert(resids);
                        }
                    }
                    break;
            }
            selectionController.setSelectionsChanged();
        }
        
    }
    
    public class TunnelPicker extends AbstractPicker {

        @Override
        protected void itemPickedImpl(PickResult result) {
            if (result.getType() != PickResult.TUNNEL) {
                return;
            }
            
            Tunnel tunnel = (Tunnel) result.getItem();
            if (tunnelController.isActive(tunnel)) {
                tunnelController.removeActiveTunnel(tunnel);
            } else {
                tunnelController.addActiveTunnel(tunnel);
            }
        }
        
    }
    
    private static abstract class AbstractPicker implements PickListener {

        protected boolean enabled = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        @Override
        public void pickModeChanged(PickMode mode) {
            // nothing
        }
        
        @Override
        public void itemPicked(PickResult result) {
            if (enabled) {
                itemPickedImpl(result);
            }
        }

        protected abstract void itemPickedImpl(PickResult result);
        
    }
    
}
