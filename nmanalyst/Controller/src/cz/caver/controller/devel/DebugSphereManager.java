package cz.caver.controller.devel;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = DebugSphereManager.class)
public class DebugSphereManager implements StructureListener {

    /**
     * List of spheres for debugging purposes.
     */
    private Map<Structure, List<Vector4f>> spheres = new HashMap<>();
    private Map<Structure, List<Color>> sphereColors = new HashMap<>();

    public DebugSphereManager() {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);        
        sc.addStructureListener(this);
    }
    
    public List<Vector4f> getSpheres(Structure structure) {
        return spheres.get(structure);
    }

    public void setSpheres(Structure structure, List<Vector4f> spheres) {
        this.spheres.get(structure).clear();
        this.spheres.get(structure).addAll(spheres);
    }

    public void addSphere(Structure structure, Vector4f sphere) {
        spheres.get(structure).add(sphere);
    }

    public void addSpheres(Structure structure, List<Vector4f> spheres) {
        this.spheres.get(structure).addAll(spheres);
    }

    public void clearSpheres(Structure structure) {
        spheres.get(structure).clear();
    }
    
    public boolean hasSpheres(Structure structure) {
        // might be called before structureAdded event is received (TestingSphereStrategy)
        List<?> ss = spheres.get(structure);
        return ss != null && !ss.isEmpty();
    }
    
    public List<Color> getSphereColors(Structure structure) {
        return sphereColors.get(structure);
    }

    public void setSphereColors(Structure structure, List<Color> colors) {
        sphereColors.get(structure).clear();
        sphereColors.get(structure).addAll(colors);
    }
    
    public void addSphereColor(Structure structure, Color color) {
        sphereColors.get(structure).add(color);
    }
    
    public void addSphereColors(Structure structure, List<Color> colors) {
        sphereColors.get(structure).addAll(colors);
    }
    
    public void clearSphereColors(Structure structure) {
        sphereColors.get(structure).clear();
    }
    
    public boolean hasSphereColors(Structure structure) {
        // might be called before structureAdded event is received (TestingSphereStrategy)
        List<?> colors = sphereColors.get(structure);
        return colors != null && !colors.isEmpty();
    }
    
    @Override
    public void structureAdded(StructureEvent e) {
        spheres.put(e.getStructure(), new ArrayList<Vector4f>());
        sphereColors.put(e.getStructure(), new ArrayList<Color>());
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        spheres.remove(e.getStructure());
        sphereColors.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }
    
}
