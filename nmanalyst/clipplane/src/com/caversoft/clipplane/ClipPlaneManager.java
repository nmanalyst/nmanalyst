package com.caversoft.clipplane;

import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Provides handling of structure clip planes and slices.
 *
 * @author Jiří Novotný <author20@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = ClipPlaneManager.class)
@WorkspaceMember(uuid = "1179c082-7713-4b99-ad56-9dcfeea0bec2", dependecies = {"com.caversoft.loader.LoaderController"})
public final class ClipPlaneManager implements StructureListener, WorkspaceListener {

    private final Log log = new Log(ClipPlaneManager.class);
    
    public static final int MAX_CLIP_PLANES_PER_STRUCTURE = 6;
    
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    
    private ClipPlane selected = null;
    private List<ClipPlane> allClipPlanes = new ArrayList<>();
    private Map<Structure, List<ClipPlane>> enabledClipPlanes = new HashMap<>();
    private Map<Structure, List<ClipPlane>> clipPlanes = new HashMap<>();
    private Map<Structure, NearPlane> nearPlanes = new HashMap<>();
    
    private SortedSet<Clippable> clippables;
    
    private List<ClipPlaneListener> listeners = new ArrayList<>();

    public ClipPlaneManager() {
        clippables = new TreeSet<>(new Comparator<Clippable>() {
            @Override
            public int compare(Clippable o1, Clippable o2) {
                return o1.getName().compareTo(o2.getName());
            }
        });
        
        structureController.addStructureListener(this);

        for (Structure s : structureController.getStructures()) {
            addStructure(s);
        }
    }

    public ClipPlane createClipPlane(final Structure structure) {
        final int id = this.generateId(structure);
        if (id < 0) {
            return null;
        }
        ClipPlane cp = new ClipPlane(id, structure);
        clipPlanes.get(structure).add(cp);
        allClipPlanes.add(cp);

        for (ClipPlaneListener l : listeners) {
            l.clipPlaneAdded(cp);
        }
        return cp;
    }

    public void removeClipPlane(ClipPlane cp) {
        assert (cp.slice == null);
        
        if (selected == cp) {
            clearSelection();
        }
        
        clipPlanes.get(cp.getStructure()).remove(cp);
        allClipPlanes.remove(cp);
        if (cp.isEnabled()) {
            enabledClipPlanes.get(cp.getStructure()).remove(cp);
        }
        
        for (ClipPlaneListener l : listeners) {
            l.clipPlaneRemoved(cp);
        }
    }

    public void removeClipPlanes(Structure structure) {
        for (ClipPlane cp : new ArrayList<>(clipPlanes.get(structure))) {
            removeClipPlane(cp);
        }
    }

    public void updateClipPlane(ClipPlane cp) {
        assert (cp.slice == null);

        List<ClipPlane> structureEnabledCps = enabledClipPlanes.get(cp.getStructure());
        if (cp.isEnabled()) {
            if (!structureEnabledCps.contains(cp)) {
                structureEnabledCps.add(cp);
            }
        } else {
            structureEnabledCps.remove(cp);
        }

        for (ClipPlaneListener l : listeners) {
            l.clipPlaneUpdated(cp);
        }
    }

    public ClipPlane createSlice(final Structure structure) {
        if (clipPlanes.get(structure).size() + 2 > MAX_CLIP_PLANES_PER_STRUCTURE) {
            return null;
        }

        ClipPlane cp1 = new ClipPlane(generateId(structure), structure);
        clipPlanes.get(structure).add(cp1);
        allClipPlanes.add(cp1);

        ClipPlane cp2 = new ClipPlane(generateId(structure), structure);
        clipPlanes.get(structure).add(cp2);
        allClipPlanes.add(cp2);

        cp1.slice = cp2;
        cp2.slice = cp1;

        cp1.setDistance(5);
        cp2.setDistance(-5);

        cp1.setInverted(false);
        cp2.setInverted(true);

        cp2.setColor(cp1.getColor());

        for (ClipPlaneListener l : listeners) {
            l.clipSliceAdded(cp1, cp2);
        }

        return cp1;
    }

    public void removeSlice(ClipPlane cp1, ClipPlane cp2) {
        assert (cp1.slice == cp2 && cp1 == cp2.slice);
        assert (cp1.getStructure() == cp2.getStructure());
        assert (cp1.isEnabled() == cp2.isEnabled());

        if (selected == cp1 || selected == cp2) {
            clearSelection();
        }
        
        clipPlanes.get(cp1.getStructure()).remove(cp1);
        clipPlanes.get(cp2.getStructure()).remove(cp2);

        allClipPlanes.remove(cp1);
        allClipPlanes.remove(cp2);

        if (cp1.isEnabled()) {
            enabledClipPlanes.get(cp1.getStructure()).remove(cp1);
            enabledClipPlanes.get(cp2.getStructure()).remove(cp2);
        }

        for (ClipPlaneListener l : listeners) {
            l.clipSliceRemoved(cp1, cp2);
        }

        cp1.slice = null;
        cp2.slice = null;
    }

