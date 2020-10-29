package com.caversoft.core.math.geometry;

import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * @author Michal Pavelka <author14@nmanalyst.invalid>
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Plane {

    public enum PlaneSphereIntersection {

        PossitiveHalfSpaceIntersection, NegativeHalfSpaceIntersection, PossitiveHalfSpace, NegativeHalfSpace;
    }
    private Vector3f point;
    private Vector3f normal;

    public Plane() {
        point = new Vector3f();
        normal = new Vector3f(0.0f, 1.0f, 0.0f);
    }

    public Plane(Vector3f point, Vector3f normal) {
        this.point = point;
        this.normal = normal;
    }

    public Plane(Plane plane) {
        point = new Vector3f(plane.point);
        normal = new Vector3f(plane.normal);
    }

    public Vector3f getCenter() {
        return point;
    }

    public void setCenter(Vector3f center) {
        this.point = center;
    }

    public void transform(Matrix4f matrix) {
        //Matrix4f m = new Matrix4f(matrix);
        Vector4f pt = new Vector4f(point);
        pt.w = 1.0f;

        matrix.transform(pt);
        matrix.transform(normal);
        normal.normalize();

        point.x = pt.x;
        point.y = pt.y;
        point.z = pt.z;
    }

    public Vector3f getNormal() {
        return normal;
    }

    public void setNormal(Vector3f normal) {
        this.normal = normal;
    }

    private PlaneSphereIntersection sphereIntersection(Vector3f center, float radius) {
        Vector3f trPoint = new Vector3f(point);
        trPoint.sub(center);
        float d = Math.abs(normal.x * trPoint.x + normal.y * trPoint.y + normal.z * trPoint.z);
        if (d > radius) {
            //there is no intersection
            //could be PossitiveHalfSpace or NegativeHalfSpace
            Vector3f toCenter = new Vector3f(center);
            toCenter.sub(point);
            if (toCenter.dot(normal) > 0.0f) {
                return PlaneSphereIntersection.PossitiveHalfSpace;
            } else {
                return PlaneSphereIntersection.NegativeHalfSpace;
            }
        } else if (d == radius) {
            //there is one point intersection
            //could be PossitiveHalfSpaceIntersection or NegativeHalfSpaceIntersection
            Vector3f toCenter = new Vector3f(center);
            toCenter.sub(point);
            if (toCenter.dot(normal) > 0.0f) {
                return PlaneSphereIntersection.PossitiveHalfSpaceIntersection;
            } else {
                return PlaneSphereIntersection.NegativeHalfSpaceIntersection;
            }
        } else {
            //there is circle intersection
            //could be PossitiveHalfSpaceIntersection or NegativeHalfSpaceIntersection
            Vector3f toCenter = new Vector3f(center);
            toCenter.sub(point);
            if (toCenter.dot(normal) > 0.0f) {
                return PlaneSphereIntersection.PossitiveHalfSpaceIntersection;
            } else {
                return PlaneSphereIntersection.NegativeHalfSpaceIntersection;
            }
        }
    }

    public boolean sphereIntersectionInclusive(Vector3f center, float radius) {
        PlaneSphereIntersection intersection = sphereIntersection(center, radius);
        if (intersection == PlaneSphereIntersection.PossitiveHalfSpace || intersection == PlaneSphereIntersection.PossitiveHalfSpaceIntersection) {
            return true;
        } else {
            return false;
        }
    }

    public boolean sphereIntersectionExclusive(Vector3f center, float radius) {
        PlaneSphereIntersection intersection = sphereIntersection(center, radius);
        if (intersection == PlaneSphereIntersection.PossitiveHalfSpace) {
            return true;
        } else {
            return false;
        }
    }
}
