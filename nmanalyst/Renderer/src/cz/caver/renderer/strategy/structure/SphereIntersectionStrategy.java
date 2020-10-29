package cz.caver.renderer.strategy.structure;

import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.jogamp.opengl.GL;
import cz.caver.controller.sphereIntersection.IntersectionChangedListener;
import cz.caver.controller.sphereIntersection.IntersectionManager;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.util.SphereIntersection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;
import java.util.ArrayList;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * @author xkotry
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class SphereIntersectionStrategy extends StructureRenderingStrategy implements IntersectionChangedListener {

    private IntersectionManager intersectionManager = Lookup.getDefault().lookup(IntersectionManager.class);
    
//    private RequestProcessor rp = new RequestProcessor("interruptible tasks", 1, true);
//    private RequestProcessor.Task task = null;
    private Map<Structure, DefaultGeomBuffer> buffers = new HashMap<>();

    public SphereIntersectionStrategy() {
        intersectionManager.addChangeListener(this);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer.generateGLBuffers(gl);
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/basic.vert",
                "/resources/shaders/basic.frag");
        return pg.getProgram(gl);
    }

    @Override
    public void render(GL2GL3 gl) {
        geomBuffer = buffers.get(structure);
        if (geomBuffer == null) {
            return;
        }
        
        prepareRendering(gl);
        
        gl.glDrawElements(GL.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL.GL_UNSIGNED_INT, 0);
        
        geomBuffer.unbind();
    }

    private Vector4f atomToSphere(Atom atom) {
        Vector4f sphere = new Vector4f();
        Vector3f pos = atom.getPosition();
        sphere.x = pos.x;
        sphere.y = pos.y;
        sphere.z = pos.z;
        sphere.w = Chemistry.getElementVDWRadius(atom);
        return sphere;
    }

    // TODO remove, called from DevelTestTopComponent
    public void renderCollisions(Structure structure, Residue residue, List<List<Integer>> intersectionLists) {
        List<Integer> list1 = intersectionLists.get(0);
        List<Integer> list2 = intersectionLists.get(1);

        // create a mesh from intersections
        Mesh mesh = new Mesh();
        for (int i : list1) {
            for (int j : list2) {
//                if (structure.getAtom(i) != null && structure.getAtom(j) != null) {
                if (residue.getAtomBySerialNumber(i) != null && structure.getAtomBySerialNumber(j) != null) {
                    Vector4f s1 = atomToSphere(residue.getAtomBySerialNumber(i)); // indexes in the first list are from residue
                    Vector4f s2 = atomToSphere(structure.getAtomBySerialNumber(j));  // indexes in the second list are from structure
                    Mesh newMesh = SphereIntersection.generate(s1, s2, 32, 32);

//                    if (newMesh.getVertices().isEmpty()) {
//                        System.out.println("EMTPY MESH!");
//                        continue;
//                    } else {
//                        System.out.println("MESH: Vertices count: " + newMesh.getVertices().size());
//                    }

                    mesh = mesh.join(newMesh);
                }
            }
        }

        // invalidate intersections         
        DefaultGeomBuffer buffer = new DefaultGeomBuffer(mesh);
        buffers.put(structure, buffer);
    }

    @Override
    public void intersectionChanged(final Structure structure) {
        if (structure == null) {
            return;
        }
        
        List<Integer> l1 = intersectionManager.getList1(structure);
        List<Integer> l2 = intersectionManager.getList2(structure);
        if (l1 == null || l2 == null) {
            buffers.remove(structure);
            return;
        }
        
        // make own copies
        final List<Integer> list1 = new ArrayList<>(l1);
        final List<Integer> list2 = new ArrayList<>(l2);

//        // TODO remove this from here - PROOF OF CONCEPT ONLY!!!
//        final ProgressHandle ph = ProgressHandleFactory.createHandle("Computing collisions", new Cancellable() {
//            @Override
//            public boolean cancel() {
//                return task.cancel();
//            }
//        });

        // runnable class representing the task is created
//        Runnable r = new Runnable() {
//            @Override
//            public void run() {
//                ph.start();
        
                Vector4f dist = new Vector4f();
                List<Mesh> meshes = new ArrayList<>();
                for (int i : list1) {
                    Atom ai = structure.getAtomBySerialNumber(i);
                    if (ai == null) {
                        // TODO remove when on EDT
                        continue;
                    }
                    
                    Vector4f s1 = atomToSphere(ai);
                    for (int j : list2) {
                        Atom aj = structure.getAtomBySerialNumber(j);
                        if (aj != null) {
                            Vector4f s2 = atomToSphere(aj);
                            
                            dist.sub(s2, s1);
                            dist.w = 0;
                            if (dist.lengthSquared() > (s1.w + s2.w) * (s1.w + s2.w)) {
                                // atom sphere do not intersect
                                continue;
                            }
                            
                            Mesh newMesh = SphereIntersection.generate(s1, s2, 24, 24);
                            meshes.add(newMesh);
                        }
                    }
                }
                
                if (meshes.isEmpty()) {
                    // there is nothing intersecting
                    buffers.remove(structure);
                    return;
                }
                
                Mesh mesh = Mesh.join(meshes);               
                DefaultGeomBuffer buffer = buffers.get(structure);
                if (buffer == null) {
                    buffer = new DefaultGeomBuffer(mesh);
                    buffers.put(structure, buffer);
                } else {
                    buffer.generateFromMesh(mesh);
                    buffer.invalidateGLBuffers();
                }

//            }
//        };

//        // create the task
//        task = rp.create(r);
//        task.addTaskListener(new TaskListener() {
//            @Override
//            public void taskFinished(Task task) {
//
//                RenderingRefresher.requestRefresh();
//
//                StatusDisplayer.getDefault().setStatusText("Generating collisions finished.");
//                ph.finish();
//            }
//        });
//        
//        // start the task
//        task.schedule(0);
    }
    
}
