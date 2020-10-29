package com.caversoft.caverapi.caver3.api;

import caver.CalculationSettings;
import caver.api.Chains;
import caver.api.MovingAtomsProvider;
import caver.api.exceptions.DuplicatedResidueException;
import chemistry.pdb.SnapId;
import com.caversoft.log.Log;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * TODO rename, comment
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondrej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class MultipleFrameProvider implements MovingAtomsProvider {
    
    private static Log log = new Log(MultipleFrameProvider.class);
    
    private Set<Atom> atoms;
    private List<Integer> snapshots;
    private List<SnapId> snapshotIds = null;
    private Map<SnapId, Integer> snapshotsBySnapshotIds = null;
    private Map<Integer, SnapId> snapshotIdsBySnapshots = null;
    private List<File> files; // TODO remove
    private CalculationSettings cs;

    /**
     * Creates a CAVER 3 molecular data provider.
     * 
     * @param files
     * @param atoms
     * @param snapshots
     * @param cs calculation settings, {@code returnLoadedTunnelsOnly} flag is
     *   employed
     */
    public MultipleFrameProvider(List<File> files, List<Atom> atoms, List<Integer> snapshots, CalculationSettings cs) {
        this(files, new HashSet<>(atoms), snapshots, cs);
    }

    /**
     * Creates a CAVER 3 molecular data provider.
     * 
     * @param files
     * @param atoms
     * @param snapshots
     * @param cs calculation settings, {@code returnLoadedTunnelsOnly} flag is
     *   employed
     */
    public MultipleFrameProvider(List<File> files, Set<Atom> atoms, List<Integer> snapshots, CalculationSettings cs) {
        this.cs = cs;
        this.atoms = atoms;
        this.files = files;
        // include only snapshots within files, defensive instead of throwing
        this.snapshots = snapshots.stream()
                .limit(files.size())
                .collect(Collectors.toList());
        
        int removed = snapshots.size() - this.snapshots.size();
        if (removed > 0) {
            log.warn("Removed " + removed + " snapshots from computation as there was no input for them found");
        }
        
//        try {
//            AnalystToCaver3Convertor.setAtomRadii(cs.getAtomRadii());
//        } catch (IOException ex) {
//            Logger.getLogger(MultipleFrameProvider.class.getName()).log(Level.SEVERE, null, ex);
//        }
        AnalystToCaver3Convertor.setPeriodicTable(cs.getPeriodicTable());
    }
    
    public void setAtoms(Set<Atom> atoms) {
        this.atoms = atoms;
    }
    
    private Map<SnapId, Integer> getSnapshotIndices() {
        if (snapshotIds == null) {
            snapshotIds = new ArrayList<>();
            snapshotsBySnapshotIds = new HashMap<>();
            snapshotIdsBySnapshots = new HashMap<>();
            
            for (int i = 0; i < snapshots.size(); i++) {
                // FIXME source files might not be PDBs (XMLs, zipped)
                String name = files.get(i).getName(); // .replace(".pdb", ""), for CA 1.0 compatibility
                SnapId snapId = SnapId.create(new File(cs.getDirs().getPdbDir(), name));
                
                // make loading more tunnel name safe
                if (cs.returnLoadedTunnelsOnly()) {
                    if (!cs.getDirs().getTunnelsFile(snapId).exists()) {
                        // try with .pdb extension
                        snapId = SnapId.create(new File(cs.getDirs().getPdbDir(), name + ".pdb"));
                    }
                }

                snapshotIds.add(snapId);
                snapshotsBySnapshotIds.put(snapId, i);
                snapshotIdsBySnapshots.put(i, snapId);
            }
        }
        
        return snapshotsBySnapshotIds;
    }

    @Override
    public int getSnapshotCount() {
        return snapshots.size();
    }

    @Override
    public SnapId getSnapshot(int index) {
        return getSnapshots().get(index);
    }

    public SnapId getSnapshotIdBySnapshot(int snapshot) {
        if (snapshotIds == null) {
            getSnapshotIndices();
        }
        return snapshotIdsBySnapshots.get(snapshot);
    }
    
    @Override
    public List<SnapId> getSnapshots() {
        if (snapshotIds == null) {
            getSnapshotIndices();
        }
        return snapshotIds;
    }
    
    @Override
    public Chains getAtoms(SnapId snap) {
        int frameIndex = getSnapshotIndices().get(snap);
        if (frameIndex == -1) {
            return null;
        }
        
        int snapshot = snapshots.get(frameIndex);

        Chains chains = new Chains();
        Map<Residue, SortedSet<chemistry.Atom>> c3Residues = new TreeMap<>();

        for (Atom atom : atoms) {
            c3Residues.putIfAbsent(atom.getResidue(), new TreeSet<>());

            Set<chemistry.Atom> c3Atoms = c3Residues.get(atom.getResidue());

            chemistry.Atom c3Atm = AnalystToCaver3Convertor.convert(atom, atom.getPosition(snapshot));
            c3Atoms.add(c3Atm);
        }

        for (Residue res : c3Residues.keySet()) {
            try {
                chemistry.Residue c3Res = AnalystToCaver3Convertor.convert(res, c3Residues.get(res));
                // assign atoms with their residue
                for (chemistry.Atom c3a : c3Res.getAtoms()) {
                    c3a.setResidue(c3Res);
                }
                chains.addResidue(c3Res);
            } catch (DuplicatedResidueException ex) {
                Logger.getLogger(MultipleFrameProvider.class.getName()).log(Level.SEVERE, null, ex);
            }
        }

        return chains;
    }
    
}
