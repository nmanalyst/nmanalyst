package com.caversoft.structure.symmetry;

import com.caversoft.core.collection.ListUtils;
import com.caversoft.core.math.utilities.MathUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.WindowManager;

/**
 * Enables or disables structure symmetries.
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = SymmetryController.class)
public class SymmetryController implements StructureListener {

    private final Map<Structure, Map<Integer, Set<Chain>>> symmetryChains = new HashMap<>();
    private final Map<Structure, Map<Chain, Chain>> chainCrossReferences = new HashMap<>();
    private final Map<Structure, Map<Chain, Map<Residue, Residue>>> residueCrossReferences = new HashMap<>();

    private StructureController structureController;

    private Set<Structure> runningComputations = new HashSet<>();
    
    private final List<SymmetryListener> listeners = new ArrayList<>();

    public SymmetryController() {
        structureController = Lookup.getDefault().lookup(StructureController.class);
        init();
    }

    private void init() {
        structureController.addStructureListener(this);
    }

    public Map<Integer, Set<Chain>> getSymmetryChains(Structure structure) {
        Map<Integer, Set<Chain>> chains = symmetryChains.get(structure);
        if (chains == null) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(chains);
    }
    
    public boolean isActiveSymmetry(Structure structure, int index) {
        return symmetryChains.containsKey(structure) && symmetryChains.get(structure).containsKey(index);
    }
    
    public boolean isComputationRunning(Structure structure) {
        return runningComputations.contains(structure);
    }

    public Set<StructureElement> toggleAllStructureSymmetry(Structure structure, boolean enabled) {
        if (runningComputations.contains(structure)) {
            return Collections.emptySet();
        }
        
        runningComputations.add(structure);
        
        Set<StructureElement> modifiedElements = new HashSet<>();
        try {
            // retain chain order
            Set<Chain> chainsToRemove = new LinkedHashSet<>();

            // modify structure when there two or more symmetries
            int symmetryCount = structure.getSymmetryCount();
            for (int index = 1; index < symmetryCount; index++) {
                if (enabled) {
                    modifiedElements.addAll(addStructureSymmetry(structure, index));
                } else {
                    // remove in reversed order, performance optimization due to
                    // FastAtomPositions beeing backed by ArrayList
                    // http://java-performance.info/arraylist-performance/
                    chainsToRemove.addAll(removeStructureSymmetry(structure, symmetryCount - index));
                }
            }

            if (!enabled) {
                // remove all atoms at once, perfomance optimization
                Set<Atom> atomsToRemove = new HashSet<>();
                for (Chain chain : chainsToRemove) {    
                    atomsToRemove.addAll(chain.getAtoms());
                }
                structure.removeAtoms(atomsToRemove);                
                // pass removed chains to modified elements
                modifiedElements.addAll(chainsToRemove);
            }

            structure.refreshPresentElementTypes();
        } finally {
            runningComputations.remove(structure);
        }
        
        // probably, we will not be called on EDT
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            if (enabled) {
                fireSymmetriesAdded(structure);
            } else {
                fireSymmetriesRemoved(structure);
            }
        });
        
        return modifiedElements;
    }
    
    private Set<StructureElement> addStructureSymmetry(Structure structure, int index) {
        if (index < 0 || index >= structure.getSymmetryCount()) {
            return Collections.emptySet();
        }

        Matrix4f symmetry = structure.getSymmetry(index).getMatrix();

        if (MathUtilities.isIdentityMatrix(symmetry)) {
            return Collections.emptySet();
        }

        if (!symmetryChains.containsKey(structure)) {
            symmetryChains.put(structure, new HashMap<>());
        }

        if (!symmetryChains.get(structure).containsKey(index)) {
            symmetryChains.get(structure).put(index, new TreeSet<>());
        }

        Set<StructureElement> addedChains = new HashSet<>();

        // generated serial numbers follow serial numbers in previous sub-unit
        SerialNumberGenerator generator = new SerialNumberGenerator(
                ListUtils.getLast(structure.getAtoms()).getSerialNumber() + 1);
        
        // x' = Mx + T
        for (Chain chain : structure.getChains()) {
            if (!chain.isSymmetryBaseChain()) {
                continue;
            }

            Map<Residue, Residue> references = new HashMap<>();
            Chain newChain = StructureHelper.deeplyCopyChain(chain, generator, references);

            newChain.setSymmetryBaseChain(false);
            structure.addChain(newChain);
            addedChains.add(newChain);

            for (Atom atom : newChain.getAtoms()) {
                // add new atom position
                Vector3f p = new Vector3f(atom.getPosition());
                symmetry.transform(p);
                p.add(new Vector3f(symmetry.m03, symmetry.m13, symmetry.m23));
                
                structure.getAtomPositions()
                        .setPosition(atom.getId(), atom.getStructure().getCurrentKeyFrameSafe(), p);
            }

            symmetryChains.get(structure).get(index).add(newChain);
            
            Map<Chain, Chain> chainReferences = chainCrossReferences.get(structure);
            if (chainReferences == null) {
                chainReferences = new HashMap<>();
                chainCrossReferences.put(structure, chainReferences);
            }
            chainReferences.put(newChain, chain);
            
            Map<Chain, Map<Residue, Residue>> residueReferences = residueCrossReferences.get(structure);
            if (residueReferences == null) {
                residueReferences = new HashMap<>();
                residueCrossReferences.put(structure, residueReferences);
            }
            residueReferences.put(newChain, references);
        }

        return addedChains;
    }
    
    private Set<Chain> removeStructureSymmetry(Structure structure, int index) {
        if (!isActiveSymmetry(structure, index)) {
            return Collections.emptySet();
        }
        
        return symmetryChains.get(structure).remove(index);
    }

    public Chain getOriginalChain(Chain chain) {
        Map<Chain, Chain> references = chainCrossReferences.get(chain.getStructure());
        if (references == null) {
            return null;
        }
        return references.get(chain);
    }
    
    public Residue getOriginalResidue(Residue residue) {
        Map<Chain, Map<Residue, Residue>> structureReferences = residueCrossReferences.get(residue.getStructure());
        if (structureReferences == null) {
            return null;
        }
        Map<Residue, Residue> references = structureReferences.get(residue.getChain());
        if (references == null) {
            return null;
        }
        return references.get(residue);
    }

    public void applySymmetryOnSecondaryStructures(Chain chain) {
        Chain originalChain = getOriginalChain(chain);
        if (originalChain == null) {
            return;
        }

        for (Residue residue : chain.getResidues()) {
            Residue original = getOriginalResidue(residue);
            residue.setSecondaryStructureFamily(original.getSecondaryStructureFamily());
        }
        for (int snapshotId = 0; snapshotId < originalChain.getStructure().getKeyframeCount(); snapshotId++) {
            chain.addSecondaryStructure(snapshotId, originalChain.getSecondaryStructure(snapshotId));
        }
    }
    
    public void addSymmetryListener(SymmetryListener l) {
        listeners.add(l);
    }
    
    public void removeSymmetryListener(SymmetryListener l) {
        listeners.remove(l);
    }
    
    private void fireSymmetriesAdded(Structure structure) {
        for (SymmetryListener l : listeners) {
            l.symmetriesAdded(structure);
        }
    }
    
    private void fireSymmetriesRemoved(Structure structure) {
        for (SymmetryListener l : listeners) {
            l.symmetriesRemoved(structure);
        }
    }

    @Override
    public void structureAdded(StructureEvent e) {
        // computation of symmetries - symmetry enabled by default if any exists
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // no action needed
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // no action needed
    }
    
    private static class SerialNumberGenerator implements Supplier<Integer> {

        private int next;

        public SerialNumberGenerator(int first) {
            next = first;
        }
        
        @Override
        public Integer get() {
            return next++;
        }
        
    }
    
}
