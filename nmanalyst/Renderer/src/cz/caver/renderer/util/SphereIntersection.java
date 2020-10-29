package cz.caver.renderer.util;

import com.caversoft.core.math.geometry.utilities.VectorUtilities;
import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.Vertex;
import javax.vecmath.Matrix3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * TODO comment
 * 
 * @author xkotry
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class SphereIntersection {

    public static Mesh generate(Vector4f s1, Vector4f s2, int slices, int stacks) {
        Vector3f centers = new Vector3f(
                s1.x - s2.x,
                s1.y - s2.y,
                s1.z - s2.z);
        float dist = centers.length();
        
        Mesh mesh = generateHalf(s1, s2, slices, stacks, dist);
        Mesh half = generateHalf(s2, s1, slices, stacks, dist);
        
        // optimization - join in place instead of copying both halfs to new mesh
        int offset = mesh.getVertices().size();
        for (Vertex v : half.getVertices()) {
            mesh.addVertex(v);
        }
        for (Face f : half.getFaces()) {
            mesh.addFace(new Face(
                    offset + f.vertices[0],
                    offset + f.vertices[1],
                    offset + f.vertices[2]));
        }
        
        return mesh;
    }

    private static Mesh generateHalf(Vector4f generated, Vector4f cutting, int slices, int stacks, float dist) {
        Mesh mesh = new Mesh();
        float cosAlpha = (generated.w * generated.w + dist * dist - cutting.w * cutting.w)
                / (2 * generated.w * dist);
        if (cosAlpha >= 1) {
            return mesh;
        }
        if (cosAlpha < -1) {
            cosAlpha = -1;
        }
        float alpha = (float) Math.acos(cosAlpha);
        int normStacks = (int) Math.round(stacks * alpha / Math.PI);
        if (normStacks < 1) {
            normStacks = 1;
        }
        float aStep = alpha / normStacks;
        float bStep = (float) (2 * Math.PI / slices);

        Vector3f dir = new Vector3f(cutting.x, cutting.y, cutting.z);
        dir.x -= generated.x;
        dir.y -= generated.y;
        dir.z -= generated.z;
        dir.scale(generated.w / dist);

        Vector3f tmp = new Vector3f(0, 1, 0);
        Vector3f tmpNeg = new Vector3f(tmp);
        tmpNeg.negate();
        Vector3f normDir = new Vector3f(dir);
        normDir.normalize();
        if (tmp.equals(normDir) || tmpNeg.equals(normDir)) {
            tmp = new Vector3f(0, 0, 1);
        }
        Vector3f norm = new Vector3f();
        norm.cross(normDir, tmp);
        norm.normalize();

        Matrix3f rotNorm = VectorUtilities.getRotationMatrix(norm, aStep);
        Matrix3f rotDir = VectorUtilities.getRotationMatrix(normDir, bStep);

        addVertex(mesh, generated, dir);

        int shift = 1;
        //System.out.println("Radius: " + generated.w);
        //System.out.println("Dir length(0): " + dir.length());
        Vector3f origDir = dir;
        for (int i = 0; i < normStacks; i++) {
            rotNorm.transform(origDir);
            dir = new Vector3f(origDir);
            //System.out.println("Dir length("+(i+1)+"): " + dir.length());
            for (int j = 0; j < slices; j++) {
                addVertex(mesh, generated, dir);
                rotDir.transform(dir);
                int v1 = j + shift;
                int v2 = (j + 1) % slices + shift;
                if (shift == 1) {
                    mesh.addFace(new Face(0, v1, v2));
                } else {
                    int v3 = v1 - slices;
                    int v4 = v2 - slices;
                    mesh.addFace(new Face(v1, v2, v3));
                    mesh.addFace(new Face(v2, v4, v3));
                }
            }
            shift += slices;
        }

        return mesh;
    }
    
    private static void addVertex(Mesh mesh, Vector4f s, Vector3f dir) {
        Vector3f p = new Vector3f(s.x, s.y, s.z);
        Vector3f n = new Vector3f(dir);
        p.add(n);
        n.normalize();
        mesh.addVertex(new Vertex(p, n));
    }
    
}
