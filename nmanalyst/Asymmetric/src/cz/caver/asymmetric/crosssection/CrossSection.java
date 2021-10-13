package cz.caver.asymmetric.crosssection;

import com.caversoft.core.vecmath.Segment3f;
import com.caversoft.core.vecmath.Segment3i;
import com.caversoft.core.utilities.Tools;
import cz.visitlab.asymmetric.crosssection.Volume;
import cz.visitlab.core.math.geometry.Intersection;
import cz.visitlab.core.math.geometry.Plane3f;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.*;

/**
 * Methods for computing cross-sections from volumes directly. It was superseded
 * by computing cross-sections from smoothed meshes obtained from the volumes.
 * 
 * @author Jan Byska
 * @author Adam Jurcik
 * 
 * @deprecated Experimental code only.
 */
@Deprecated
public class CrossSection {

    private Plane3f plane;
    private Point3f center;
    private Set<Point3f> points = new HashSet<>();
    private List<Point2f> result = new ArrayList<>();
    private Point3f a;
    private Point3f b;

    public Point3f getLower() {
        return a;
    }

    public Point3f getUpper() {
        return b;
    }
    
    public void compute(Volume cells, Point3f min, Point3f max, float scale, Point3f center, Plane3f plane) {
        this.center = new Point3f(center);
        this.plane = new Plane3f(plane);
        
        points.clear();

        // compute the plane and the whole bounding box intersections
        List<Segment3f> aabbEdges = getAABBEdges(min, max);
        List<Point3f> intersections = new ArrayList<>();
        Point3f intersection = new Point3f();
        for (Segment3f segment : aabbEdges) {
            if (this.plane.intersection(segment, intersection) == Intersection.POINT) {
                intersections.add(new Point3f(intersection));
            }
        }
        
//        center = new Point3f(0f, 0f, 0f);
//        // find the center of the plane inside of the AABB
//        for (Point3f p : intersections) {
//            center.add(p);
//        }
//        center.scale(1f / intersections.size());

        // find the min and max cords of AABB
        if (intersections.size() < 3) {
            // TODO: Log
            return;
        }

        a = new Point3f(min);
        b = new Point3f(max);

        min = new Point3f(min);
        max = new Point3f(max);
        
        // transform AABB & the plane to low boolean grid space
        this.center.sub(min);
        this.center.scale(scale);
        this.plane.set(this.center);
        max.sub(min);
        max.scale(scale);
        min.set(0f, 0f, 0f);

        // change the boundaries to avoid the out of range exception
        min = Tools.max(Tools.floor(min), new Point3f());
        // - 1 is necessary because of the checkEdge method
        max = Tools.min(Tools.ceil(max), Tools.toPoint3f(cells.getSize()));

        // compute AABB that contains cutting plane
//        BoundingBox aabb = Cut.getPlaneAABB(plane.n, center, this.dimension);
//        Point3d lower = new Point3d();
//        Point3d upper = new Point3d();
//        aabb.getLower(lower);
//        aabb.getUpper(upper);
//        aabb.getLower(a);
//        aabb.getUpper(u);
//
//        a.scale(grid.getDensity());
//        a.sub(Tools.toVector3d(grid.getTranslation()));
//
//        u.scale(grid.getDensity());
//        u.sub(Tools.toVector3d(grid.getTranslation()));
//
//        lower = Tools.floor(lower);
//        lower = Tools.max(lower, new Point3d());
//        upper = Tools.ceil(upper);
//        upper = Tools.min(upper, new Point3d(grid.getVoxelsCount().x, grid.getVoxelsCount().y, grid.getVoxelsCount().z));

        Point3i imin = Tools.toPoint3i(min);
        Point3i imax = Tools.toPoint3i(max);

//        System.out.println(String.format("--- Calculating cut in [%d %d %d] -> [%d %d %d] ---", imin.x, imin.y, imin.z, imax.x, imax.y, imax.z));
//        System.out.println(String.format("N: [%g %g %g]", plane.n.x, plane.n.y, plane.n.z));

        for (int z = imin.z; z < imax.z; z++) {
            for (int y = imin.y; y < imax.y; y++) {
                for (int x = imin.x; x < imax.x; x++) {
                    if (cells.get(x, y, z)) {
                        unitCubePlaneIntersection(x, y, z);
                    }
                }
            }
        }

        // project resulting points to basis of plane
        Matrix3f basis = this.plane.getBasis();
        Vector3f right = new Vector3f();
        Vector3f up = new Vector3f();
        basis.getRow(0, right);
        basis.getRow(1, up);

        float invScale = 1 / scale;
        for (Point3f point : points) {
            final Point3f centered = new Point3f(point);
            Point2f transformed = new Point2f();
            centered.sub(this.center);
            transformed.x = invScale * Tools.dot(centered, right);
            transformed.y = invScale * Tools.dot(centered, up);
            result.add(transformed);
        }
    }

