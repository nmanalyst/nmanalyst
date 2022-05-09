/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

import com.caversoft.structure.Structure;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.openide.util.RequestProcessor;

/**
 *
 * @author Pierre
 */
public class NMATrajectoryManager<D, B /*extends ColoredVertexBuffer*/> implements NMATrajectoryListener<D> /*,StructureListener*/ {

    private Map<D, List<NMATrajectoryGenerator<D>>> generators = new HashMap<>();
    private NMATAdapter<D> adapter;
    
    private Map<D, B> trajectories = new HashMap<>();
    private Map<Structure, List<D>> structureMap = new HashMap<>();
    
    private static RequestProcessor rp = new RequestProcessor("NMATrajectory-recomputing", 1, true);
    
        private int subdivision;
    private int smoothness;

    public NMATrajectoryManager( int subdivision, int smoothness) {
        this.subdivision = subdivision;
        this.smoothness = smoothness;
        
        /*StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);*/
        
        //surfaceSettings.addChangeListener(this);
    }

    public void setAdapter(NMATAdapter<D> adapter) {
        this.adapter = adapter;
    }

    /**
     * Recalculates the surface (cavities) for current id.
     */
    private void calculateSurface(D id) {
        /*List<Vector4f> sphereList = adapter.getSphereList(id);
        if (sphereList == null || sphereList.isEmpty()) {
        return;
        }*/

        NMATrajectoryGenerator<D> generator = new NMATrajectoryGenerator<>(
                adapter.getStructure(id),
                subdivision, 
                smoothness);

        generator.addListener(this);

        generator.setIdentifier(id);

        generator.runAsync();

        generators.get(id).add(generator);
        trajectories.put(id, null);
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
        removeTrajectory(data);
        if (generators.containsKey(data)) {
            for (NMATrajectoryGenerator<?> generator : generators.get(data)) {
                generator.cancel();
            }
            generators.get(data).clear();
        }
    }

    @Override
    public void trajectoryFinished(NMATrajectoryEvent<D> event) {
        D identifier = event.getIdentifier();

        generators.get(identifier).remove(event.getParent());

        if (event.isCanceled()
                //|| event.getStructure().getNearestSnaphotId() != event.getFrame()
                /*|| event.getSurfaceMesh() == null*/) {
            trajectories.remove(identifier);
            return;
        }

        // hint to GC that memory was extensivelly used
        System.gc();
        // create buffer for computed surface
        //trajectories.put(identifier, adapter.newBuffer(event.getSurfaceMesh()));
        
        //recolorAsync(surfaces.get(identifier), identifier);
    }

    public void removeTrajectory(D id) {

        trajectories.remove(id);

    }

    private void refreshTrajectories(Structure s) {
        for (D id : structureMap.get(s)) {
            refreshSurface(id);
        }
    }
}
