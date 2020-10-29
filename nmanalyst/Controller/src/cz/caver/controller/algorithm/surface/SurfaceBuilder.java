package cz.caver.controller.algorithm.surface;

import com.caversoft.structure.primary.Atom;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.LinkedList;
import java.util.List;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 */
@ServiceProvider(service = SurfaceBuilder.class)
public class SurfaceBuilder {

    private List<Sphere> temporaryAtoms = new LinkedList<Sphere>();
    private FloatBuffer verts;
    private FloatBuffer normals;
    private FloatBuffer coloringInfo;
    private IntBuffer indices;
    private int vbSize;
    private int ibSize;
    
    //relations between atoms and vertices
    private Atom[] patchAtoms;
    private int[] patchVertCounts;

    public void addAtomSphere(float x, float y, float z, float r, Atom atom) {
        Sphere s = new Sphere(x, y, z, r);
        s.bindAtom(atom);
        temporaryAtoms.add(s);
    }
    
    public void addAtomSphere(float x, float y, float z, float r) {
        addAtomSphere(x, y, z, r, null);
    }

    public void build(float probeRadius, float resolution, int minSphereSegments, boolean tunnelMode) {
        Sphere spheres[] = new Sphere[temporaryAtoms.size()];
        int index = 0;
        for (Sphere s : temporaryAtoms) {
            spheres[index++] = s;
        }

        RenderableSphereSet sphereSet = new RenderableSphereSet(spheres, new Sphere(0, 0, 0, probeRadius), 0.0001f);
        //ponekud ad hoc rozhodovani...
        boolean useOcTree = spheres.length > 1500;
        sphereSet.buildSurface(!tunnelMode, useOcTree);
        sphereSet.nullAnalyticalBuildInfo();
        //System.gc();
        sphereSet.generatePatches(new ResolutionHandler(resolution, minSphereSegments));
        sphereSet.connectPatchesGenerateMesh();
        sphereSet.nullPatchesInfo();

        verts = sphereSet.getVerts();
        normals = sphereSet.getNormals();
        indices = sphereSet.getIndices();
        coloringInfo = sphereSet.getColoringInfo();

        vbSize = sphereSet.getVertBufferSize();
        ibSize = sphereSet.getIndexBufferSize();
        
        patchAtoms = sphereSet.getPatchAtoms();
        patchVertCounts = sphereSet.getPatchVertCounts();
        //System.gc();
    }

    public void cleanAtomSpheres() {
        temporaryAtoms.clear();
    }

    public FloatBuffer getVerts() {
        return verts;
    }

    public FloatBuffer getNormals() {
        return normals;
    }
    
    public FloatBuffer getColoringInfo() {
        return coloringInfo;
    }

    public IntBuffer getIndices() {
        return indices;
    }

    public int getVertexBufferSize() {
        return vbSize;
    }

    public int getIndexBufferSize() {
        return ibSize;
    }
    
    public Atom[] getPatchAtoms() {
        return patchAtoms;
    }

    public int[] getPatchVertCounts() {
        return patchVertCounts;
    }

    public int getVersion() {
        return 1;
    }
}
