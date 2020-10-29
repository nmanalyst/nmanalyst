package cz.caver.controller.algorithm.surface;

import com.caversoft.structure.primary.Atom;

/**
 *
 */
public class Sphere {

    protected float x, y, z;
    protected float r;
    static private int maxId = 0;
    private int id;
    
    protected Atom boundAtom;

    //prideli vhodne id a zvysi ho
    private void setIdIncrement() {
        id = maxId;
        maxId++;
    }

    public Sphere(float x, float y, float z, float r) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.r = r;
        setIdIncrement();
    }

    public Sphere(float[] pos, float r) {
        this(pos[0], pos[1], pos[2], r);
    }

    public Sphere(Sphere s) {
        this(s.x, s.y, s.z, s.r);
    }
    
    public void bindAtom(Atom atom)
    {
        boundAtom = atom;
    }
    
    public Atom getBoundAtom()
    {
        return boundAtom;
    }

    public float getCenterSquaredDistance(Sphere s) {
        float dx = x - s.x;
        float dy = y - s.y;
        float dz = z - s.z;

        return dx * dx + dy * dy + dz * dz;
    }

    public float getCenterDistance(Sphere s) {
        return (float) Math.sqrt(getCenterSquaredDistance(s));
    }

    //vzdalenost mezi povrchy
    public float getSurfaceDistance(Sphere s) {
        return (float) Math.sqrt(getCenterSquaredDistance(s)) - this.r - s.r;
    }

    public float[] getVectorFrom(float vx, float vy, float vz) {
        float v[] = new float[3];
        v[0] = this.x - vx;
        v[1] = this.y - vy;
        v[2] = this.z - vz;
        return v;
    }

    public float[] getVectorFrom(Sphere s) {
        return getVectorFrom(s.x, s.y, s.z);
    }

    public float getx() {
        return x;
    }

    public float gety() {
        return y;
    }

    public float getz() {
        return z;
    }

    public float getr() {
        return r;
    }

    public float getd() {
        return 2.0f * r;
    }

    public float[] getPositionArray() {
        return new float[]{x, y, z};
    }

    @Override
    public String toString() {
        return String.valueOf(id);
    }

    @Override
    public int hashCode() {
        return id;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final Sphere other = (Sphere) obj;
        if (this.id != other.id) {
            return false;
        }
        return true;
    }
}
