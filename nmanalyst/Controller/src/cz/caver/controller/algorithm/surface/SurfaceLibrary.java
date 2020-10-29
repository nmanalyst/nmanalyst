package cz.caver.controller.algorithm.surface;

/**
 *
 */
public class SurfaceLibrary {

    private SurfaceLibrary() {
    }

    //necheckuje velikost pole!
    static public float uncheckedLength(float[] v) {
        return (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
    }

    static public float uncheckedSquaredLength(float[] v) {
        return v[0] * v[0] + v[1] * v[1] + v[2] * v[2];
    }

    //nikdy nevrati nulovou delku
    static public float uncheckedNonZeroLength(float[] v) {
        float l = uncheckedLength(v);
        return (l == 0.0f) ? 1.0f : l;
    }

    //modifikuje argument!
    static public float uncheckedNormalizeModify(float[] v) {
        float length = uncheckedLength(v);
        if (length == 0.0f) {
            return 0.0f;
        }
        v[0] /= length;
        v[1] /= length;
        v[2] /= length;

        return length;
    }

    //modifikuje argument!
    static public void uncheckedNegateModify(float[] v) {
        v[0] = -v[0];
        v[1] = -v[1];
        v[2] = -v[2];
    }

    static public float[] uncheckedNegate(float[] v) {
        return new float[]{-v[0], -v[1], -v[2]};
    }

    static public float[] uncheckedNormalize(float[] v) {
        float length = uncheckedLength(v);
        if (length == 0.0f) {
            return new float[]{0.0f, 0.0f, 0.0f};
        }
        return new float[]{v[0] / length, v[1] / length, v[2] / length};
    }

    static public float[] uncheckedNormalizeWithLength(float[] v) {
        float length = uncheckedLength(v);
        if (length == 0.0f) {
            return new float[]{0.0f, 0.0f, 0.0f};
        }
        return new float[]{v[0] / length, v[1] / length, v[2] / length, length};
    }

    //bod posunuty o nasobek vektoru - netestuje velikost pole!
    static public float[] uncheckedShift(
            float x, float y, float z, float[] v, float scale) {
        float[] ret = new float[3];
        ret[0] = x + v[0] * scale;
        ret[1] = y + v[1] * scale;
        ret[2] = z + v[2] * scale;
        return ret;
    }

    static public float[] uncheckedShift(
            float[] p, float[] v, float scale) {
        float[] ret = new float[3];
        ret[0] = p[0] + v[0] * scale;
        ret[1] = p[1] + v[1] * scale;
        ret[2] = p[2] + v[2] * scale;
        return ret;
    }

    //ziska slozku D roviny - netestuje velikost pole
    //ani jednotkovou delku vektoru
    static public float uncheckedGetPlaneD(
            float vector[], float point[]) {
        return -vector[0] * point[0] - vector[1] * point[1]
                - vector[2] * point[2];
    }

    static public float uncheckedDotProduct(float v1[], float v2[]) {
        return v1[0] * v2[0] + v1[1] * v2[1] + v1[2] * v2[2];
    }

    //resi numericke nepresnosti pro kosinus
    static public float uncheckedDotProductClamped(float v1[], float v2[]) {
        float dot = uncheckedDotProduct(v1, v2);
        if (dot < -1.0f) {
            dot = -1.0f;
        }
        if (dot > 1.0f) {
            dot = 1.0f;
        }
        return dot;
    }

    //vzdalenost 2 uhlu v radianech
    static public float angleDistRadians(float angleFrom, float angleTo) {
        float dist = Math.abs(angleTo - angleFrom);
        while (dist >= 2.0f * Math.PI) {
            dist -= 2.0f * Math.PI;
        }
        return (float) Math.min(dist, 2.0f * Math.PI - dist);
    }

    //orientovana vzdalenost 2 uhlu v radianech
    static public float angleOriDistRadians(float angleFrom, float angleTo) {
        float dist = angleTo - angleFrom;
        while (dist < 0.0f) {
            dist += 2.0f * Math.PI;
        }
        while (dist >= 2.0f * Math.PI) {
            dist -= 2.0f * Math.PI;
        }
        return dist;
    }

    //cela rovina jako pole
    static public float[] uncheckedGetPlane(
            float vector[], float point[]) {
        return new float[]{vector[0], vector[1], vector[2],
                    uncheckedGetPlaneD(vector, point)};
    }

    static public float[] uncheckedCrossProduct(float[] a, float[] b) {
        return new float[]{
                    a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2],
                    a[0] * b[1] - a[1] * b[0]};
    }

    static public float[] uncheckedAddVectors(float[] v1, float[] v2) {
        return new float[]{v1[0] + v2[0], v1[1] + v2[1], v1[2] + v2[2]};
    }

    static public float[] uncheckedSubtractVectors(float[] v1, float[] v2) {
        return new float[]{v1[0] - v2[0], v1[1] - v2[1], v1[2] - v2[2]};
    }

    static public float[] uncheckedScaleVector(float[] v, float scale) {
        return new float[]{v[0] * scale, v[1] * scale, v[2] * scale};
    }

    static public void uncheckedScaleVectorModify(float[] v, float scale) {
        v[0] *= scale;
        v[1] *= scale;
        v[2] *= scale;
    }

    //vytvareni vektoru
    static public float[] uncheckedGetVector(float[] from, float[] to) {
        return new float[]{
                    to[0] - from[0], to[1] - from[1], to[2] - from[2]};
    }

    static public float[] uncheckedGetVector(float[] from, Sphere to) {
        return new float[]{
                    to.getx() - from[0], to.gety() - from[1], to.getz() - from[2]};
    }

