package com.caversoft.clipplane;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import java.util.HashMap;
import java.util.Map;
import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * This class represents a clip plane or a slice (two parallel clip planes).
 * 
 * @author Jiří Novotný <author20@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public final class ClipPlane {

    protected ClipPlane slice = null;
    private final int id;
    private float distance = 0;
    private Color color;
    private boolean enabled = false;
    private boolean inverted = false;
    private boolean locked = false;
    private boolean visible = false;
    private boolean clipSelections = false;
    private boolean clipTunnels = false;
    private Map<Clippable, Boolean> clippingEnabled = new HashMap<>();
    private Matrix4f transformation = new Matrix4f();
    private Matrix4f structureTransformation = new Matrix4f();
    private Matrix4f lockedRotation = new Matrix4f();
    private Matrix4f invStructureViewRotation = new Matrix4f();
    private Vector4f equation = new Vector4f();
    private final Structure structure;

    public ClipPlane(int id, Structure structure) {
        this.id = id;
        this.structure = structure;
        transformation.setIdentity();
        structureTransformation.setIdentity();
        lockedRotation.setIdentity();
        invStructureViewRotation.setIdentity();
        updateTransformation();

        // Generate random pastel color
        color = Color.randomPastel();
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void setInverted(boolean inverted) {
        this.inverted = inverted;
        updateTransformation();
    }

    public void setLocked(boolean locked) {
        if (locked && !this.locked) {
            Matrix4f m = new Matrix4f(lockedRotation);
            m.mul(invStructureViewRotation);
            lockedRotation.set(m);
        } else if (!locked && this.locked) {
            Matrix4f m = new Matrix4f(invStructureViewRotation);
            m.invert();
            lockedRotation.mul(m);
        }
        this.locked = locked;
        updateTransformation();
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public void setClipSelections(boolean clip) {
        clipSelections = clip;
    }

    public void setClipTunnels(boolean clip) {
        clipTunnels = clip;
    }
    
    public void setClippingEnabled(Clippable clippable, boolean enabled) {
        clippingEnabled.put(clippable, enabled);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isInverted() {
        return inverted;
    }

    public boolean isLocked() {
        return locked;
    }

    public boolean isVisible() {
        return visible;
    }

    public boolean isClipSelections() {
        return clipSelections;
    }

    public boolean isClipTunnels() {
        return clipTunnels;
    }
    
    public boolean isClippingEnabled(Clippable clippable) {
        Boolean ce = clippingEnabled.get(clippable);
        return (ce != null) ? ce : false;
    }

    public Color getColor() {
        return color;
    }

    public void setColor(Color color) {
        this.color = color;
    }

    public float getDistance() {
        return distance;
    }

    public void setDistance(float distance) {
        this.distance = distance;
        updateTransformation();
    }

    public int getId() {
        return id;
    }

    /**
     * Gets equation of the clip plane in world space
     * @return plane equation
     */
    public Vector4f getEquation() {
        return equation;
    }

    public double[] getEquation4d() {
        return new double[] { equation.x, equation.y, equation.z, equation.w };
    }

    public float[] getEquation4f() {
        return new float[] { equation.x, equation.y, equation.z, equation.w };
    }

    public Matrix4f getTransformation() {
        return transformation;
    }

    public Structure getStructure() {
        return structure;
    }

    /**
     * Plane transformation in 3D is done according to
     * http://stackoverflow.com/questions/7685495/transforming-a-3d-plane-by-4x4-matrix
     */
    void updateTransformation() {
        transformation.setIdentity();
        transformation.mul(lockedRotation);
        if (!locked) {
            transformation.mul(invStructureViewRotation);
        }
        transformation.mul(structureTransformation);

        float ff = inverted ? -1f : 1f;
        equation.set(0f, 0f, -ff, 0f);

        Matrix4f t = new Matrix4f(transformation);
        t.transpose();
        t.transform(equation);
        normalize();

        Point3f center = new Point3f(0f, 0f, distance);
        t.transform(center);
        equation.w = -(equation.x * center.x + equation.y * center.y + equation.z * center.z);
    }

    private void normalize() {
        Vector3f normal = new Vector3f(equation.x, equation.y, equation.z);
        float l = normal.length();
        if (l == 0f) {
            return;
        }
        float s = 1f / l;
        equation.scale(s);
    }

    public void setCameraRotation(Matrix4f transformation) {
        invStructureViewRotation.set(transformation);
        invStructureViewRotation.transpose();
        updateTransformation();
    }

    public void setStructureTransformation(Matrix4f transformation) {
        Matrix3f rotation = new Matrix3f();
        transformation.getRotationScale(rotation);
        // Combine inverse camera rotation with inverse (transpose is ok here)
        // structure rotation resulting in xy-parallel transformation
        Matrix4f m = new Matrix4f();
        m.setIdentity();
        m.setRotationScale(rotation);
        m.transpose();
        invStructureViewRotation.mul(m);
        structureTransformation.set(transformation);
        updateTransformation();
    }

    public void realign() {
        if (locked) {
            lockedRotation.set(invStructureViewRotation);
        } else {
            lockedRotation.setIdentity();
        }
        updateTransformation();
    }

    public ClipPlane getSlice() {
        return slice;
    }
    
    public boolean isSlice() {
        return slice != null;
    }
    
    /*
     * Workspace support
     */
    
    Matrix4f getStructureTransformation() {
        return structureTransformation;
    }
    
    Matrix4f getLockedRotation() {
        return lockedRotation;
    }

    void setLockedRotation(Matrix4f lockedRotation) {
        this.lockedRotation = lockedRotation;
    }
    
    Matrix4f getInvStructureViewRotation() {
        return invStructureViewRotation;
    }

    void setInvStructureViewRotation(Matrix4f invStructureViewRotation) {
        this.invStructureViewRotation = invStructureViewRotation;
    }
    
}
