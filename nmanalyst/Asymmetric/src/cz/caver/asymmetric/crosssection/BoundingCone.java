package cz.caver.asymmetric.crosssection;

import com.caversoft.core.vecmath.Plane3f;
import com.caversoft.core.vecmath.VecmathUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Minimal cone that bounds vectors.
 * Source: Optimal bounding cones of vectors in three dimensions.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BoundingCone {
    
    private static final float HALF_PI = (float) (Math.PI / 2.0);
    
    private Vector4f cone;

    public BoundingCone(Collection<Vector3f> vectors) {
        if (vectors.isEmpty()) {
            throw new IllegalArgumentException("vectors is empty");
        }
        
        List<Vector3f> points = normalize(vectors);
        
        // handle special cases
        if (vectors.size() == 1) {
            Vector3f p0 = points.get(0);
            cone = new Vector4f(p0.x, p0.y, p0.z, 1f);
            return;
        } else if (vectors.size() == 2) {
            Vector3f p0 = points.get(0);
            Vector3f p1 = points.get(1);
            cone = sphericalCircle(p0, p1);
            return;
        }
        
        if (sameHemisphere(points)) {
            cone = minSphericalCircle(points);
        } else {
            // TODO implement second algorithm
            throw new IllegalStateException("Vectors may not lie in the same hemisphere");
        }
    }
    
    public Vector4f getCone() {
        return cone;
    }
    
    private List<Vector3f> normalize(Collection<Vector3f> vectors) {
        List<Vector3f> normals = new ArrayList<>(vectors.size());
        
        for (Vector3f v : vectors) {
            Vector3f n = new Vector3f(v);
            n.normalize();
            normals.add(n);
        }
        
        return normals;
    }
    
    /**
     * Quick heuristics whether vectors lie in the same hemisphere when
     * projected a on unit sphere.
     * 
     * @param vectors
     * @return 
     */
    private boolean sameHemisphere(List<Vector3f> vectors) {
        Vector3f v0 = vectors.get(0);
        
        for (int i = 1; i < vectors.size(); i++) {
            Vector3f vi = vectors.get(i);
            if (v0.dot(vi) > HALF_PI) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * Input: A set S of n points on S2.
     * Output: A minimum-radius spherical circle on S2 that fully contains S.
     * 
     * @param points
     * @return 
     */
    private Vector4f minSphericalCircle(List<Vector3f> points) {
        // compute a random permutation p1, . . . ,pn of the points in S.
        // let c2 be the smallest spherical circle enclosing {p1,p2}.
        Vector4f c = sphericalCircle(points.get(0), points.get(1));
        for (int i = 2; i < points.size(); i++) {
            Vector3f pi = points.get(i);
            if (!sphericalCircleContains(c, pi)) {
                c = minSphericalCircleWithPoint(points.subList(0, i), pi);
            }
        }
        return c;
    }
    
    /**
     * Input: A set S of n points on S2, and a point q s.t. there exists an
     * enclosing spherical circle of S that passes through q.
     * Output: The minimum-radius spherical circle on S2 that fully contains
     * S and that passes through q.
     * 
     * @param points
     * @param q
     * @return 
     */
    private Vector4f minSphericalCircleWithPoint(List<Vector3f> points, Vector3f q) {
        // compute a random permutation p1, . . . ,pn of the points in S.
        // let c1 be the smallest spherical circle enclosing {p1,q}.
        Vector4f c = sphericalCircle(points.get(0), q);
        for (int i = 1; i < points.size(); i++) {
            Vector3f pi = points.get(i);
            if (!sphericalCircleContains(c, pi)) {
                c = minSphericalCircleWithTwoPoints(points.subList(0, i), pi, q);
            }
        }
        return c;
    }
     
    /**
     * Input: A set S of n points on S2, and two points q1,q2 s.t. there exists
     * an enclosing spherical circle of S that passes through q1 and q2.
     * Output: The minimum-radius spherical circle on S2 that fully contains S
     * and that passes through q1 and q2.
     * 
     * @param points
     * @param q1
     * @param q2
     * @return 
     */
    private Vector4f minSphericalCircleWithTwoPoints(List<Vector3f> points, Vector3f q1, Vector3f q2) {
        // lompute a random permutation p1, . . . ,pn of the points in S.
        // let c0 be the smallest spherical circle enclosing {q1,q2}.
        Vector4f c = sphericalCircle(q1, q2);
        for (int i = 0; i < points.size(); i++) {
            Vector3f pi = points.get(i);
            if (!sphericalCircleContains(c, pi)) {
                c = sphericalCircle(q1, q2, pi);
            }
        }
        return c;
    }
    
    private Vector4f sphericalCircle(Vector3f p0, Vector3f p1) {
        Vector4f c = new Vector4f();
        // normal
        c.x = p0.x + p1.x;
        c.y = p0.y + p1.y;
        c.z = p0.z + p1.z;
        c.normalize();
        // radius
        c.w = c.x * p0.x + c.y * p0.y + c.z * p0.z;
        return c;
    }
    
    private Vector4f sphericalCircle(Vector3f p0, Vector3f p1, Vector3f p2) {
        // circle plane
        Plane3f plane = new Plane3f(new Point3f(p0), new Point3f(p1), new Point3f(p2));
        plane.normalize();
        // radius
        float r = VecmathUtils.dot(plane.n, p0);
        Vector4f c = new Vector4f(plane.n.x, plane.n.y, plane.n.z, r);
        if (r < 0) {
            // make the normal face the same direction as input points
            c.scale(-1f);
        }
        return c;
    }
    
    private boolean sphericalCircleContains(Vector4f c, Vector3f p) {
        return c.x * p.x + c.y * p.y + c.z * p.z >= c.w;
    }
    
}
