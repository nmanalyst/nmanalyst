package cz.caver.nma.renderer;

import cz.caver.renderer.buffer.ColoredGeomBuffer;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;

public class ArrowBuffer extends ColoredGeomBuffer {

    // colors
    private static final Vector3f X_COLOR = new Vector3f(0.976f, 0.498f, 0f);

    // geometry
    private static final Point3f ORIGIN = new Point3f(0f, 0f, 0f);
    private static final Vector3f X_AXIS = new Vector3f(1f, 0f, 0f);

    // global constants
    public static final int AXES_OFFSET = 0;
    public static final int AXES_VERTEX_COUNT = 12;
    public static final int TRANSLATE_OFFSET = AXES_VERTEX_COUNT;
    public static final int TRANSLATE_VERTEX_COUNT = 24;
    public static final int ARROWS_OFFSET = TRANSLATE_OFFSET + TRANSLATE_VERTEX_COUNT;

    public static float SIZE = .25f;
    public static float ARROW_BASE = SIZE;
    public static float ARROW_LENGTH = SIZE * .2f;
    public static float ARROW_RADIUS = SIZE * .05f;

    // instance constants
    public final int ARROWS_VERTEX_COUNT;

    public ArrowBuffer(int arrowSegments) {
        super(capacity(arrowSegments), false);
        // constants
        ARROWS_VERTEX_COUNT = (arrowSegments + 2);
        // init gizmo geometry
        generateGeometry(arrowSegments);
    }

    private static int capacity(int arrowSegments) {
        int arrowsVertexCount = (arrowSegments + 2);
        return AXES_VERTEX_COUNT + TRANSLATE_VERTEX_COUNT + arrowsVertexCount;
    }

    private void generateGeometry(int arrowSegments) {
        // tail
        addColoredVertex(ORIGIN, X_COLOR);
        addColoredVertex(X_AXIS, X_COLOR);

        // todo move up and make final
        ARROW_BASE = 0.75f;
        ARROW_RADIUS = SIZE * 0.5f;
        ARROW_LENGTH = 0.25f;

        // arrow head
        addColoredVertex(ArrowBuffer.ARROW_BASE + ArrowBuffer.ARROW_LENGTH, 0f, 0f, X_COLOR.x, X_COLOR.y, X_COLOR.z);
        for (int i = arrowSegments; i >= 0; i--) {
            double angle = (2.0 * Math.PI * i) / arrowSegments;
            addColoredVertex(ArrowBuffer.ARROW_BASE,
                    ArrowBuffer.ARROW_RADIUS * (float) Math.cos(angle),
                    ArrowBuffer.ARROW_RADIUS * (float) Math.sin(angle),
                    X_COLOR.x, X_COLOR.y, X_COLOR.z);
        }
        // Arrow_Base is the point where the tail meets the head
        addColoredVertex(ArrowBuffer.ARROW_BASE, 0f, 0f, X_COLOR.x, X_COLOR.y, X_COLOR.z);
        for (int i = 0; i <= arrowSegments; i++) {
            double angle = (2.0 * Math.PI * i) / arrowSegments;
            addColoredVertex(ArrowBuffer.ARROW_BASE,
                    ArrowBuffer.ARROW_RADIUS * (float) Math.cos(angle),
                    ArrowBuffer.ARROW_RADIUS * (float) Math.sin(angle),
                    X_COLOR.x, X_COLOR.y, X_COLOR.z);
        }

        //addColoredVertex(ArrowBuffer.ARROW_BASE, ArrowBuffer.ARROW_RADIUS, 0f,
        //        X_COLOR.x, X_COLOR.y, X_COLOR.z);
    }

}