    private List<Segment3f> getAABBEdges(Point3f min, Point3f max) {
        List<Segment3f> edges = new ArrayList<>();
        
        Point3f p1 = new Point3f(min.x, min.y, max.z);
        Point3f p2 = new Point3f(min.x, max.y, min.z);
        Point3f p3 = new Point3f(min.x, max.y, max.z);
        Point3f p4 = new Point3f(max.x, min.y, min.z);
        Point3f p5 = new Point3f(max.x, min.y, max.z);
        Point3f p6 = new Point3f(max.x, max.y, min.z);
        
        // add min.x edges
        edges.add(new Segment3f(min, p2));
        edges.add(new Segment3f(p1, p3));
        edges.add(new Segment3f(min, p1));
        edges.add(new Segment3f(p2, p3));
        
        // add max.x edges
        edges.add(new Segment3f(p4, p6));
        edges.add(new Segment3f(p5, max));
        edges.add(new Segment3f(p4, p5));
        edges.add(new Segment3f(p6, max));
        
        // add min.y and max.y edges
        edges.add(new Segment3f(min, p4));
        edges.add(new Segment3f(p1, p5));
        edges.add(new Segment3f(p2, p6));
        edges.add(new Segment3f(p3, max));
        
        return edges;
    }
    
    private void unitCubePlaneIntersection(int minX, int minY, int minZ) {
        Segment3i segment = new Segment3i();

        // intersect with all x edges
        segment.v.set(1, 0, 0);
        segment.p.set(minX, minY, minZ);
        edgeIntersection(segment);
        segment.p.set(minX, minY + 1, minZ);
        edgeIntersection(segment);
        segment.p.set(minX, minY, minZ + 1);
        edgeIntersection(segment);
        segment.p.set(minX, minY + 1, minZ + 1);
        edgeIntersection(segment);

        // intersect with all y edges
        segment.v.set(0, 1, 0);
        segment.p.set(minX, minY, minZ);
        edgeIntersection(segment);
        segment.p.set(minX + 1, minY, minZ);
        edgeIntersection(segment);
        segment.p.set(minX, minY, minZ + 1);
        edgeIntersection(segment);
        segment.p.set(minX + 1, minY, minZ + 1);
        edgeIntersection(segment);

        // intersect with all z edges
        segment.v.set(0, 0, 1);
        segment.p.set(minX, minY, minZ);
        edgeIntersection(segment);
        segment.p.set(minX + 1, minY, minZ);
        edgeIntersection(segment);
        segment.p.set(minX, minY + 1, minZ);
        edgeIntersection(segment);
        segment.p.set(minX + 1, minY + 1, minZ);
        edgeIntersection(segment);
    }

    private void edgeIntersection(Segment3i edge) {
        final Segment3f segment = new Segment3f();
        final Point3f result = new Point3f();
        segment.v.set(edge.v.x, edge.v.y, edge.v.z);
        segment.p.set(edge.p.x, edge.p.y, edge.p.z);
        segment.t0 = 0f;
        segment.t1 = 1f;
        if (plane.intersection(segment, result) == Intersection.POINT) {
            points.add(new Point3f(result));
        }
    }

    public static List<Point3f> createPlane(Vector3f normal, Point3f position, float size, int patches) {
        Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f side = new Vector3f();
        side.cross(up, normal);
        side.normalize();
        up.cross(normal, side);
        up.normalize();

        float half = size / 2.0f;

        Point3f topLeft = new Point3f(position);
        topLeft.scaleAdd(half, up, topLeft);
        topLeft.scaleAdd(-half, side, topLeft);

        Point3f topRight = new Point3f(topLeft);
        topRight.scaleAdd(size, side, topRight);
        Point3f bottomLeft = new Point3f(topLeft);
        bottomLeft.scaleAdd(-size, up, bottomLeft);

        List<Point3f> lines = new ArrayList<>(2 * (patches + 1));

        for (int i = 0; i <= patches; i++) {
            float scale = ((float) i / patches) * size;

            Point3f left = new Point3f(topLeft);
            Point3f right = new Point3f(topRight);
            left.scaleAdd(-scale, up, left);
            right.scaleAdd(-scale, up, right);

            lines.add(left);
            lines.add(right);

            Point3f top = new Point3f(topLeft);
            Point3f bottom = new Point3f(bottomLeft);
            top.scaleAdd(scale, side, top);
            bottom.scaleAdd(scale, side, bottom);

            lines.add(top);
            lines.add(bottom);
        }

        return lines;
    }
    
     public List<Point2f> getResult() {
        return result;
    }
    
     public Point3f getCenter() {
        return center;
    }
}
