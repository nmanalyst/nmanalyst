package cz.caver.controller.selection;

import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.HashSet;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "0182bf5b-498e-4876-ae18-f632afdf4d48",
    fieldOrder = { "atomSerialNumbers", "residueSequenceNumbers", "chainIdentifiers" })
public class StorableStructureSelection {
    
    @XStreamAlias("atomSerialNumbers")
    public Set<Integer> atomSerialNumbers;
    
    @XStreamAlias("residueSequenceNumbers")
    public Set<String> residueSequenceNumbers;
    
    @XStreamAlias("chainIdentifiers")
    public Set<String> chainIdentifiers;
    
    public StorableStructureSelection() {
        // For deserialization
    }
    
    public StorableStructureSelection(StructureSelection selection) {
        atomSerialNumbers = new HashSet<>();
        for (Atom atom : selection.getAtoms()) {
            atomSerialNumbers.add(atom.getSerialNumber());
        }
        residueSequenceNumbers = new HashSet<>();
        for (Residue residue : selection.getResidues()) {
            residueSequenceNumbers.add(residue.getChain().toString() + ":" + residue.getSequenceIdef());
        }
        chainIdentifiers = new HashSet<>();
        for (Chain chain : selection.getChains()) {
            chainIdentifiers.add(chain.getIdentifier());
        }
    }
    
}
