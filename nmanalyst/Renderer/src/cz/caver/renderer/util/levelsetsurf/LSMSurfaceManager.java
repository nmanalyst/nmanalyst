package cz.caver.renderer.util.levelsetsurf;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.dynamics.DynamicsListener;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.color.TunnelColorController;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.settings.SurfaceSettings;
import cz.caver.controller.settings.SurfaceSettingsEvent;
import cz.caver.controller.settings.SurfaceSettingsListener;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector4f;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;

/**
 * Manages surface buffers for data, i.e., structures, chains and tunnels.
 * 
 * @param <D> data type, e.g., {@link Structure}
 * @param <B> surface buffer type, e.g., {@link AtomSurfaceBuffer} for
 *   structures and selections
 * 
 * @author xkotry
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class LSMSurfaceManager<D, B extends ColoredVertexBuffer> implements LSMSurfaceListener<D>,
        StructureListener, StructureModificationListener, DynamicsListener, SurfaceSettingsListener {

    private StructureColorController structureColorController = Lookup.getDefault().lookup(StructureColorController.class);
    private TunnelColorController tunnelColorController = Lookup.getDefault().lookup(TunnelColorController.class);
    private SelectionColorController selectionColorController = Lookup.getDefault().lookup(SelectionColorController.class);
    
    private DynamicsController dynamicsController;
    private SurfaceSettings surfaceSettings = Lookup.getDefault().lookup(SurfaceSettings.class);
    
    private LSMSAdapter<D, B> adapter;
    private Map<D, B> surfaces = new HashMap<>();
    private Map<D, B> previewSurfaces = new HashMap<>();
    private Map<D, Boolean> previewSurfacesDirty = new HashMap<>();
    private Map<Structure, List<D>> structureMap = new HashMap<>();
    private Map<Structure, Integer> displayedFrame = new HashMap<>();
    
    private Map<D, List<LSMSurfaceGenerator<D>>> generators = new HashMap<>();
    
    private LevelSetSurfaceMode mode;
    private int subdivision;
    private int smoothness;
    private boolean previewEnabled;
    private int previewSubdivision;
    /**
     * Recoloring executor. Using only one thread prevents accessing
     * {@code *SurfaceBuffer} instances concurrently as the classes are not
     * thread-safe.
     */
    private static RequestProcessor rp = new RequestProcessor("CA-LSMSurfaceManager-recoloring", 1, true);

    public LSMSurfaceManager(LevelSetSurfaceMode mode, int subdivision, int smoothness) {
        this(mode, subdivision, smoothness, false);
    }

    public LSMSurfaceManager(LevelSetSurfaceMode mode, int subdivision, int smoothness, int previewSubdivision) {
        this(mode, subdivision, smoothness, true);
        this.previewSubdivision = previewSubdivision;
    }

    private LSMSurfaceManager(LevelSetSurfaceMode mode, int subdivision, int smoothness, boolean previewEnabled) {
        this.mode = mode;
        this.subdivision = subdivision;
        this.smoothness = smoothness;
        this.previewEnabled = previewEnabled;

        dynamicsController = Lookup.getDefault().lookup(DynamicsController.class);
        dynamicsController.registerListener(this);
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);
        
        surfaceSettings.addChangeListener(this);
    }

    public void setAdapter(LSMSAdapter<D, B> adapter) {
        this.adapter = adapter;
    }

    /**
     * Recalculates the surface (cavities) for current id.
     */
    private void calculateSurface(D id) {
        List<Vector4f> sphereList = adapter.getSphereList(id);
        if (sphereList == null || sphereList.isEmpty()) {
            return;
        }

        Integer idSubdivision = adapter.getSubdivision(id);
        LSMSurfaceGenerator<D> generator = new LSMSurfaceGenerator<>(
                adapter.getStructure(id), sphereList,
                (idSubdivision != null) ? idSubdivision : subdivision, smoothness,
                surfaceSettings.getProbeSize(adapter.getStructure(id), mode), mode);

        if (mode == LevelSetSurfaceMode.TUNNEL) {
            generator.setMaskSpheres(adapter.getMaskSphereList(id));
        }

        generator.addListener(this);
        generator.setIdentifier(id);
        generator.setChain(adapter.getChain(id));
        generator.setFrame(adapter.getStructure(id).getNearestSnaphotId());
        generator.runAsync();

        generators.get(id).add(generator);
        surfaces.put(id, null);
    }

    // TODO rename
    public void setCurrentId(D id) {
        //System.out.println("setcurrentid: " + id);
        if (!generators.containsKey(id)
                && adapter.getStructure(id) != null
                && structureMap.get(adapter.getStructure(id)) != null) {
            generators.put(id, new LinkedList<>());
            structureMap.get(adapter.getStructure(id)).add(id);
            previewSurfacesDirty.put(id, true);
        }
        if (!hasSurface(id) && (adapter.getStructure(id) != dynamicsController.getStructure() || !dynamicsController.isRunning())) {
            calculateSurface(id);
        }
    }

    public void refreshAllSurfaces() {
        List<D> surfaceIds = new ArrayList<>(surfaces.keySet());
        for (D id : surfaceIds) {
            refreshSurface(id);
        }
    }

    /**
     * If this method was called, surface (cavities) for given structure will be
     * recalculated before next render.
     * <p>
     * The method is thread-safe.
     * 
     * @param data
     */
    public synchronized void refreshSurface(D data) {
        removeSurface(data);
        if (generators.containsKey(data)) {
            for (LSMSurfaceGenerator<?> generator : generators.get(data)) {
                generator.cancel();
            }
            generators.get(data).clear();
        }
    }

    public synchronized void destroyPreviewSurface(D data) {
        previewSurfaces.remove(data);
        previewSurfacesDirty.put(data, true);
    }

    /**
     * Recolors a surface, if any, associated with the {@code identifier}.
     * Recoloring is run <b>asynchronously</b>.
     * 
     * @param data 
     */
    public void recolor(D data) {
        B surface = surfaces.get(data);
        if (surface != null) {
            // prevent starting async task when there is no surface
            recolorAsync(surface, data);
        }
    }

    private void recolorAsync(B surface, D data) {
        Structure s = adapter.getStructure(data);
        
        RequestProcessor.Task task = rp.post(() -> {
            recolor(surface, data);
            RenderingRefresher.requestRefresh();
        });
        
        ProgressHandle ph = ProgressHandleFactory.createHandle(
                "Recoloring surface for " + s.getName(), task::cancel);
        
        task.addTaskListener(t -> {
            ph.finish();
        });
        
        ph.start();
    }
    
    private void recolor(B surface, D identifier) {
        if (surface != null) {
            adapter.setColors(surface, identifier);
        }
    }
    
    @Override
    public void surfaceFinished(LSMSurfaceEvent<D> event) {
        D identifier = event.getIdentifier();
        
        generators.get(identifier).remove(event.getParent());
        
        if (event.isCanceled()
                || event.getStructure().getNearestSnaphotId() != event.getFrame()
                || event.getSurfaceMesh() == null) {
            surfaces.remove(identifier);
            return;
        }
        
        // hint to GC that memory was extensivelly used
        System.gc();
        // create buffer for computed surface
        surfaces.put(identifier, adapter.newBuffer(event.getSurfaceMesh()));
        
        recolorAsync(surfaces.get(identifier), identifier);
    }

    /**
     * Gets surface.
     * 
     * @param data
     * 
     * @return 
     */
    public ColoredVertexBuffer getSurface(D data) {
        ColoredVertexBuffer surface = surfaces.get(data);
        
        if (previewEnabled && surface == null) {
            if (previewSurfacesDirty.getOrDefault(data, true)) {
                List<Vector4f> sphereList = adapter.getSphereList(data);
                if (sphereList == null || sphereList.isEmpty()) {
                    // nothing to compute
                    return null;
                }
                
                LSMSurfaceGenerator<?> generator = new LSMSurfaceGenerator<>(
                        adapter.getStructure(data), sphereList, previewSubdivision, 1,
                        surfaceSettings.getProbeSize(adapter.getStructure(data), mode), mode);
                
                if (mode == LevelSetSurfaceMode.TUNNEL) {
                    generator.setMaskSpheres(adapter.getMaskSphereList(data));
                }
                
                generator.run();
                
                B previewSurface = previewSurfaces.get(data);
                if (previewSurface == null) {
                    previewSurface = adapter.newBuffer(generator.getSurfaceMesh());
                    previewSurfaces.put(data, previewSurface);
                } else {
                    previewSurface.update(generator.getSurfaceMesh());
                }
                
                recolor(previewSurface, data);
                
                previewSurfacesDirty.put(data, false);
            }
            surface = previewSurfaces.get(data);
        }
        
        if (surface != null && !surface.hasColors()) {
            // surface was calculated but not colored yet
            return null;
        }
        
        return surface;
    }

    public List<ColoredVertexBuffer> getAllBuffers() {
        List<ColoredVertexBuffer> buffers = new ArrayList<>();
        buffers.addAll(surfaces.values());
        buffers.addAll(previewSurfaces.values());
        return buffers;
    }

    public boolean hasSurface(D data) {
        return surfaces.containsKey(data);
    }

    public boolean hasAllSurfaces(Collection<D> identifiers) {
        for (D identifier : identifiers) {
            if (!hasSurface(identifier)) {
                return false;
            }
        }
        return true;
    }

    public void removeSurface(D id) {
        ColoredVertexBuffer buf = surfaces.get(id);
        if (buf != null) {
            buf.invalidateAndDeleteGLBuffers();
        }
        surfaces.remove(id);
        previewSurfaces.remove(id);
        previewSurfacesDirty.put(id, true);
    }

    @Override
    public void structureAdded(StructureEvent e) {
        structureMap.put(e.getStructure(), new ArrayList<>());
        displayedFrame.put(e.getStructure(), e.getStructure().getNearestSnaphotId());
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        refreshSurfaces(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        Set<Residue> residues = StructureHelper.getResidues(addedElements);
        
        boolean changed = residues.stream()
                .anyMatch(r -> r.isAminoAcid() || r.isNucleobase());
        
        if (changed) {
            refreshSurfaces(structure);
        }
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        Set<Residue> residues = StructureHelper.getResidues(removedElements);
        
        boolean changed = residues.stream()
                .anyMatch(r -> r.isAminoAcid() || r.isNucleobase());
        
        if (changed) {
            refreshSurfaces(structure);
        }
    }
    
    @Override
    public void onDynamicsStateChanged(Structure struct) {
        if (struct.getNearestSnaphotId() != displayedFrame.get(struct)) {
            displayedFrame.put(struct, struct.getNearestSnaphotId());
            for (D id : structureMap.get(struct)) {
                refreshSurface(id);
                previewSurfacesDirty.put(id, true);
            }
        }
    }

    @Override
    public void surfaceSettingsChanged(SurfaceSettingsEvent evt) {
        if (evt.getMode() != mode || evt.getStructure() == null) {
            return;
        }
        // refresh affected surfaces
        refreshSurfaces(evt.getStructure());
        RenderingRefresher.requestRefresh();
    }
    
    private void refreshSurfaces(Structure s) {
        for (D id : structureMap.get(s)) {
            refreshSurface(id);
        }
    }
    
}
