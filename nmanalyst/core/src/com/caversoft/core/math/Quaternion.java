package com.caversoft.core.math;

/**
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @see http://introcs.cs.princeton.edu/java/32class/Quaternion.java.html
 */
public class Quaternion {

    public float x, y, z, w;

    // create a new object with the given components
    public Quaternion(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    // return a string representation of the invoking object
    @Override
    public String toString() {
        return x + " + " + y + "i + " + z + "j + " + w + "k";
    }

    // return the quaternion norm
    public double norm() {
        return Math.sqrt(x * x + y * y + z * z + w * w);
    }

    // return the quaternion conjugate
    public Quaternion conjugate() {
        return new Quaternion(x, -y, -z, -w);
    }

    // return a new Quaternion whose value is (this + b)
    public Quaternion plus(Quaternion b) {
        Quaternion a = this;
        return new Quaternion(a.x + b.x, a.y + b.y, a.z + b.z, a.w + b.w);
    }

    // return a new Quaternion whose value is (this * b)
    public Quaternion times(Quaternion b) {
        Quaternion a = this;
        float y0 = a.x * b.x - a.y * b.y - a.z * b.z - a.w * b.w;
        float y1 = a.x * b.y + a.y * b.x + a.z * b.w - a.w * b.z;
        float y2 = a.x * b.z - a.y * b.w + a.z * b.x + a.w * b.y;
        float y3 = a.x * b.w + a.y * b.z - a.z * b.y + a.w * b.x;
        return new Quaternion(y0, y1, y2, y3);
    }

    // return a new Quaternion whose value is the inverse of this
    public Quaternion inverse() {
        float d = x * x + y * y + z * z + w * w;
        return new Quaternion(x / d, -y / d, -z / d, -w / d);
    }

    // return a / b
    public Quaternion divides(Quaternion b) {
        Quaternion a = this;
        return a.inverse().times(b);
    }
}
