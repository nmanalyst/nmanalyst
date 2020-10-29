package com.caversoft.loader.pdbx;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.AbstractStructureLoader;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Base class for loading PDBX and MMCIF file formats.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class AbstractPDBXMMCIFStructureLoader extends AbstractStructureLoader {
    
    protected static final ModelId DEFAULT_MODEL_ID = ModelId.empty();
    
    protected void addResidueIfAtomsPresent(Residue residue,
            Map<ModelId, Structure> structures,
            Map<ModelId, Map<String, List<Atom>>> atoms,
            File file) {
        // check whether there are atoms for residue
        // coordinates might not be present in crystal
        atoms.forEach((modelId, modelAtoms) -> {
            List<Atom> residueAtoms = modelAtoms.getOrDefault(residue.getSequenceIdef(), Collections.emptyList());
            if (residueAtoms.isEmpty()) {
                return;
            }
            
            Structure s = structures.computeIfAbsent(modelId, mId -> newStructure(mId, file));
            
            Chain ch = s.getChain(residue.getChain().getIdentifier());
            if (ch == null) {
                ch = new Chain();
                ch.setIdentifier(residue.getChain().getIdentifier());
                s.addChain(ch);
            }
            
            Residue copy = Residue.newInstance(residue, ch, false);
            // residue is added to structure
            ch.addResidue(copy);
            // add atoms to residue
            residueAtoms.forEach(copy::addAtom);
        });
    }
    
    /**
     * Processes alternate locations of atoms.
     * <p>
     * TODO move to StructureController in version 3.0
     * 
     * @param structures structures
     */
    protected void processAtomAlternateLocations(Collection<Structure> structures) {
        structures.forEach(s -> {
            for (Residue r : s.getResidues()) {
                // preferred alternate location of completely loaded residue is computed
                r.processAlternateLocations();
                if (!r.getRemovedAlternateLocations().isEmpty()) {
                    log.info(s.getPDBId()
                            + ": removed atoms with alternate locations " + r.getRemovedAlternateLocations().toString()
                            + " in residue " + r.getSequenceNumber() + " " + r.getIdentifier());
                }
            }
        });
    }
    
    private Structure newStructure(ModelId modelId, File file) {
        Structure s = new Structure();
        
        s.setPDBId(FileUtilities.getFileNameZip(file.getName()));
        s.setName(s.getPDBId());
        s.setSources(Arrays.asList(file));
        
        if (!modelId.equals(DEFAULT_MODEL_ID)) {
            s.setModelId(modelId.get());
        }
        
        return s;
    }
    
    protected static class ModelId {
        
        Optional<Integer> pdbModelNum;

        ModelId(Integer value) {
            this.pdbModelNum = Optional.ofNullable(value);
        }
        
        public static ModelId empty() {
            return new ModelId(null);
        }
        
        public static ModelId of(int value) {
            return new ModelId(value);
        }

        public int get() {
            return pdbModelNum.get();
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            ModelId other = (ModelId) obj;
            return Objects.equals(this.pdbModelNum, other.pdbModelNum);
        }

        @Override
        public int hashCode() {
            return pdbModelNum.hashCode();
        }
        
    }
    
}
