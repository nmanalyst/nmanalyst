package com.caversoft.structure.gui;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.log.Log;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.chemistry.AmberAminoAcids;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Residue;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import one.util.streamex.StreamEx;
import org.apache.commons.lang3.StringUtils;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.OnShowing;
import org.openide.windows.WindowManager;

/**
 * Warning manager which warns when a structure with missing atoms is loaded.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = MissingAtomsWarningManager.class)
public class MissingAtomsWarningManager implements StructureListener {

    /**
     * Log.
     */
    private Log log = new Log(MissingAtomsWarningManager.class);

    /**
     * Creates an instance of the warning manager.
     */
    public MissingAtomsWarningManager() {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
    }
    
    @Override
    public void structureAdded(StructureEvent e) {
        // find C-terms since they should have one more oxygen (OXT)
        Set<Residue> cTerms = StructureHelper.findCTermResidues(e.getStructure());
        
        // check missing atoms in residues
        Map<Residue, Set<String>> missing = StreamEx.of(e.getStructure().getResidues())
                .mapToEntry(r -> missingAtoms(r, cTerms))
                .filterValues(ma -> !ma.isEmpty())
                .toCustomMap(LinkedHashMap::new); // keep order of residues
        
        // write missing atoms warning to log
        missing.forEach((r, as) -> {
            String atoms = StringUtils.join(as, ", ");
            log.warn(String.format("There are missing atoms in residue %s %s: %s",
                    r.getChainSequenceIdef(), r.getIdentifier(), atoms));
        });
        
        if (!missing.isEmpty()) {
            int atoms = missing.values().stream().mapToInt(as -> as.size()).sum();
            String message = String.format(
                    "<html>Structure %s contains residues (%d) with missing atoms (%d).<br/>"
                            + "<b>Note:</b> Some calculations may produce incorrect results, "
                            + ".e.g., coloring by electrostatic potential.<br/><br/>"
                            + "For more details, see application log.",
                    e.getStructure().getName(), missing.size(), atoms);
            
            // do not block structureAdded event dispatching
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                Dialogs.showWarningDialog(message, "Missing Atoms");
            });
        }
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }
    
    private Set<String> missingAtoms(Residue r, Set<Residue> cTerms) {
        ResidueType rt = r.getType();
        if (rt == null) {
            // uknown residue
            return Collections.emptySet();
        }
     
        Set<String> atoms;
        if (cTerms.contains(r)) {
            atoms = AmberAminoAcids.getDefault().getCTermAtoms(rt).keySet();
        } else {
            atoms = AmberAminoAcids.getDefault().getAtoms(rt).keySet();
        }
        
        Set<String> missing = atoms.stream()
                .filter(a -> !a.startsWith("H")) // exclude hydrogens
                .filter(a -> r.findAtom(a) == null)
                .collect(Collectors.toSet());
        
        // C-term COO(H) oxygens might be named O1, O2 or differently
        if (cTerms.contains(r)) {
            // we know that residue is C-term, it has COO(H) group
            // remove O, OXT from missing, they might be named differently (O1, O2)
            missing.remove("O");
            missing.remove("OXT");
        }
        
        // check CD1 in ILE which might be named differently, e.g., CD
        if (r.getIdentifier().equals("ILE") && missing.contains("CD1")) {
            boolean delta = r.getAtoms().stream()
                    .filter(a -> a.getName().contains("CD"))
                    .count() > 0;
            if (delta) {
                log.info("Atom CD1 is named as CD in " + r.getChainSequenceIdef() + " ILE");
                missing.remove("CD1");
            }
        }
        
        // check missing O in unrecognized C-terms, missing TERs, etc.
        if (missing.contains("O")
                && (r.findAtom("O1") != null || r.findAtom("O2") != null)) {
            log.info("Atom O is named as O1 (or O2) in " + r.getChainSequenceIdef()
                    + " " + r.getIdentifier());
            missing.remove("O");
        }
        
        return missing;
    }
    
    /**
     * Registration.
     */
    @OnShowing
    public static class Registration implements Runnable {

        @Override
        public void run() {
            Lookup.getDefault().lookup(MissingAtomsWarningManager.class);
        }
        
    }
    
}
