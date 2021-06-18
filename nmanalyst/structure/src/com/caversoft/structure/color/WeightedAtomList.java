package com.caversoft.structure.color;

import com.caversoft.structure.primary.Atom;
import java.util.ArrayList;
import java.util.List;

/**
 * Class that holds weighted list of atoms corresponding to a single cell or
 * vertex. This information is required in order to color the surface.
 *
 * @author Matúš
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class WeightedAtomList {

    private List<Atom> atoms = new ArrayList<>();
    private List<Float> weights = new ArrayList<>();
    private float weightSum = 0;

    public WeightedAtomList() {
        // nothing
    }

    public WeightedAtomList(WeightedAtomList other) {
        atoms.addAll(other.atoms);
        weights.addAll(other.weights);
        weightSum = other.weightSum;
    }

    public void add(Atom atom, float weight) {
        atoms.add(atom);
        weights.add(weight);
        weightSum += weight;
    }

    public void remove(Atom atom) {
        int index = atoms.indexOf(atom);
        weightSum -= weights.get(index);
        atoms.remove(index);
        weights.remove(index);
    }

    public boolean contains(Atom atom) {
        return atoms.contains(atom);
    }

    public Atom getAtom(int i) {
        return atoms.get(i);
    }

    public float getWeight(int i) {
        return weights.get(i);
    }

    public float getNormalizedWeight(int i) {
        return weights.get(i) / weightSum;
    }

    public int size() {
        return atoms.size();
    }

    public boolean isEmpty() {
        return atoms.isEmpty();
    }

    public List<Atom> getAtoms() {
        return atoms;
    }

    public void merge(WeightedAtomList other, float weightMult) {
        for (int i = 0; i < other.size(); i++) {
            int j = atoms.indexOf(other.getAtom(i));
            if (j >= 0) {
                weights.set(j, (getWeight(j) + weightMult * (other.getWeight(i))) / (1f + weightMult));
            } else {
                add(other.getAtom(i), weightMult * other.getWeight(i));
            }
        }
        weightSum = 0;
        for (Float w : weights) {
            weightSum += w;
        }
    }

    @Override
    public String toString() {
        return "WeightedAtomList{" + "\n\tatoms=" + atoms + "\n\tweights=" + weights + "\n}";
    }
    
}
