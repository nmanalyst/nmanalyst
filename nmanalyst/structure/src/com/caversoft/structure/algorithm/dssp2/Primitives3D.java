package com.caversoft.structure.algorithm.dssp2;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class Primitives3D {

    public static final double kPI = 4 * Math.atan(1.0);
    
    static double DotProduct(MPoint a, MPoint b) {
        return a.mX * b.mX + a.mY * b.mY + a.mZ * b.mZ;
    }

    static MPoint CrossProduct(MPoint a, MPoint b) {
        return new MPoint(a.mY * b.mZ - b.mY * a.mZ,
                a.mZ * b.mX - b.mZ * a.mX,
                a.mX * b.mY - b.mX * a.mY);
    }

    static double DistanceSquared(MPoint a, MPoint b) {
        return (a.mX - b.mX) * (a.mX - b.mX)
                + (a.mY - b.mY) * (a.mY - b.mY)
                + (a.mZ - b.mZ) * (a.mZ - b.mZ);
    }

    static double Distance(MPoint a, MPoint b) {
        return Math.sqrt(
                (a.mX - b.mX) * (a.mX - b.mX)
                + (a.mY - b.mY) * (a.mY - b.mY)
                + (a.mZ - b.mZ) * (a.mZ - b.mZ));
    }
    
    static double Distance(MAtom a, MAtom b) {
        return Distance(a.asMPoint(), b.asMPoint());
    }
    
    static double DihedralAngle(MAtom a1, MAtom a2, MAtom a3, MAtom a4) {
        return DihedralAngle(a1.asMPoint(), a2.asMPoint(), a3.asMPoint(), a4.asMPoint());
    }
    
    static double DihedralAngle(MPoint p1, MPoint p2, MPoint p3, MPoint p4) {
        MPoint v12 = p1.sub(p2);	// vector from p2 to p1
        MPoint v43 = p4.sub(p3);	// vector from p3 to p4

        MPoint z = p2.sub(p3);		// vector from p3 to p2

        MPoint p = CrossProduct(z, v12);
        MPoint x = CrossProduct(z, v43);
        MPoint y = CrossProduct(z, x);

        double u = DotProduct(x, x);
        double v = DotProduct(y, y);

        double result = 360;
        if (u > 0 && v > 0) {
            u = DotProduct(p, x) / Math.sqrt(u);
            v = DotProduct(p, y) / Math.sqrt(v);
            if (u != 0 || v != 0) {
                result = Math.atan2(v, u) * 180 / kPI;
            }
        }

        return result;
    }

    static double CosinusAngle(MAtom p1, MAtom p2, MAtom p3, MAtom p4) {
        return CosinusAngle(p1.asMPoint(), p2.asMPoint(), p3.asMPoint(), p4.asMPoint());
    }
    
    static double CosinusAngle(MPoint p1, MPoint p2, MPoint p3, MPoint p4) {
        MPoint v12 = p1.sub(p2);
        MPoint v34 = p3.sub(p4);

        double result = 0;

        double x = DotProduct(v12, v12) * DotProduct(v34, v34);
        if (x > 0) {
            result = DotProduct(v12, v34) / Math.sqrt(x);
        }

        return result;
    }

}
