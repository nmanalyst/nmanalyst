package com.caversoft.core.math.utilities;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;
import javax.vecmath.Matrix4f;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class MathUtilities {
    
    public static double average(List<? extends Number> list) {
        if (list == null || list.isEmpty()) {
            return 0.0;
        }
        double sum = 0;
        int n = list.size();
        for (int i = 0; i < n; i++) {
            sum += (Double) list.get(i);
        }
        return sum / n;
    }

    public static Rectangle getBoundingRect(List<Point> points) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = -Integer.MAX_VALUE, maxY = -Integer.MAX_VALUE;

        for (Point p : points) {
            if (p.x < minX) {
                minX = p.x;
            }

            if (p.x > maxX) {
                maxX = p.x;
            }

            if (p.y < minY) {
                minY = p.y;
            }

            if (p.y > maxY) {
                maxY = p.y;
            }
        }

        minX -= 1;
        minY -= 1;
        maxX += 1;
        maxY += 1;

        return new Rectangle(minX, minY, maxX - minX, maxY - minY);
    }

    public static boolean isIdentityMatrix(Matrix4f m) {
        return (m.m00 == 1 && m.m11 == 1 && m.m22 == 1)
                && (m.m01 == 0 && m.m02 == 0 && m.m10 == 0 && m.m12 == 0 && m.m20 == 0 && m.m21 == 0);
    }
    
    public static float sqrt(float a) {
        return (float) Math.sqrt(a);
    }
    
    public static float smoothstep(float edge0, float edge1, float x) {
        float t = Math.min(Math.max((x - edge0) / (edge1 - edge0), 0.0f), 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }
    
    public static int[] rangeClosed(int begin, int end) {
        if (begin > end) {
            throw new IllegalArgumentException("begin > end");
        }
        int[] range = new int[end - begin + 1];
        for (int i = 0; i < range.length; i++) {
            range[i] = begin + i;
        }
        return range;
    }
    
    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
    
    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
    
}
