package com.caversoft.structure.color;

import com.caversoft.color.Color;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.algorithm.AtomSearchGrid;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.boundingbox.StructureBoundingBox;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = AtomColoringManager.class)
public class AtomColoringManager implements StructureListener, StructureModificationListener {

    public static enum Weighting {
        LINEAR,
        CUBIC
    }
    
    private static final float DEFAULT_RANGE = 3f;
    private static final Weighting DEFAULT_WEIGHTING = Weighting.CUBIC;
    
    private static AtomColoringManager instance = null;
    
    private Map<Structure, AtomSearchGrid> searchGrids = new HashMap<>();

    public AtomColoringManager() {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);
    }

    public static AtomColoringManager getDefault() {
        if (instance == null) {
            instance = Lookup.getDefault().lookup(AtomColoringManager.class);
        }
        return instance;
    }
    
    /**
     * Calculates a color for a vertex using surroundings atoms.
     *
     * @param structure Target structure.
     * @param vertex A vertex to color.
     * 
     * @return Color of vertex.
     */
    public Color generateColor(Structure structure, Vertex vertex) {
        StructureColorController controller = Lookup.getDefault().lookup(StructureColorController.class);
        StructureColorProfile colorProfile =
                (StructureColorProfile) controller.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, structure);

        // generate weighted atoms info
        WeightedAtomList weightedAtoms = generateAtoms(structure, vertex.getPosition(), 3f, Weighting.CUBIC);

        // compute color
        Vector3f color = new Vector3f();
        float weightSum = 0;
        for (int i = 0; i < weightedAtoms.size(); i++) {
            Atom atom = weightedAtoms.getAtom(i);
            Vector3f atomColor = colorProfile.getColor(atom).toVector();
            float weight = weightedAtoms.getWeight(i);
            atomColor.scale(weight);
            color.add(atomColor);
            weightSum += weight;
        }
        color.scale(1f / weightSum);

        return new Color(color);
    }

    /**
     * Calculates a weighted atom list for each vertex from given list.
     *
     * @param structure Target structure.
     * @param vertices A list of vertices to color.
     * 
     * @return Weighted atom lists. The size and order of elements in this list
     *     matches size and order of elements in the input list of vertices.
     */
    public List<WeightedAtomList> generateColoringInfo(Structure structure, List<Vertex> vertices) {
        List<WeightedAtomList> wal = new ArrayList<>(vertices.size());
        for (Vertex vertex : vertices) {
            wal.add(generateAtoms(structure, vertex.getPosition(), DEFAULT_RANGE, DEFAULT_WEIGHTING));
        }
        return wal;
    }
    
    /**
     * Calculates atom weights for each Tuple3f in a given list according to distance of these atoms from the point in space. This
     * can be used for instance to color each vertex of a mesh according to near atoms. The method uses regular search grid to
     * search atoms in the molecule faster.
     *
     * @param structure Target structure.
     * @param point A point in the space.
     * @param range
     * @param weighting
     * 
     * @return weighted atom list.
     */
    public WeightedAtomList generateAtoms(Structure structure, Tuple3f point, float range, Weighting weighting) {
        AtomSearchGrid sg = searchGrids.get(structure);
        if (sg == null) {
            StructureBoundingBox bb = new StructureBoundingBox(structure.getAtomsExcludingSolvent());
            sg = new AtomSearchGrid(structure, bb.getMinXYZ(), bb.getMaxXYZ());
            searchGrids.put(structure, sg);
        }

        float agCellSize = sg.getCellSize();
        WeightedAtomList wal = new WeightedAtomList();
        int[] coords = sg.getLocalCoords(point);
        int x = coords[0];
        int y = coords[1];
        int z = coords[2];

        // compute the closes atom in order to obtain the current vertex chain
        while (wal.isEmpty()) {
            // we need at least one neighbour cell since the point P may lie anywhere inside the current cell
            int rr = 1 + (int) Math.floor(range / agCellSize);
            for (int i = -rr; i <= rr; i++) {
                for (int j = -rr; j <= rr; j++) {
                    for (int k = -rr; k <= rr; k++) {
                        List<Atom> atoms = sg.getCellContent(x + i, y + j, z + k);
                        if (atoms != null) {
                            for (Atom atom : atoms) {
                                try {
                                    float distance = VecmathUtils.distance(atom.getPosition(structure.getCurrentKeyframe()), point);
                                    if (distance < range) {
                                        float w = range - distance;
                                        if (weighting == Weighting.LINEAR) {
                                            // prevent
                                            distance = Math.max(0.001f, distance);
                                            wal.add(atom, 1f / distance);
                                        } else if (weighting == Weighting.CUBIC) {
                                            if (atom.getPartialCharge() >= -0.1f && atom.getPartialCharge() <= 0.1f) {
                                                wal.add(atom, 10 * w * w * w);
                                            } else {
                                                wal.add(atom, w * w * w);
                                            }
                                        }
                                    }
                                } catch (IndexOutOfBoundsException ex) {
                                }
                            }
                        }
                    }
                }
            }
            // FIXME - the fail safe
            if (range > 20f) {
                return wal;
            }
            range += 0.25f;
        }
        
        return wal;
    }

    @Override
    public void structureAdded(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        searchGrids.remove(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        searchGrids.remove(e.getStructure());
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        searchGrids.remove(structure);
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        searchGrids.remove(structure);
    }
    
}
