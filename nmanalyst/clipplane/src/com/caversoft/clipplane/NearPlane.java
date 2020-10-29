package com.caversoft.clipplane;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 *
 * @author Jiří Novotný <author20@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "8d7ce3a6-aed5-443c-b2e3-8de509bfbaac", fieldOrder = { "equation" })
public final class NearPlane {
    
    @XStreamAlias("equation")
    Vector4f equation = new Vector4f(0, 0, -1, 0);

    public boolean collideSphere(Vector3f position, float radius) {
        return Math.abs(
                equation.x * position.x
                + equation.y * position.y
                + equation.z * position.z
                + equation.w) < radius;
    }


    public Vector4f getEquation() {
        return equation;
    }
    
    public float[] getEquation4f() {
        return new float[] { equation.x, equation.y, equation.z, equation.w };
    }
    
    public void setEquation(Vector4f nearPlaneEq) {
        equation.set(nearPlaneEq);
    }

    public void normalize() {
        Vector3f normal = new Vector3f(equation.x, equation.y, equation.z);
        float l = normal.length();
        if (l == 0f) {
            return;
        }
        equation.scale(1f / l);
    }
    
}