    public void updateSlice(ClipPlane cp1, ClipPlane cp2) {
        assert (cp1.slice == cp2 && cp1 == cp2.slice);
        assert (cp1.getStructure() == cp2.getStructure());
        assert (cp1.isEnabled() == cp2.isEnabled());

        List<ClipPlane> structureEnabledCps = enabledClipPlanes.get(cp1.getStructure());
        if (cp1.isEnabled()) {
            if (!structureEnabledCps.contains(cp1)) {
                structureEnabledCps.add(cp1);
                structureEnabledCps.add(cp2);
            }
        } else {
            structureEnabledCps.remove(cp1);
            structureEnabledCps.remove(cp2);
        }

        for (ClipPlaneListener l : listeners) {
            l.clipSliceUpdated(cp1, cp2);
        }
    }

    public void setSelectedClipPlane(ClipPlane cp) {
        ClipPlane wasSelected = selected;
        selected = cp;
        
        if (wasSelected != null) {
            fireClipPlaneSelectionChanged(wasSelected, false);
        }
        if (cp != null) {
            fireClipPlaneSelectionChanged(cp, true);
        }
    }

    public ClipPlane getSelectedClipPlane() {
        return selected;
    }

    public void clearSelection() {
        setSelectedClipPlane(null);
    }
    
    private void fireClipPlaneSelectionChanged(ClipPlane cp, boolean selected) {
        for (ClipPlaneListener l : listeners) {
            l.clipPlaneSelectionChanged(cp, selected);
        }
    }
    
    /**
     * Adds some delta to selected clip plane's distance. Works also for slices.
     *
     * @param delta
     * @return Whether there some clip plane was moved or not.
     */
    public boolean addSelectedClipPlaneDistance(float delta) {
        boolean modified = false;
        if (selected != null && selected.isEnabled()) {
            if (selected.isSlice()) {
                ClipPlane slice = selected.getSlice();
                selected.setDistance(selected.getDistance() + delta);
                slice.setDistance(slice.getDistance() + delta);
                updateSlice(selected, slice);
            } else {
                selected.setDistance(selected.getDistance() + delta);
                updateClipPlane(selected);
            }
            modified = true;
        }
        return modified;
    }

    public List<ClipPlane> getAllClipPlanes() {
        return allClipPlanes;
    }

    public List<ClipPlane> getStructureClipPlanes(Structure structure) {
        return clipPlanes.get(structure);
    }

    public List<ClipPlane> getEnabledClipPlanes(Structure structure) {
        return enabledClipPlanes.get(structure);
    }

    public NearPlane getNearPlane(Structure structure) {
        NearPlane plane = nearPlanes.get(structure);
        if (plane == null) {
            plane = new NearPlane();
            nearPlanes.put(structure, plane);
        }
        return plane;
    }

    public void addClipPlaneListener(ClipPlaneListener listener) {
        listeners.add(listener);
    }

    public void removeClipPlaneListener(ClipPlaneListener listener) {
        listeners.remove(listener);
    }

    private int generateId(Structure structure) {
        boolean availableIds[] = new boolean[MAX_CLIP_PLANES_PER_STRUCTURE];
        for (int i = 0; i < MAX_CLIP_PLANES_PER_STRUCTURE; i++) {
            availableIds[i] = true;
        }
        for (ClipPlane p : clipPlanes.get(structure)) {
            availableIds[p.getId()] = false;
        }
        for (int id = 0; id < MAX_CLIP_PLANES_PER_STRUCTURE; id++) {
            if (availableIds[id] == true) {
                return id;
            }
        }
        return -1;
    }

    public void addClippable(Clippable clippable) {
        clippables.add(clippable);
    }

    public Set<Clippable> getClippables() {
        return clippables;
    }
    
    private void addStructure(Structure structure) {
        enabledClipPlanes.put(structure, new ArrayList<ClipPlane>());
        clipPlanes.put(structure, new ArrayList<ClipPlane>());
    }
    
    @Override
    public void structureAdded(StructureEvent e) {
        addStructure(e.getStructure());
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        enabledClipPlanes.remove(e.getStructure());
        if (clipPlanes.get(e.getStructure()).contains(selected)) {
            selected = null;
        }
        List<ClipPlane> removed = clipPlanes.remove(e.getStructure());
        allClipPlanes.removeAll(removed);
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // do nothing
    }
    
