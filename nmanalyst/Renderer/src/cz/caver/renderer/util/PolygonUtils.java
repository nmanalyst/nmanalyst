package cz.caver.renderer.util;

import com.caversoft.core.vecmath.Segment3f;
import cz.caver.renderer.util.Polygon.Vertex;
import cz.visitlab.core.math.geometry.Plane3f;
import javax.vecmath.Point2f;
import javax.vecmath.Point3f;
import org.apache.commons.lang3.mutable.MutableFloat;

/**
 * This class provides utility methods for handling, mainly cutting, of
 * polygons.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public final class PolygonUtils {
    
    /**
     * Cuts a {@code polygon} by {@code plane}. The result of the cut can be
     * <i>positive</i> or <i>negative</i> when {@code polygon} lies completely
     * within the halfspace defined by {@code plane} and its normal or the other
     * halfspace. The result is both <i>positive</i> and <i>negative</i> when
     * {@code plane} intersects {@code polygon}.
     * 
     * @param polygon polygon
     * @param plane plane
     * 
     * @return result of the cut
     */
    public static CutResult cutPolygon(Polygon polygon, Plane3f plane) {
        Polygon plus = new Polygon();
        Polygon minus = new Polygon();
        Vertex first = polygon.getVertex(0);
        
        // process first vertex
        int side = plane.side(first.getPosition());
        if (side == 0) {
            // point lies within plane
            plus.add(first);
            minus.add(first);
        } else if (side > 0) {
            plus.add(first);
        } else /* side < 0 */ {
            minus.add(first);
        }
        
        // process all other vertices
        Vertex prev = first;
        int prevSide = side;
        for (int i = 1; i < polygon.getVertexCount(); i++) {
            Vertex v = polygon.getVertex(i);
            side = plane.side(v.getPosition());
            if (side == 0) {
                // point lies within plane
                plus.add(v);
                minus.add(v);
                prev = v;
                prevSide = 0;
            } else {
                if (side == -prevSide) {
                    // edge (prev, p) is cut by plane
                    MutableFloat t = new MutableFloat();
                    Segment3f segment = new Segment3f(prev.getPosition(), v.getPosition());
                    plane.intersection(segment, t);
                    Vertex result = interpolate(prev, v, t.getValue() / segment.length());
                    plus.add(result);
                    minus.add(result);
                }
                if (side > 0) {
                    plus.add(v);
                    prev = v;
                    prevSide = side;
                } else /* side < 0 */ {
                    minus.add(v);
                    prev = v;
                    prevSide = side;
                }
            }
        }
        
        // process last edge
        side = plane.side(first.getPosition());
        if (side == -prevSide) {
            // last Edge is cut by plane
            MutableFloat t = new MutableFloat();
            Segment3f segment = new Segment3f(prev.getPosition(), first.getPosition());
            plane.intersection(segment, t);
            Vertex result = interpolate(prev, first, t.getValue() / segment.length());
            plus.add(result);
            minus.add(result);
        }
        
        CutResult result;
        if (plus.getVertexCount() > 2 && minus.getVertexCount() > 2) {
            result = new CutResult(plus, minus);
        } else if (plus.getVertexCount() > 2) {
            result = new CutResult(CutResultType.PLUS, polygon);
        } else {
            result = new CutResult(CutResultType.MINUS, polygon);
        }
        return result;
    }
    
    private static Vertex interpolate(Vertex v0, Vertex v1, float t) {
        Point3f p = new Point3f();
        Point2f tc = new Point2f();
        p.interpolate(v0.getPosition(), v1.getPosition(), t);
        tc.interpolate(v0.getTexCoord(), v1.getTexCoord(), t);
        return new Vertex(p, tc);
    }
    
    public static enum CutResultType {
        PLUS, MINUS, BOTH
    }
    
    public static class CutResult {
        
        private CutResultType type;
        private Polygon plus;
        private Polygon minus;

        public CutResult(CutResultType type, Polygon polygon) {
            this.type = type;
            if (type == CutResultType.PLUS) {
                plus = polygon;
            } else {
                minus = polygon;
            }
        }
        
        public CutResult(Polygon plus, Polygon minus) {
            type = CutResultType.BOTH;
            this.plus = plus;
            this.minus = minus;
        }

        public CutResultType getType() {
            return type;
        }

        public Polygon getPlus() {
            return plus;
        }

        public Polygon getMinus() {
            return minus;
        }
        
    }
    
}
