package cz.caver.renderer.util;

import com.caversoft.structure.primary.Atom;
import cz.caver.controller.algorithm.measurement.MeasurementComputations;
import cz.caver.renderer.RenderManager;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * This class provides methods that enable computation of measurements between
 * two different structures.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurcik</a>
 */
public class MeasurementUtils {
    
    /**
     * Computes the distance between two atoms. {@link RenderManager} is used
     * internally to compute the distance of atoms that belong to two different
     * structures.
     *
     * @param a1 first atom
     * @param a2 second atom
     * 
     * @return distance
     */
    public static float distance(Atom a1, Atom a2) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        
        Vector4f p1 = new Vector4f(a1.getPosition());
        p1.w = 1;
        Matrix4f m1 = new Matrix4f(rm.getRenderableStructure(a1.getStructure()).getTransformation());
        m1.transpose();
        m1.transform(p1);
        Vector3f v1 = new Vector3f(p1.x, p1.y, p1.z);

        Vector4f p2 = new Vector4f(a2.getPosition());
        p2.w = 1;
        Matrix4f m2 = new Matrix4f(rm.getRenderableStructure(a2.getStructure()).getTransformation());
        m2.transpose();
        m2.transform(p2);
        Vector3f v2 = new Vector3f(p2.x, p2.y, p2.z);

        return MeasurementComputations.distance(v1, v2);
    }
    
    /**
     * Computes the angle between three atoms a1, a2, a3 (the angle is attached
     * to a2). Angle is in radians (constrained to [0, PI]).
     * {@link RenderManager} is used internally to compute the angle between
     * atoms that belong to two different structures.
     * 
     * @param a1 first atom
     * @param a2 second atom
     * @param a3 third atom
     * 
     * @return angle in radians
     */
    public static float angle(Atom a1, Atom a2, Atom a3) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        
        Vector4f p1 = new Vector4f(a1.getPosition());
        p1.w = 1;
        Matrix4f m1 = new Matrix4f(rm.getRenderableStructure(a1.getStructure()).getTransformation());
        m1.transpose();
        m1.transform(p1);
        Vector3f v1 = new Vector3f(p1.x, p1.y, p1.z);
        
        Vector4f pC = new Vector4f(a2.getPosition());
        pC.w = 1;
        Matrix4f mCenter = new Matrix4f(rm.getRenderableStructure(a2.getStructure()).getTransformation());
        mCenter.transpose();
        mCenter.transform(pC);
        Vector3f vCenter = new Vector3f(pC.x, pC.y, pC.z);
        
        Vector4f p2 = new Vector4f(a3.getPosition());
        p2.w = 1;
        Matrix4f m2 = new Matrix4f(rm.getRenderableStructure(a3.getStructure()).getTransformation());
        m2.transpose();
        m2.transform(p2);
        Vector3f v2 = new Vector3f(p2.x, p2.y, p2.z);
        
        return MeasurementComputations.angle(v1, vCenter, v2);
    }
    
    /**
     * Computes torsion (dihedral) angle between two planes. These planes are
     * defined by atoms a1, a2, a3 and a4. Computed angle is in radians
     * (constrained to [0, PI]). {@link RenderManager} is used internally to
     * compute the angle between atoms that belong to two different structures.
     *
     * @param a1 first atom
     * @param a2 second atom
     * @param a3 third atom
     * @param a4 fourth atom
     * 
     * @return dihedral angle in radians
     */
    public static float dihedralAngle(Atom a1, Atom a2, Atom a3, Atom a4) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        
        Vector4f p1 = new Vector4f(a1.getPosition());
        p1.w = 1;
        Matrix4f m1 = new Matrix4f(rm.getRenderableStructure(a1.getStructure()).getTransformation());
        m1.transpose();
        m1.transform(p1);
        Vector3f v1 = new Vector3f(p1.x, p1.y, p1.z);
                
        Vector4f p2 = new Vector4f(a2.getPosition());
        p2.w = 1;
        Matrix4f m2 = new Matrix4f(rm.getRenderableStructure(a2.getStructure()).getTransformation());
        m2.transpose();
        m2.transform(p2);
        Vector3f v2 = new Vector3f(p2.x, p2.y, p2.z);
        
        Vector4f p3 = new Vector4f(a3.getPosition());
        p3.w = 1;
        Matrix4f m3 = new Matrix4f(rm.getRenderableStructure(a3.getStructure()).getTransformation());
        m3.transpose();
        m3.transform(p3);
        Vector3f v3 = new Vector3f(p3.x, p3.y, p3.z);
        
        Vector4f p4 = new Vector4f(a4.getPosition());
        p4.w = 1;
        Matrix4f m4 = new Matrix4f(rm.getRenderableStructure(a4.getStructure()).getTransformation());
        m4.transpose();
        m4.transform(p4);
        Vector3f v4 = new Vector3f(p4.x, p4.y, p4.z);

        return MeasurementComputations.dihedralAngle(v1, v2, v3, v4);
    }
    
}