    static public float[] uncheckedGetVector(Sphere from, float[] to) {
        return new float[]{
                    to[0] - from.getx(), to[1] - from.gety(), to[2] - from.getz()};
    }

    static public float uncheckedGetDistance(float[] p1, float[] p2) {
        return uncheckedLength(uncheckedGetVector(p1, p2));
    }

    static public float uncheckedGetSquaredDistance(float[] p1, float[] p2) {
        return uncheckedSquaredLength(uncheckedGetVector(p1, p2));
    }

    //ziska uhel alfa v trojuhelniku ABC
    static public float getAlphaFromTriangle(float a, float b, float c) {
        return (float) Math.acos(((-a * a + b * b + c * c) / (2.0f * b * c)));
    }

    //ziska delku oblouku mezi 2 body promitnutymi na kouli
    static public float uncheckedGetArcDistance(Sphere s, float[] a, float[] b) {
        float[] v1 = uncheckedScaleVector(
                uncheckedGetVector(s, uncheckedProject(a, s)), 1.0f / s.getr());
        float[] v2 = uncheckedScaleVector(
                uncheckedGetVector(s, uncheckedProject(b, s)), 1.0f / s.getr());

        float angle = (float) Math.acos(uncheckedDotProduct(v1, v2));

        return angle * s.getr();
    }

    //ziska treti stranu trojuhelnika
    static public float getCFromTriangle(float gamma, float a, float b) {
        return (float) Math.sqrt(
                a * a + b * b - 2 * a * b * Math.cos(gamma));
    }

    //overuje trojuhelnikovou nerovnost
    static public boolean isTriangle(float a, float b, float c) {
        return (a + b > c && b + c > a && c + a > b);
    }

    static public float[] uncheckedCenterOfTriangle(Sphere a, Sphere b, Sphere c) {
        float x = a.getx() + b.getx() + c.getx();
        float y = a.gety() + b.gety() + c.gety();
        float z = a.getz() + b.getz() + c.getz();

        return new float[]{x / 3.0f, y / 3.0f, z / 3.0f};
    }

    //projekce na kouli
    static public float[] uncheckedProject(float[] point, Sphere sphere) {
        float[] shiftVector = uncheckedGetVector(sphere, point);
        return SurfaceLibrary.uncheckedShift(
                sphere.getPositionArray(), shiftVector,
                sphere.getr() / SurfaceLibrary.uncheckedLength(shiftVector));
    }

    //linearni interpolace
    static public float[] uncheckedLerp(float[] p1, float[] p2, float l) {
        return new float[]{
                    p2[0] * l + p1[0] * (1.0f - l),
                    p2[1] * l + p1[1] * (1.0f - l),
                    p2[2] * l + p1[2] * (1.0f - l)
                };
    }

    //vzdalenost protnuti 2 kruznic od stredu prvni kruznice, polomery r1, r2, vzdalenost d
    //NEtestuje, zda se mohou protnout!
    static public float uncheckedCircleCircleIntersection(float r1, float r2, float d) {
        return (d * d - r2 * r2 + r1 * r1) / (2 * d);
    }

    //vrati polohy 2 "sond" o polomeru r, ktere se dotykaji 3 vstupnich kouli, NEprovadi vstupni testy!
    static public Sphere[] uncheckedGetContactSpheres(Sphere a, Sphere b, Sphere c, float r) {
        float[] abv = b.getVectorFrom(a);
        float[] acv = c.getVectorFrom(a);

        //normalovy vektor roviny vsech 3 kouli
        float[] abcPlaneN = uncheckedCrossProduct(abv, acv);
        uncheckedNormalizeModify(abcPlaneN);

        //pozor! od teto chvile ab, ac normalizovane
        float abl = uncheckedNormalizeModify(abv);
        float acl = uncheckedNormalizeModify(acv);

        float[] apos = a.getPositionArray();
        //body, ktere lezi v rovine otaceni "sondy" kolem hrany ab, ac
        float abRotD = uncheckedCircleCircleIntersection(a.getr() + r, b.getr() + r, abl);
        float acRotD = uncheckedCircleCircleIntersection(a.getr() + r, c.getr() + r, acl);
        float[] abPoint = uncheckedShift(apos, abv, abRotD);
        float[] acPoint = uncheckedShift(apos, acv, acRotD);

        //paprsek, ktery smeruje dovnitr prumetu stredu sond na abc
        float[] ray = uncheckedCrossProduct(abcPlaneN, abv);
        uncheckedNormalizeModify(ray);

        //parametr, ktery vyznaci polohu promitnuteho stredu sond na paprsku
        float d = uncheckedDotProduct(
                uncheckedGetVector(abPoint, acPoint), acv)
                / uncheckedDotProduct(ray, acv);

        float[] center = uncheckedShift(abPoint, ray, d);

        //vypocet vzdalenosti sond od roviny abc
        float a_center_sqr = uncheckedGetSquaredDistance(apos, center);
        float a_probe_sqr = (a.getr() + r) * (a.getr() + r);
        if (a_center_sqr > a_probe_sqr) {
            return new Sphere[]{};
        }
        float pcShift = (float) Math.sqrt(a_probe_sqr - a_center_sqr);

        //vytvoreni 2 "sond"
        float[] p1c = uncheckedShift(center, abcPlaneN, pcShift);
        float[] p2c = uncheckedShift(center, abcPlaneN, -pcShift);

        Sphere[] result = new Sphere[]{
            new Sphere(p1c, r),
            new Sphere(p2c, r)
        };

        return result;
    }
}
