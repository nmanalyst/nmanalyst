package cz.caver.renderer.strategy.deprecated;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.algorithm.surface.SurfaceBuilder;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.buffer.SurfaceBuffer;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.awt.EventQueue;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderingRefresher;
import javax.vecmath.Vector3f;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.Task;
import org.openide.util.TaskListener;

/**
 * Strategy for surface rendering.
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class SurfaceStrategy extends StructureRenderingStrategy implements StructureModificationListener {

    /**
     * Map of structures and their attached geomBuffer.
     */
    private final ConcurrentMap<Structure, SurfaceBuffer> geomBufferMap = new ConcurrentHashMap<>();
    /**
     * Radius of the rolling probe.
     */
    private float probeRadius;
    /**
     * Surface resolution.
     */
    private float resolution;
    private int minSpherePatchSegments;
    /**
     * For synchronization purposes
     */
    private final AtomicBoolean computing = new AtomicBoolean(false);

    /**
     * Strategy for surface rendering.
     *
     * @param probeRadius radius of the probe
     * @param resolution surface resolution
     * @param minSpherePatchSegments
     */
    public SurfaceStrategy(float probeRadius, float resolution, int minSpherePatchSegments) {
        if (probeRadius <= 0.0f) {
            throw new IllegalArgumentException("Parameter [probeRadius] is negative or zero.");
        }
        if (resolution <= 0.0f) {
            throw new IllegalArgumentException("Parameter [resolution] is negative or zero.");
        }
        if (minSpherePatchSegments <= 0) {
            throw new IllegalArgumentException("Parameter [minSpherePatchSegments] is negative or zero.");
        }
        this.probeRadius = probeRadius;
        this.resolution = resolution;
        this.minSpherePatchSegments = minSpherePatchSegments;

        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureModificationListener(this);
    }

    public void setProbeRadius(float probeRadius) {
        // computation in progress
        if (computing.get()) {
            return;
        }
        this.probeRadius = probeRadius;
    }

    /**
     * Attaches the proper shaders for surface rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/surface.vert",
                "/resources/shaders/surface.frag");
        //enable the coloring
        pg.addParameter("COLOR", "");
        pg.addParameter("CHANNEL", "");
        
        return pg.getProgram(gl);
    }

    /**
     * Rendering of batches for surface.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        SurfaceBuffer buffers = getSurfaceBuffer(structure, gl);
//        //not computed yet
//        if (buffers == null) {
//            return;
//        }
//
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glEnableClientState(GL2.GL_COLOR_ARRAY);
//
//        prepareRendering(gl);
//
//        buffers.recolor(colorProfile);
//
//        buffers.employGLBuffers(employNormals);
//        gl.glDrawElements(GL2.GL_TRIANGLES, buffers.getFacetsCount() * 3,
//                GL2.GL_UNSIGNED_INT, 0);
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glDisableClientState(GL2.GL_COLOR_ARRAY);
    }

    /**
     * Deletes buffers and sets the gl to null.
     */
    @Override
    public void invalidateGeomBuffers() {
        for (GeomBuffer buffers : geomBufferMap.values()) {
            buffers.invalidateGLBuffers();
        }
    }

    /**
     * Returns the SurfaceBuffers attached to given selection.
     *
     * @param mapSelection selection
     * @param gl OpenGL gl
     * @return geomBuffers of given selection
     */
    private SurfaceBuffer getSurfaceBuffer(Structure structure, GL2 gl) {
        SurfaceBuffer result = geomBufferMap.get(structure);
        if (result == null) {
            // computation in progress
            if (computing.get()) {
                return null;
            }
            // lock the computation
            computing.set(true);
//            SurfaceBuilder surfaceBuilder = Lookup.getDefault().lookup(SurfaceBuilder.class);
//            DataModel dtm = Lookup.getDefault().lookup(DataModel.class);
//
//            surfaceBuilder.cleanAtomSpheres();
//
//            for (Atom atom : selection.getAtoms()) {
//              Vector3f pos = atom.getPosition();
//              float radius = dtm.getAtomType(atom.getElement()).getVDWRadius();
//              surfaceBuilder.addAtomSphere(pos.x, pos.y, pos.z, radius, atom);
//            }
//
//            surfaceBuilder.build(probeRadius, resolution, minSpherePatchSegments, false);

            final SurfaceBuilder surfaceBuilder = Lookup.getDefault().lookup(SurfaceBuilder.class);
            surfaceBuilder.cleanAtomSpheres();

            for (Atom atom : structure.getAtoms()) {
                Vector3f pos = atom.getPosition();
                float radius = Chemistry.getAtomType(atom.getElement()).getVDWRadius();
                surfaceBuilder.addAtomSphere(pos.x, pos.y, pos.z, radius, atom);
            }

            // progress handle for the computation task
            final ProgressHandle ph = ProgressHandleFactory.createHandle("Computing surface...");

            Runnable r = new Runnable() {
                @Override
                public void run() {
                    ph.start();
                    surfaceBuilder.build(probeRadius, resolution, minSpherePatchSegments, false);
                }
            };

            RequestProcessor rp = new RequestProcessor("interruptible tasks", 1, true);
            RequestProcessor.Task task;

            // create the loading task
            final Structure str = structure;
            task = rp.create(r);
            task.addTaskListener(new TaskListener() {
                @Override
                public void taskFinished(Task task) {
                    EventQueue.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            SurfaceBuffer buf = new SurfaceBuffer(surfaceBuilder.getVerts(), surfaceBuilder.getNormals(), surfaceBuilder.getColoringInfo(),
                                    surfaceBuilder.getIndices(), surfaceBuilder.getPatchAtoms(), surfaceBuilder.getPatchVertCounts());
                            geomBufferMap.put(str, buf);
                            computing.set(false);
                            ph.finish();
                            //TODO: is this ok from this thread?
                            Lookup.getDefault().lookup(DisplayManager.class).display(DisplayType.DEFAULT);
                        }
                    });
                }
            });
            // start the task
            task.schedule(0);
        } else if (!result.hasGLBuffers()) {
            result.generateGLBuffers(gl);
            result.recolor(colorProfile);
        }
        return result;
    }

    @Override
    public void removeStructure(RenderableStructure renderableStructure) {
        Structure cs = renderableStructure.getStructure();
        removeStructure(cs);
    }

    private void removeStructure(Structure structure) {
        GeomBuffer buf = geomBufferMap.get(structure);
        if (buf != null) {
            buf.invalidateAndDeleteGLBuffers();
        }
        geomBufferMap.remove(structure);
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        removeStructure(structure);
        Lookup.getDefault().lookup(DisplayManager.class).display(DisplayType.DEFAULT);
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        removeStructure(structure);
        Lookup.getDefault().lookup(DisplayManager.class).display(DisplayType.DEFAULT);
    }
}
