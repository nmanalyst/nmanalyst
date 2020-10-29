package cz.caver.controller.gizmo;

import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
@ServiceProvider(service = GizmoController.class)
public class GizmoController {

    private Set<Gizmo> gizmos = new HashSet<>();
    private Map<Gizmo, Boolean> gizmoVisibilities = new HashMap<>();
    private Map<Structure, Set<Gizmo>> gizmoStructures = new HashMap<>();
    private List<GizmoEventListener> listeners = new ArrayList<>();

    public void addGizmo(Gizmo gizmo) {
        this.gizmos.add(gizmo);
    }

    public void removeGizmo(Gizmo gizmo) {
        this.gizmos.remove(gizmo);
    }

    public void removeAllGizmos() {
        this.gizmos.clear();
    }

    public void removeAllGizmos(Structure structure) {
        if (!this.gizmoStructures.containsKey(structure)) {
            return;
        }

        Set<Gizmo> structureGizmos = this.gizmoStructures.get(structure);
        gizmoStructures.remove(structure);

        for (Gizmo g : structureGizmos) {
            gizmos.remove(g);
        }
        structureGizmos.clear();
    }

    public void addGizmoToStructure(Structure structure, Gizmo gizmo) {
        if (!this.gizmoStructures.containsKey(structure)) {
            this.gizmoStructures.put(structure, new HashSet<Gizmo>());
        }
        if (!this.gizmoStructures.get(structure).contains(gizmo)) {
            this.gizmoStructures.get(structure).add(gizmo);
        }
        if (!this.gizmos.contains(gizmo)) {
            this.gizmos.add(gizmo);
        }
    }

    public Set<Gizmo> getStructureGizmos(Structure structure) {
        if (this.gizmoStructures.containsKey(structure)) {
            return this.gizmoStructures.get(structure);
        } else {
            return null;
        }
    }

    public boolean isGizmoVisible(Gizmo gizmo) {
        if (!this.gizmoVisibilities.containsKey(gizmo)) {
            this.gizmoVisibilities.put(gizmo, true);
        }
        return this.gizmoVisibilities.get(gizmo);
    }

    public void setGizmoVisible(Gizmo gizmo, boolean state) {
        this.gizmoVisibilities.put(gizmo, state);
    }

    public void setAllVisible() {
        for (Gizmo gizmo : this.gizmos) {
            this.gizmoVisibilities.put(gizmo, true);
        }
    }

    public void hideAll() {
        for (Gizmo gizmo : this.gizmos) {
            this.gizmoVisibilities.put(gizmo, false);
        }
    }

    public Set<Gizmo> getAllGizmos() {
        return this.gizmos;
    }

    public void addListener(GizmoEventListener listener) {
        this.listeners.add(listener);
    }

    public void removeListener(GizmoEventListener listener) {
        this.listeners.remove(listener);
    }

    public void fireGizmoChange(Gizmo gizmo) {
        for (GizmoEventListener listener : this.listeners) {
            listener.gizmoChanged(new GizmoEvent(gizmo));
        }
    }

    public void setVisibleGizmosOfType(Gizmo.Type type, boolean visible) {
        //if (gizmoStructures.containsKey(structure)) {
            for (Gizmo gizmo : getAllGizmos()) {
                if (gizmo.getType() == type) {
                    gizmo.setVisible(visible);
                    gizmo.setActive(visible);
                }
            }
        //}
    }
}
