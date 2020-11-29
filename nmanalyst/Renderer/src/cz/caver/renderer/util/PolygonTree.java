package cz.caver.renderer.util;

import cz.visitlab.core.math.geometry.Plane3f;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import javax.vecmath.Vector3f;

/**
 * BSP tree of polygons. Used for correct rendering of transparent clip planes.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class PolygonTree<T> {
    
    private Plane3f cut;
    private PolygonTree<T> plus;
    private PolygonTree<T> minus;
    private Polygon polygon;
    private T attribute;
    
    private PolygonTree(Plane3f cut, Polygon polygon, T attribute) {
        this.cut = cut;
        this.polygon = polygon;
        this.attribute = attribute;
        plus = minus = null;
    }
    
    private PolygonTree(Plane3f cut, PolygonTree<T> plus, PolygonTree<T> minus, Polygon polygon, T attribute) {
        this.cut = cut;
        this.plus = plus;
        this.minus = minus;
        this.polygon = polygon;
        this.attribute = attribute;
    }
    
    public static <T> PolygonTree<T> build(Map<Polygon, T> polygons) {
        // sort polygons by angle between its normal and z-axis
        SortedMap<Polygon, T> sorted = new TreeMap<>(new Comparator<Polygon>() {
            
            private final Vector3f Z_AXIS = new Vector3f(0f, 0f, 1f);
            private Plane3f p1 = new Plane3f();
            private Plane3f p2 = new Plane3f();
            
            @Override
            public int compare(Polygon o1, Polygon o2) {
                p1.set(o1.getPosition(0), o1.getPosition(1), o1.getPosition(2));
                p2.set(o2.getPosition(0), o2.getPosition(1), o2.getPosition(2));
                p1.normalize();
                p2.normalize();
                int result = Float.compare(p2.n.dot(Z_AXIS), p1.n.dot(Z_AXIS));
                if (result == 0) {
                    result = Float.compare(p1.d, p2.d);
                }
                return result;
            }
        });
        
        sorted.putAll(polygons);
        
        return buildImpl(sorted);
    }
    
    private static <T> PolygonTree<T> buildImpl(SortedMap<Polygon, T> polygons) {
        // calculate plane of cutting polygon
        Iterator<Map.Entry<Polygon, T>> polygonsIt = polygons.entrySet().iterator();
        Map.Entry<Polygon, T> first = polygonsIt.next();
        Polygon cutPolygon = first.getKey();
        
        Plane3f cut = new Plane3f(cutPolygon.getPosition(0), cutPolygon.getPosition(1), cutPolygon.getPosition(2));
        cut.normalize();
        
        if (polygons.size() == 1) {
            // build leaf
            return new PolygonTree<>(cut, cutPolygon, first.getValue());
        }
        
        Map<Polygon, T> plus = new LinkedHashMap<>();
        Map<Polygon, T> minus = new LinkedHashMap<>();
        while (polygonsIt.hasNext()) {
            Map.Entry<Polygon, T> polygon = polygonsIt.next();
            
            PolygonUtils.CutResult result = PolygonUtils.cutPolygon(polygon.getKey(), cut);
            
            if (result.getType() == PolygonUtils.CutResultType.BOTH) {
                plus.put(result.getPlus(), polygon.getValue());
                minus.put(result.getMinus(), polygon.getValue());
            } else if (result.getType() == PolygonUtils.CutResultType.PLUS) {
                plus.put(result.getPlus(), polygon.getValue());
            } else /* result.getType() == PolygonUtils.CutResultType.MINUS */ {
                minus.put(result.getMinus(), polygon.getValue());
            }
        }
        
        PolygonTree<T> plusTree = null;
        PolygonTree<T> minusTree = null;
        if (!plus.isEmpty()) {
            plusTree = build(plus);
        }
        if (!minus.isEmpty()) {
            minusTree = build(minus);
        }
        
        return new PolygonTree<>(cut, plusTree, minusTree, cutPolygon, first.getValue());
    }

    public Plane3f getCut() {
        return cut;
    }

    public Polygon getPolygon() {
        return polygon;
    }

    public T getAttribute() {
        return attribute;
    }
    
    public boolean hasPlus() {
        return plus != null;
    }
    
    public boolean hasMinus() {
        return minus != null;
    }
    
    public boolean isLeaf() {
        return plus == null && minus == null;
    }
    
    public Map<Polygon, T> getPolygons() {
        Map<Polygon, T> polygons = new LinkedHashMap<>();
        getPolygons(polygons);
        return polygons;
    }
    
    private void getPolygons(Map<Polygon, T> polygons) {
        if (minus != null) {
            minus.getPolygons(polygons);
        }
        polygons.put(polygon, attribute);
        if (plus != null) {
            plus.getPolygons(polygons);
        }
    }
    
}