    /*
     * Workspace implementation
     */

    @Override
    public Object save(SaveContext context) {
        StorableClipPlanes storables = new StorableClipPlanes();
        Map<ClipPlane, StorableClipPlane> savedClipPlanes = new HashMap<>();
        
        // store all clip planes
        storables.allClipPlanes = new ArrayList<>();
        Set<ClipPlane> processedSlices = new HashSet<>();
        for (ClipPlane cp : allClipPlanes) {
            if (processedSlices.contains(cp)) {
                // the plane was already processed, do not add it twice
                continue;
            }
            // save clip plane
            StorableClipPlane scp = saveClipPlane(context, cp);
            // set slice
            scp.slice = null;
            if (cp.getSlice() != null) {
                StorableClipPlane slice = saveClipPlane(context, cp.getSlice());
                scp.slice = slice;
                slice.slice = scp;
                processedSlices.add(cp.getSlice());
            }
            storables.allClipPlanes.add(scp);
            savedClipPlanes.put(cp, scp);
        }
        
        // store selection
        storables.selected = null;
        if (selected != null) {
            storables.selected = savedClipPlanes.get(selected);
        }
        
        return storables;
    }

    private StorableClipPlane saveClipPlane(SaveContext context, ClipPlane cp) {
        StorableClipPlane scp = new StorableClipPlane();
        
        scp.id = cp.getId();
        scp.distance = cp.getDistance();
        scp.color = cp.getColor();
        scp.enabled = cp.isEnabled();
        scp.inverted = cp.isInverted();
        scp.locked = cp.isLocked();
        scp.visible = cp.isVisible();
        scp.clipSelections = cp.isClipSelections();
        scp.clipTunnels = cp.isClipTunnels();
        scp.clippingEnabled = new HashMap<>();
        for (Clippable clippable : clippables) {
            boolean enabled = cp.isClippingEnabled(clippable);
            scp.clippingEnabled.put(clippable.getType(), enabled);
        }
        scp.structureTransformation = cp.getStructureTransformation();
        scp.lockedRotation = cp.getLockedRotation();
        scp.invStructureViewRotation = cp.getInvStructureViewRotation();
        scp.structure = context.getStorable(cp.getStructure(), StorableStructure.class);
        
        return scp;
    }
    
    @Override
    public void load(Object data, final LoadContext context) throws Exception {
        final StorableClipPlanes storables = (StorableClipPlanes) data;
        
        EventQueueUtils.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                // clip planes should have been removed with structures
                // clear clip plane selection
                clearSelection();
        
                Map<StorableClipPlane, ClipPlane> loadedClipPlanes = new HashMap<>();
                for (StorableClipPlane scp : storables.allClipPlanes) {
                    Structure structure = context.getObject(scp.structure, Structure.class);
                    if (structure == null) {
                        // structure may not have been loaded, missing sources or error
                        log.info("Clip plane not loaded. Missing structure " + scp.structure.name);
                        continue;
                    }
                    if (scp.slice == null) {
                        // clip plane
                        ClipPlane cp = createClipPlane(structure);
                        loadClipPlane(cp, scp);
                        updateClipPlane(cp);
                        loadedClipPlanes.put(scp, cp);
                    } else {
                        // slice
                        ClipPlane cp = createSlice(structure);
                        loadClipPlane(cp, scp);
                        loadClipPlane(cp.getSlice(), scp.slice);
                        updateSlice(cp, cp.getSlice());
                        loadedClipPlanes.put(scp, cp);
                    }
                }
                
                if (storables.selected != null) {
                    ClipPlane cp = loadedClipPlanes.get(storables.selected);
                    if (cp != null) {
                        // clip plane may not have been loaded due to missing structure
                        setSelectedClipPlane(cp);
                    }
                }
            }
        });
    }
    
    private void loadClipPlane(ClipPlane cp, StorableClipPlane scp) {
        cp.setDistance(scp.distance);
        cp.setColor(scp.color);
        cp.setEnabled(scp.enabled);
        cp.setInverted(scp.inverted);
        cp.setLocked(scp.locked);
        cp.setVisible(scp.visible);
        cp.setClipSelections(scp.clipSelections);
        cp.setClipTunnels(scp.clipTunnels);
        for (Clippable clippable : clippables) {
            boolean enabled = scp.clippingEnabled.get(clippable.getType());
            cp.setClippingEnabled(clippable, enabled);
        }
        cp.setStructureTransformation(scp.structureTransformation);
        cp.setLockedRotation(scp.lockedRotation);
        cp.setInvStructureViewRotation(scp.invStructureViewRotation);
        cp.updateTransformation();
    }
    
}
