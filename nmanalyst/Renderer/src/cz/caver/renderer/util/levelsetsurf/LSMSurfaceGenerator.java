package cz.caver.renderer.util.levelsetsurf;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.AtomColoringManager;
import com.caversoft.structure.color.WeightedAtomList;
import com.caversoft.structure.primary.Chain;
import cz.caver.controller.algorithm.lsms.LevelSetSurface;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.marchingcubes.MarchingCubes;
import java.awt.EventQueue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector4f;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.RequestProcessor;
import org.openide.util.Task;

/**
 * Calculates LSMS surface from given list of spheres (as {@code Vector4f(x, y, z, radius)}),
 * generates mesh from the surface using Marching cubes algorithm and colors it
 * according to nearby atoms.
 * 
 * The entire process runs on its own thread and when it is finished,
 * {@link LSMSurfaceEvent} is fired.
 * 
 * @param <IDType> source data type for surface generation
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class LSMSurfaceGenerator<IDType> {

    private Structure structure;
    private Chain chain;
    // TODO: vymenit tieto dve:
    private List<Vector4f> spheres;
    private List<Vector4f> maskSpheres = null;
    private List<LSMSurfaceListener<IDType>> listeners = new ArrayList<>();
    private IDType identifier = null;
    private int frame;
    private int subdivision;
    private int smoothness;
    private float probeSize;
    private LevelSetSurfaceMode mode;
    private Mesh surfaceMesh;
    private List<WeightedAtomList> coloringInfo;
    private static RequestProcessor rp = new RequestProcessor("CA-LSMSurfaceGenerator", 1, true);
    private Set<RequestProcessor.Task> tasks = new HashSet<>();
    private boolean canceled = false;

    /**
     * Constructor that takes custom list of spheres for surface computation.
     * Structure is still required for coloring info.
     * 
     * @param structure
     * @param spheres
     * @param subdivision
     * @param smoothness
     * @param probeSize
     * @param mode
     */
    public LSMSurfaceGenerator(Structure structure, List<Vector4f> spheres,
            int subdivision, int smoothness, float probeSize, LevelSetSurfaceMode mode) {
        this.structure = structure;
        this.spheres = spheres;
        this.subdivision = subdivision;
        this.smoothness = smoothness;
        this.probeSize = probeSize;
        this.mode = mode;
    }

    /**
     * Inputs the channel defining spheres. This should be called before
     * runAsynchronously() if you have chosen the TUNNEL mode in constructor.
     *
     * @param maskSpheres
     */
    public void setMaskSpheres(List<Vector4f> maskSpheres) {
        this.maskSpheres = maskSpheres;
    }
    
    public void setChain(Chain chain) {
        this.chain = chain;
    }

    public void addListener(LSMSurfaceListener<IDType> listener) {
        listeners.add(listener);
    }

    /**
     * Sets custom identifier that will be stored to an event when process
     * finishes, to identify this process.
     * 
     * @param identifier
     */
    public void setIdentifier(IDType identifier) {
        this.identifier = identifier;
    }

    public void setFrame(int frame) {
        this.frame = frame;
    }

    public void run() {
        generateSurface(null);
    }

    /**
     * Runs the entire process
     */
    public void runAsync() {
        SurfaceGeneration sg = new SurfaceGeneration();
        
        RequestProcessor.Task task = rp.create(sg);
        tasks.add(task);
        
        ProgressHandle ph = ProgressHandleFactory.createHandle("", task::cancel);

        sg.setProgressHandle(ph);
        task.addTaskListener((Task t) -> {
            tasks.remove((RequestProcessor.Task) t);
            EventQueue.invokeLater(() -> {
                ph.finish();
                for (LSMSurfaceListener<IDType> listener : listeners) {
                    listener.surfaceFinished(new LSMSurfaceEvent<>(LSMSurfaceGenerator.this,
                            surfaceMesh, structure, coloringInfo, identifier, frame, canceled));
                }
            });
        });

        task.schedule(0);
    }
    
    private class SurfaceGeneration implements Runnable {
        
        private ProgressHandle ph;

        public void setProgressHandle(ProgressHandle ph) {
            this.ph = ph;
        }
        
        @Override
        public void run() {
            try {
                generateSurface(ph);
            } catch (OutOfMemoryError e) {
                Dialogs.showOutOfMemoryError();
            }
        }
        
    }

    private void generateSurface(ProgressHandle ph) {
        if (ph != null) {
            ph.start();
        }
        
        String modeName = "";
        switch (mode) {
            case STRUCTURE:
                modeName = "surface";
                break;
            case CAVITIES:
                modeName = "cavities";
                break;
            case TUNNEL:
                modeName = "tunnel surface";
                break;
        }

        String structName = structure.getName() + (structure.isDynamic() ? " (frame " + (frame + 1) + ")" : "");
        String chainStr = chain != null ? " chain " + chain.getIdentifier() : "";
        if (ph != null) {
            ph.setDisplayName("Computing " + modeName + " for " + structName + chainStr);
        }
        //Stopwatch.start("TOTAL");
        //Stopwatch.start("Surface");
        LevelSetSurface surface;
        if (mode == LevelSetSurfaceMode.TUNNEL) {
            surface = new LevelSetSurface(subdivision, probeSize, maskSpheres, mode, spheres);
        } else {
            surface = new LevelSetSurface(subdivision, probeSize, spheres, mode, null);
        }
        //Stopwatch.stop("Surface");
        if (Thread.interrupted()) {
            canceled = true;
            return;
        }
        //Stopwatch.start("Marching cubes");
        if (ph != null) {
            ph.setDisplayName("Generating " + modeName + " geometry for " + structName + chainStr);
        }
        MarchingCubes mc = new MarchingCubes(surface.getResult(), smoothness);
        surfaceMesh = mc.generateMesh(surface.getCellSize(), surface.getMinXYZ());
        if (Thread.interrupted()) {
            canceled = true;
            return;
        }
        //Stopwatch.stop("Marching cubes");
        if (Thread.interrupted()) {
            canceled = true;
            return;
        }
        //Stopwatch.start("Coloring");
        if (ph != null) {
            ph.setDisplayName("Coloring " + modeName + " for " + structName + chainStr);
        }
        coloringInfo = AtomColoringManager.getDefault().generateColoringInfo(structure, surfaceMesh.getVertices());

        //Stopwatch.stop("Coloring");
        //Stopwatch.stop("TOTAL");
        if (Thread.interrupted()) {
            canceled = true;
        }
    }

    public void cancel() {
        canceled = true;
        for (RequestProcessor.Task task : tasks) {
            task.cancel();
        }
        tasks.clear();
    }

    public Mesh getSurfaceMesh() {
        return surfaceMesh;
    }

    public List<WeightedAtomList> getColoringInfo() {
        return coloringInfo;
    }
    
}
