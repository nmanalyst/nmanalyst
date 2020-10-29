package cz.caver.controller.algorithm.loopsubdivision;

import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.primary.Atom;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import javax.vecmath.Vector3f;

/**
 * Vertex containing information about the coloring - atoms and their weights.
 */
public class AtomColoredVertex extends Vertex {
    public Map<Atom, Float> atomWeights = new HashMap<Atom, Float>();

    public AtomColoredVertex() {
        super();
    }

    public AtomColoredVertex(AtomColoredVertex other) {
        super(other);
        atomWeights.putAll(other.atomWeights);
    }
    
    public AtomColoredVertex(float x, float y, float z, float nx, float ny, float nz, Atom atom) {
        super(x, y, z, nx, ny, nz);
        atomWeights.put(atom, 1f);
    }
    
    public AtomColoredVertex(Vector3f pos, float nx, float ny, float nz, Atom atom) {
        super(pos, nx, ny, nz);
        atomWeights.put(atom, 1f);
    }
    
    public AtomColoredVertex(Vector3f pos, Atom atom) {
        super(pos);
        atomWeights.put(atom, 1f);
    }
    
    public AtomColoredVertex(Vector3f pos) {
        super(pos);
    }
    
    public AtomColoredVertex(Vector3f pos, Atom atom1, Atom atom2, float t) {
        super(pos);
        atomWeights.put(atom1, 1-t);
        atomWeights.put(atom2, t);
    }
    
    /**
     * Adds atom to atom list. Weight is calculated automatically to be
     * equal for all atoms in the list.
     */
    public void addAtom(Atom atom) {
        if (atomWeights.isEmpty()) {
            atomWeights.put(atom, 1f);
            return;
        }
        float w = 1/(float)atomWeights.size();
        Set<Atom> prevAtoms = atomWeights.keySet();
        for (Atom a : prevAtoms) {
            atomWeights.put(a, atomWeights.get(a)*(1-w));
        }
        atomWeights.put(atom, w);
    }
    
    /**
     * Adds atom with known weight to the list.
     */
    public void addAtom(Atom atom, float weight) {
        atomWeights.put(atom, weight);
    }
    
    public void interpolateWeights(AtomColoredVertex v1, AtomColoredVertex v2, float weight)
    {
        //float sum = 0f;
        atomWeights.clear();
        for (Entry<Atom, Float> entry: v1.atomWeights.entrySet()) {
            float c = (1f-weight) * entry.getValue();
            atomWeights.put(entry.getKey(), c);
            //sum += c;
        }
        for (Entry<Atom, Float> entry: v2.atomWeights.entrySet()) {
            Float w = atomWeights.get(entry.getKey());
            float c = weight * entry.getValue();
            if (w!= null) {
                atomWeights.put(entry.getKey(), w + c);
                //sum += w + c;
            } else {
                atomWeights.put(entry.getKey(), c);
                //sum += c;
            }
        }
        //System.out.println(sum);
        /*float cScale = 1f / sum;
        for (Entry<Atom, Float> entry: atomWeights.entrySet())
        {
            atomWeights.put(entry.getKey(), entry.getValue() * cScale);
        }*/
    }
    
    @Override
    public AtomColoredVertex clone() {
        return new AtomColoredVertex(this);
    }
}
