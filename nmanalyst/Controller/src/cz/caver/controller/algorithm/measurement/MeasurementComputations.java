package cz.caver.controller.algorithm.measurement;

import com.caversoft.structure.primary.Atom;
import javax.vecmath.Vector3f;

/**
 * Computation of distance and angle between atoms.
 *
 * @author Miroslav Svitok <author10@nmanalyst.invalid>
 */
public class MeasurementComputations {

    private static final float PI = 3.1415926f;
    
    /**
     * Returns the distance between two atoms.
     * <b>Atoms are supposed to be part of the same structure.</b>
     *
     * @param a1 first atom
     * @param a2 second atom
     * @return distance
     */
    public static float distance(Atom a1, Atom a2) {
        Vector3f v1 = a1.getPosition();
        Vector3f v2 = a2.getPosition();

        return distance(v1, v2);
    }

    /**
     * Returns the distance between two coordinates.
     *
     * @param v1 first coordinate
     * @param v2 second coordinate
     * @return distance
     */
    public static float distance(Vector3f v1, Vector3f v2) {
        // new vector is computed as v1 - v2
        Vector3f v3 = new Vector3f();
        v3.x = v1.x - v2.x;
        v3.y = v1.y - v2.y;
        v3.z = v1.z - v2.z;

        return v3.length();
    }

    /**
     * Computes the angle between three atoms a1, a2, a3 (the angle is attached
     * to a2). Angle is in radians (constrained to [0, PI]).
     * <b>Atoms are supposed to be part of the same structure.</b>
     *
     * @param a1 first atom
     * @param a2 second atom (with angle)
     * @param a3 third atom
     * @return angle in radians
     */
    public static float angle(Atom a1, Atom a2, Atom a3) {
        Vector3f v1 = a1.getPosition();
        Vector3f v2 = a2.getPosition();
        Vector3f v3 = a3.getPosition();

        return angle(v1, v2, v3);
    }

    /**
     * Computes the angle between three points a1, a2, a3 (the angle is attached
     * to a2). Angle is in radians (constrained to [0, PI]).
     *
     * @param v1 first atom position
     * @param v2 second atom position (with angle)
     * @param v3 third atom position
     * @return angle in radians
     */
    public static float angle(Vector3f v1, Vector3f v2, Vector3f v3) {
        //v4 = v1 - v2
        Vector3f v4 = new Vector3f(v1.x - v2.x, v1.y - v2.y, v1.z - v2.z);

        //v5 = v1 - v2
        Vector3f v5 = new Vector3f(v3.x - v2.x, v3.y - v2.y, v3.z - v2.z);

        return v4.angle(v5);
    }

    /**
     * Computes torsion (dihedral) angle between two planes. These planes are
     * defined by atoms a1, a2, a3 and a4. Computed angle is in radians
     * (constrained to [0, PI]).
     * <b>Atoms are supposed to be part of the same structure.</b>
     *
     * @param a1 first atom
     * @param a2 second atom
     * @param a3 third atom
     * @param a4 fourth atom
     * @return dihedral angle in radians
     */
    public static float dihedralAngle(Atom a1, Atom a2, Atom a3, Atom a4) {
        Vector3f v1 = a1.getPosition();
        Vector3f v2 = a2.getPosition();
        Vector3f v3 = a3.getPosition();
        Vector3f v4 = a4.getPosition();
        return dihedralAngle(v1, v2, v3, v4);
    }

    /**
     * Computes torsion (dihedral) angle between two planes. These planes are
     * defined by atoms a1, a2, a3 and a4. Computed angle is in radians
     * (constrained to [0, PI]).
     *
     * @param v1 first atom position
     * @param v2 second atom position
     * @param v3 third atom position
     * @param v4 fourth atom position
     * @return dihedral angle in radians
     */
    public static float dihedralAngle(Vector3f v1, Vector3f v2, Vector3f v3, Vector3f v4) {
        Vector3f r1 = new Vector3f(v1.x - v2.x, v1.y - v2.y, v1.z - v2.z); //vector  v2, v1
        Vector3f r2 = new Vector3f(v3.x - v2.x, v3.y - v2.y, v3.z - v2.z); // vector v2, v3
        Vector3f r3 = new Vector3f(v4.x - v3.x, v4.y - v3.y, v4.z - v3.z); // vector v3, v4
        Vector3f r2Neg = new Vector3f(-r2.x, -r2.y, -r2.z);

        //normal vector to r1, r2
        Vector3f n1 = new Vector3f();
        n1.cross(r1, r2);
        n1.normalize();

        //normal vector to -r2, r3
        Vector3f n2 = new Vector3f();
        n2.cross(r2Neg, r3);
        n2.normalize();

        //angle between n1 and n2, dot product of two normalized vector equals cos(theta)
        return (float) Math.acos(n1.dot(n2));
    }

    /**
     * Converts angle in radians to degrees.
     *
     * @param rad angle in radians
     * @return angle in degrees
     */
    public static float radToDeg(float rad) {
        return (180f / PI) * rad;
    }
    
}
