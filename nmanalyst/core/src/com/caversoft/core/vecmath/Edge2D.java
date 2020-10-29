package com.caversoft.core.vecmath;

import java.awt.Point;
import java.awt.geom.Line2D;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Edge2D {

    public Point p1;
    public Point p2;

    public Edge2D() {
        p1 = new Point();
        p2 = new Point();
    }

    public Edge2D(Point p1, Point p2) {
        set(p1, p2);
    }

    public Point getPoint1() {
        return p1;
    }

    public Point getPoint2() {
        return p2;
    }

    public final void set(Point p1, Point p2) {
        this.p1 = new Point(p1);
        this.p2 = new Point(p2);
    }

    public boolean intersect(Edge2D e) {
        Point p3 = e.p1;
        Point p4 = e.p2;

        if ((p1.x < p3.x && p1.x < p4.x && p2.x < p3.x && p2.x < p4.x)
                || (p1.x > p3.x && p1.x > p4.x && p2.x > p3.x && p2.x > p4.x)) {
            return false;
        }

        if ((p1.y < p3.y && p1.y < p4.y && p2.y < p3.y && p2.y < p4.y)
                || (p1.y > p3.y && p1.y > p4.y && p2.y > p3.y && p2.y > p4.y)) {
            return false;
        }


        int x1 = p1.x;
        int x2 = p2.x;
        int x3 = p3.x;
        int x4 = p4.x;
        int y1 = p1.y;
        int y2 = p2.y;
        int y3 = p3.y;
        int y4 = p4.y;

        double bx = x2 - x1;
        double by = y2 - y1;
        double dx = x4 - x3;
        double dy = y4 - y3;
        double b_dot_d_perp = bx * dy - by * dx;
        if (b_dot_d_perp == 0) {
            return false;
        }
        double cx = x3 - x1;
        double cy = y3 - y1;
        double t = (cx * dy - cy * dx) / b_dot_d_perp;
        if (t < 0 || t > 1) {
            return false;
        }
        double u = (cx * by - cy * bx) / b_dot_d_perp;
        if (u < 0 || u > 1) {
            return false;
        }

        //return new PVector(x1+t*bx, y1+t*by);
        return true;
        //return Line2D.linesIntersect(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y, p4.x, p4.y);
//                
//        double xD1, yD1, xD2, yD2, xD3, yD3, xP, yP, h, denom;
//        double[] pt = new double[3];
//
//        // calculate differences  
//        xD1 = p2.x - p1.x;
//        xD2 = p4.x - p3.x;
//        yD1 = p2.y - p1.y;
//        yD2 = p4.y - p3.y;
//        xD3 = p1.x - p3.x;
//        yD3 = p1.y - p3.y;
//
//        xP = -yD1;
//        yP = xD1;
//        denom = xD2 * (-yD1) + yD2 * xD1;
//        if (denom == 0) {
//            return false;
//        } else {
//            h = (xD3 * (-yD1) + yD3 * xD1) / denom;
//        }
//
//        if ((h > 0) && (h < 1)) {
//            return true;
//        } else {
//            return false;
//        }

    }

    @Override
    public String toString() {
        return String.format("[%d,%d]-[%d,%d]", p1.x, p1.y, p2.x, p2.y);
    }
}
