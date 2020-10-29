package cz.caver.renderer.buffer;

import cz.caver.controller.gizmo.Gizmo;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;

/**
 * Geometry buffer containing gizmo geometry.
 * TODO get colors from Color module.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class GizmoBuffer extends ColoredGeomBuffer {

    // colors
    private static final Vector3f X_COLOR = new Vector3f(0.976f, 0.498f, 0f);
    private static final Vector3f Y_COLOR = new Vector3f(0.403f, 0.731f, 0.710f);
    private static final Vector3f Z_COLOR = new Vector3f(0.133f, 0.325f, 0.470f);
    private static final Vector3f ACTIVE_COLOR = new Vector3f(1f, 1f, 0f);
    
    // geometry
    private static final Point3f ORIGIN = new Point3f(0f, 0f, 0f);
    private static final Vector3f X_AXIS = new Vector3f(1f, 0f, 0f);
    private static final Vector3f Y_AXIS = new Vector3f(0f, 1f, 0f);
    private static final Vector3f Z_AXIS = new Vector3f(0f, 0f, 1f);
    
    // global constants
    public static final int AXES_OFFSET = 0;
    public static final int AXES_VERTEX_COUNT = 12;
    public static final int TRANSLATE_OFFSET = AXES_VERTEX_COUNT;
    public static final int TRANSLATE_VERTEX_COUNT = 24;
    public static final int ARROWS_OFFSET = TRANSLATE_OFFSET + TRANSLATE_VERTEX_COUNT;
    
    // instance constants
    public final int ARROWS_VERTEX_COUNT;
    public final int ARCS_OFFSET;
    public final int ARCS_VERTEX_COUNT;
    
    public GizmoBuffer(int arrowSegments) {
        this(0, arrowSegments);
    }
    
    public GizmoBuffer(int circleSegments, int arrowSegments) {
        super(capacity(circleSegments, arrowSegments), false);
        // constants
        ARROWS_VERTEX_COUNT = 3 * (arrowSegments + 2);
        ARCS_OFFSET = ARROWS_OFFSET + ARROWS_VERTEX_COUNT;
        ARCS_VERTEX_COUNT = 6 * circleSegments;
        // init gizmo geometry
        generateGeometry(circleSegments, arrowSegments);
    }
    
    private static int capacity(int circleSegments, int arrowSegments) {
        int arrowsVertexCount = 3 * (arrowSegments + 2);
        int arcsVertexCount = 6 * circleSegments;
        return AXES_VERTEX_COUNT + TRANSLATE_VERTEX_COUNT
                + arrowsVertexCount + arcsVertexCount;
    }
    
    private void generateGeometry(int circleSegments, int arrowSegments) {
        // axes
        addColoredVertex(ORIGIN, X_COLOR);
        addColoredVertex(X_AXIS,  X_COLOR);
        addColoredVertex(ORIGIN, Y_COLOR);
        addColoredVertex(Y_AXIS,  Y_COLOR);
        addColoredVertex(ORIGIN, Z_COLOR);
        addColoredVertex(Z_AXIS,  Z_COLOR);
        
        // active axes
        addColoredVertex(ORIGIN, ACTIVE_COLOR);
        addColoredVertex(X_AXIS,  ACTIVE_COLOR);
        addColoredVertex(ORIGIN, ACTIVE_COLOR);
        addColoredVertex(Y_AXIS,  ACTIVE_COLOR);
        addColoredVertex(ORIGIN, ACTIVE_COLOR);
        addColoredVertex(Z_AXIS,  ACTIVE_COLOR);
        
        // translate squares
        generateSquares(this, Z_COLOR, X_COLOR, Y_COLOR);
        generateSquares(this, ACTIVE_COLOR, ACTIVE_COLOR, ACTIVE_COLOR);
        
        // x arrow head
        addColoredVertex(Gizmo.ARROW_BASE + Gizmo.ARROW_LENGTH, 0f, 0f,
                X_COLOR.x, X_COLOR.y, X_COLOR.z);
        for (int i = 0; i < arrowSegments; i++) {
            double angle = (2.0 * Math.PI * i) / arrowSegments;
            addColoredVertex(Gizmo.ARROW_BASE,
                    Gizmo.ARROW_RADIUS * (float) Math.cos(angle),
                    Gizmo.ARROW_RADIUS * (float) Math.sin(angle),
                    X_COLOR.x, X_COLOR.y, X_COLOR.z);
        }
        addColoredVertex(Gizmo.ARROW_BASE, Gizmo.ARROW_RADIUS, 0f,
                X_COLOR.x, X_COLOR.y, X_COLOR.z);
        
        // y arrow head
        addColoredVertex(0f, Gizmo.ARROW_BASE + Gizmo.ARROW_LENGTH, 0f,
                Y_COLOR.x, Y_COLOR.y, Y_COLOR.z);
        for (int i = 0; i < arrowSegments; i++) {
            double angle = (2.0 * Math.PI * i) / arrowSegments;
            addColoredVertex(Gizmo.ARROW_RADIUS * (float) Math.cos(angle),
                    Gizmo.ARROW_BASE,
                    Gizmo.ARROW_RADIUS * (float) Math.sin(angle),
                    Y_COLOR.x, Y_COLOR.y, Y_COLOR.z);
        }
        addColoredVertex(Gizmo.ARROW_RADIUS, Gizmo.ARROW_BASE, 0f,
                Y_COLOR.x, Y_COLOR.y, Y_COLOR.z);
        
        // z arrow head
        addColoredVertex(0f, 0f, Gizmo.ARROW_BASE + Gizmo.ARROW_LENGTH,
                Z_COLOR.x, Z_COLOR.y, Z_COLOR.z);
        for (int i = 0; i < arrowSegments; i++) {
            double angle = (2.0 * Math.PI * i) / arrowSegments;
            addColoredVertex(Gizmo.ARROW_RADIUS * (float) Math.cos(angle),
                    Gizmo.ARROW_RADIUS * (float) Math.sin(angle),
                    Gizmo.ARROW_BASE,
                    Z_COLOR.x, Z_COLOR.y, Z_COLOR.z);
        }
        addColoredVertex(Gizmo.ARROW_RADIUS, 0f, Gizmo.ARROW_BASE,
                Z_COLOR.x, Z_COLOR.y, Z_COLOR.z);
        
        // arcs
        generateCircles(this, circleSegments, X_COLOR, Y_COLOR, Z_COLOR);
        generateCircles(this, circleSegments, ACTIVE_COLOR, ACTIVE_COLOR, ACTIVE_COLOR);
    }
    
    private void generateCircles(ColoredGeomBuffer buffer, int circleSegments,
            Vector3f xColor, Vector3f yColor, Vector3f zColor) {
        for (int i = 0; i < circleSegments; i++) {
            double angle = (2.0 * Math.PI * i) / circleSegments;
            buffer.addColoredVertex(0f,
                    Gizmo.CIRCLE_RADIUS * (float) Math.cos(angle),
                    Gizmo.CIRCLE_RADIUS * (float) Math.sin(angle),
                    xColor.x, xColor.y, xColor.z);
        }
        for (int i = 0; i < circleSegments; i++) {
            double angle = (2.0 * Math.PI * i) / circleSegments;
            buffer.addColoredVertex(Gizmo.CIRCLE_RADIUS * (float) Math.cos(angle),
                    0f,
                    Gizmo.CIRCLE_RADIUS * (float) Math.sin(angle),
                    yColor.x, yColor.y, yColor.z);
        }
        for (int i = 0; i < circleSegments; i++) {
            double angle = (2.0 * Math.PI * i) / circleSegments;
            buffer.addColoredVertex(Gizmo.CIRCLE_RADIUS * (float) Math.cos(angle),
                    Gizmo.CIRCLE_RADIUS * (float) Math.sin(angle),
                    0f,
                    zColor.x, zColor.y, zColor.z);
        }
    }
    
    private void generateSquares(ColoredGeomBuffer buffer,
            Vector3f xColor, Vector3f yColor, Vector3f zColor) {
        Vector3f corner = new Vector3f();
        
        corner.add(X_AXIS, Y_AXIS);
        buffer.addColoredVertex(ORIGIN, xColor);
        buffer.addColoredVertex(X_AXIS, xColor);
        buffer.addColoredVertex(corner, xColor);
        buffer.addColoredVertex(Y_AXIS, xColor);

        corner.add(Y_AXIS, Z_AXIS);
        buffer.addColoredVertex(ORIGIN, yColor);
        buffer.addColoredVertex(Y_AXIS, yColor);
        buffer.addColoredVertex(corner, yColor);
        buffer.addColoredVertex(Z_AXIS, yColor);
        
        corner.add(X_AXIS, Z_AXIS);
        buffer.addColoredVertex(ORIGIN, zColor);
        buffer.addColoredVertex(X_AXIS, zColor);
        buffer.addColoredVertex(corner, zColor);
        buffer.addColoredVertex(Z_AXIS, zColor);
    }
    
}
