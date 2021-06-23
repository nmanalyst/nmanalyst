package cz.caver.gui.search;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.openide.util.Lookup;

/**
 * TODO merge with Functions
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class RemoveHelper {

    private static RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    private static StructureController structureController = Lookup.getDefault().lookup(StructureController.class);

    public static void remove(Structure structure, StructureElement elements) {
        remove(structure, Collections.singleton(elements));
    }
    
    public static void remove(Structure structure, Set<StructureElement> elements) {
        Set<StructureElement> structureElements = new HashSet<>();
        for (StructureElement e : elements) {
            if (e.getStructure().equals(structure)) {
                structureElements.add(e);
            }
        }
        
        remove(Collections.singletonMap(structure, structureElements));
    }
    
    public static void remove(Map<Structure, ? extends Set<? extends StructureElement>> elements) {
        elements.forEach((s, se) -> {
            structureController.lockStructureWrite(s);
            try {
                Set<Atom> atoms = new HashSet<>();
                for (StructureElement element : se) {
                    if (element instanceof Residue) {
                        atoms.addAll(((Residue) element).getAllAtoms());
                    } else if (element instanceof Atom) {
                        atoms.add((Atom) element);
                    }
                }

                // the list is important because of id's renumbering when removing atom!!!
                // Atom.equals then does not work!
                s.removeAtoms(atoms);

                structureController.updateStructureRemovedElements(s, new ArrayList<>(atoms));
            } finally {
                structureController.unlockStructureWrite(s);
            }
        });
    
        RenderingRefresher.requestRefresh();
    }
    
}
