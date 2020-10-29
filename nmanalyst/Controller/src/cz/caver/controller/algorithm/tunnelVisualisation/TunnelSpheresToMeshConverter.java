/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.algorithm.tunnelVisualisation;

import cz.caver.controller.algorithm.loopsubdivision.AtomColoredVertex;
import com.caversoft.core.math.geometry.Face;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.math.geometry.utilities.VectorUtilities;
import java.util.List;
import javax.vecmath.Matrix3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 *
 * @author xkotry
 */
public class TunnelSpheresToMeshConverter {

    private TunnelSpheresToMeshConverter() {
    }
    
    private static Vector3f getSphereCenter(Vector4f sphr) {
        return new Vector3f(sphr.x, sphr.y, sphr.z);
    }
    
    private static Vector3f getDirectionVector(List<Vector4f> spheres, int i) {
        int prevIndex = i-1;
        int nextIndex = i+1;
        
        if (i == 0) {
            prevIndex = i;
        }
        if (i == spheres.size()-1) {
            nextIndex = i;
        }
        
        Vector3f dir = new Vector3f(getSphereCenter(spheres.get(nextIndex)));
        dir.sub(getSphereCenter(spheres.get(prevIndex)));
        dir.normalize();
        return dir;
    }
    
    public static Mesh convertToMesh(List<Vector4f> spheres, int sides) {
        Mesh mesh = new Mesh();
        if (spheres.isEmpty()) {
            return mesh;
        }
        
        Vector3f ref = new Vector3f(0, 0, 1);
        if (ref.equals(getDirectionVector(spheres, 0))) {
            ref = new Vector3f(0, 1, 0);
        }
        for (int i = 0; i < spheres.size(); i++) {
            Vector4f sphere = spheres.get(i);
            Vector3f dir = getDirectionVector(spheres, i);
            Vector3f top = new Vector3f();
            top.cross(dir, ref);
            top.normalize();
            top.scale(sphere.w);
            Matrix3f rotation = VectorUtilities.getRotationMatrix(dir, (float)Math.PI*2/(float)sides);
            for (int j = 0; j < sides; j++) {
                Vector3f vertex = getSphereCenter(sphere);
                vertex.add(top);
                mesh.addVertex(new AtomColoredVertex(vertex));
                rotation.transform(top);
            }
            ref.cross(top, dir);
        }
        
        // caps
        Vector4f fstSphere = spheres.get(0);
        Vector3f first = getSphereCenter(fstSphere);
        Vector3f dir = getDirectionVector(spheres, 0);
        dir.negate();
        dir.scale(fstSphere.w);
        first.add(dir);
        mesh.addVertex(new AtomColoredVertex(first));
        
        Vector4f lastSphere = spheres.get(spheres.size()-1);
        Vector3f last = getSphereCenter(lastSphere);
        dir = getDirectionVector(spheres, spheres.size()-1);
        dir.scale(lastSphere.w);
        last.add(dir);
        mesh.addVertex(new AtomColoredVertex(last));
        
        for (int i = 0; i < spheres.size()-1; i++) {
            for (int j = 0; j < sides; j++) {
                mesh.addFace(new Face((i+1)*sides + j, i*sides + j, i*sides + (j+1)%sides));
                mesh.addFace(new Face((i+1)*sides + j, i*sides + (j+1)%sides, (i+1)*sides + (j+1)%sides));
            }
        }
        
        for (int j = 0; j < sides; j++) {
            mesh.addFace(new Face((j+1)%sides, j, mesh.getVertices().size()-2));
            int lastShift = (spheres.size()-1)*sides;
            mesh.addFace(new Face(lastShift + j, lastShift + (j+1)%sides, mesh.getVertices().size()-1));
        }
        
        return mesh;
    }
    
}
