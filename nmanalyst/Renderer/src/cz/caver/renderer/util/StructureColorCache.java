package cz.caver.renderer.util;

import com.caversoft.color.Color;
import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.ColoringGroup;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Enables structure color caching which speeds up CPU rendering time.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = StructureColorCache.class)
public class StructureColorCache implements StructureListener, StructureModificationListener, ColorListener {

    private StructureColorController colorController
            = Lookup.getDefault().lookup(StructureColorController.class);
    
    private Map<Structure, Map<ColoringGroup, Map<Atom, Color>>> atomColors = new HashMap<>();

    /**
     * Returns structure color cache singleton.
     * 
     * @return 
     */
    public static StructureColorCache getDefault() {
        return Lookup.getDefault().lookup(StructureColorCache.class);
    }
    
    public StructureColorCache() {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);
        
        colorController.addColorListener(this);
    }
    
    public Color getColor(ColoringGroup group, Atom atom) {
        Map<ColoringGroup, Map<Atom, Color>> colorsByGroups = atomColors.get(atom.getStructure());
        if (colorsByGroups == null) {
            colorsByGroups = new HashMap<>();
            atomColors.put(atom.getStructure(), colorsByGroups);
        }
        
        Map<Atom, Color> colors = colorsByGroups.get(group);
        if (colors == null) {
            colors = initColors(colorsByGroups, atom.getStructure(), group);
        }
        
        return colors.get(atom);
    }
    
    // TODO remove in release3. See, e.g., RenderableStructure.renderImpl
    public boolean checkAtomColors(Structure structure) {
        Map<ColoringGroup, Map<Atom, Color>> colors = atomColors.get(structure);
        if (colors == null) {
            // colors will be initialized on demand
            return true;
        }
        OptionalInt minColorCount = colors.values().stream()
                .mapToInt(ac -> ac.size()).min();
        if (minColorCount.isPresent()) {
            return minColorCount.getAsInt() >= structure.getAtomCount();
        }
        return true;
    }
    
    private Map<Atom, Color> initColors(Map<ColoringGroup, Map<Atom, Color>> colorsByGroups, Structure structure, ColoringGroup group) {
        StructureColorProfile scp =
                (StructureColorProfile) colorController.getColorProfile(group, structure);
        
        Map<Atom, Color> colors = structure.getAtoms().stream()
                .collect(Collectors.toMap(Function.identity(), a -> scp.getColor(a)));
        
        colorsByGroups.put(group, colors);
        
        return colors;
    }
    
    @Override
    public void structureAdded(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        atomColors.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        atomColors.remove(e.getStructure());
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> elements) {
        atomColors.remove(structure);
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> elements) {
        atomColors.remove(structure);
    }

    @Override
    public void colorableAdded(Colorable colorable) {
        // nothing
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        // nothing
    }
    
    @Override
    public void activeColorableChanged(Colorable colorable) {
        // nothing
    }
    
    @Override
    public void coloringChanged(ColoringGlobalType type) {
        if (type == ColoringGlobalType.STRUCTURE) {
            // Every structure, not only the active colourable. The event does not say whose
            // colouring changed, and a strategy applied to a structure that is not the active
            // colourable -- which is how normal-mode fluctuation colouring reaches the second of
            // two structures computed together -- used to leave that structure's colours cached
            // under its previous strategy. Every representation reading this cache then kept
            // drawing them; Cartoon, which does not read it, showed the right colours, and the
            // structure only corrected itself when something else happened to rebuild it.
            //
            // Evicting too much can only cost a rebuild; evicting too little is exactly that bug.
            // RenderManager.coloringChanged already treats this event as touching every structure
            // (it marks all of them dirty), so this brings the cache into line with it.
            atomColors.clear();
        }
    }

    @Override
    public void coloringGroupRegistered() {
        // nothing
    }
    
}
