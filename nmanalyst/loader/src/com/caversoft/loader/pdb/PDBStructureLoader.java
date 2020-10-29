package com.caversoft.loader.pdb;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.AbstractDynamicsLoader;
import com.caversoft.loader.DynamicsResult;
import com.caversoft.loader.LoaderUtils;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.structure.Structure;
import com.caversoft.structure.exception.StructureInconsistenceException;
import com.caversoft.structure.tertiary.AtomPositions;
import com.caversoft.structure.tertiary.BufferedAtomPositions;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import javax.vecmath.Vector3f;

/**
 * PDB file format loader.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class PDBStructureLoader extends AbstractDynamicsLoader {

    private static final int MEMORY_SNAPSHOT_LIMIT = 100;
    
    /**
     * Loads models form a PDB file as snapshots of a dynamics.
     * 
     * @param file
     * @param snapshotLimit
     * 
     * @return 
     */
    @Override
    public Future<DynamicsResult> loadDynamics(File file, int snapshotLimit) {
        if (file == null) {
            throw new IllegalArgumentException("file is null");
        }
        
        // submit task which will call loadDynamicsImpl
        return submitLoadDynamicsTask(file, new File[] {}, snapshotLimit);
    }

    @Override
    public DynamicsResult loadDynamicsSync(File file, int snapshotLimit) throws StructureLoaderException {
        try {
            return loadDynamics(file, snapshotLimit).get();
        } catch (InterruptedException | ExecutionException ex) {
            throw new StructureLoaderException("Structure loading failed", ex);
        }
    }

    @Override
    protected DynamicsResult loadDynamicsImpl(File topology, File[] trajectoryFiles, int snapshotLimit)
            throws StructureLoaderException, StructureInconsistenceException, InterruptedException {
        
        List<Structure> structures = new ArrayList<>();
        List<File> files = new ArrayList<>();
        
        files.add(topology);
        files.addAll(Arrays.asList(trajectoryFiles));

        structures.addAll(loadStructureImpl(topology));

        // topology file is loaded
        Structure structure = structures.get(0);
        if (files.size() == 1) {
            // TODO buffering
            // load dynamics from single file
            for (int i = 1; i < structures.size(); i++) {
                // copy loaded structures as trajectory
                Structure snapshot = structures.get(i);
                structure.addSnapshot(snapshot.getAtomPositions().getSnapshot(0)); // reference its ok here
                structure.addSource(new File(topology.getAbsolutePath() + "[" + snapshot.getModelId() + "]"));
            }
        } else {
            if (structures.size() != 1) {
                throw new StructureLoaderException("Loading of structure dynamics sequence failed! "
                        + "File contains multiple MODEL records.");
            }

            boolean useBuffering = false;
            // AJ: TODO remove
//            if ((snapshotLimit > 0) && (trajectoryFiles.length > snapshotLimit)) {
//                JOptionPane.showMessageDialog(null, String.format("Number of snapshots is limited to %d in the BETA version!", snapshotLimit));
//
//                for (int i = files.size() - 1; i >= snapshotLimit; i--) {
//                    files.remove(i);
//                }
//            }
            if (trajectoryFiles.length > MEMORY_SNAPSHOT_LIMIT || BufferedAtomPositions.FORCED_USAGE) {
                useBuffering = true;
            }

            // loadTrajectory expects sources to be set
            structure.setSources(files);
            
            if (useBuffering) {
                AtomPositions bufferedPositions = new BufferedAtomPositions(files, structure);
                ((BufferedAtomPositions) bufferedPositions).checkSequence();
                structure.setAtomPositions(bufferedPositions);
            } else {
                // trajectory files are processed
                for (int i = 0; ((i < trajectoryFiles.length) && (snapshotLimit == -1 || i < snapshotLimit - 1)); i++) {
                    //ph.setDisplayName("Loading " + (i + 2) + ". dynamics frame from file " + trajectoryFiles[i].getParentFile().getName() + "/" + trajectoryFiles[i].getName() + "...");
                    loadTrajectory(trajectoryFiles[i], structure, topology, snapshotLimit);
                }
            }
        }
        
        return new DynamicsResult(structure);
    }

    @Override
    protected List<Structure> loadStructureImpl(File file)
            throws StructureLoaderException, InterruptedException {
        
        try (PDBReader r = new PDBReader(LoaderUtils.determineInputReader(file))) {
            List<Structure> structures = r.readStructures();
            
            String pdbCode = FileUtilities.getFileNameZip(file.getName());
            for (Structure s : structures) {
                if (s.getPDBId() == null) { // PDB ID could be read from file
                    s.setPDBId(pdbCode);
                }
                s.setName(s.getPDBId());
                s.setSources(Arrays.asList(file));
            }
            
            return structures;
        } catch (IOException | InterruptedException ex) {
            throw new StructureLoaderException(ex.getMessage());
        }
    }

    @Override
    protected int countSnapshots(Structure structure, File[] sourceFiles)
            throws StructureLoaderException, StructureInconsistenceException {
        
        return sourceFiles.length;
    }

    @Override
    protected void loadTrajectory(File sourceFile, Structure structure, int snapshotLimit)
            throws StructureLoaderException, StructureInconsistenceException {
        
        loadTrajectory(sourceFile, structure, null, snapshotLimit);
    }
    
    private void loadTrajectory(File sourceFile, Structure structure, File structureFile, int snapshotLimit)
            throws StructureLoaderException, StructureInconsistenceException {
        
        // container for atom positions in a frame represented by given file is initialized
        List<Vector3f> atomPositions = new ArrayList<>();
        try {
            BufferedReader br = LoaderUtils.determineInputReader(sourceFile);
            String pdbLine;
            while ((pdbLine = br.readLine()) != null) {
                // loading header from PDB file
                if (PDBReader.startsWithIgnoreCase(pdbLine, "HEADER")) {
                    // structure name is compared to loaded name
                    String pdbId = PDBReader.safeSubstring(pdbLine, 62, 66).trim();
                    if (!pdbId.equalsIgnoreCase(structure.getPDBId())) {
                        log.warn("Structure names: " + structure.getPDBId() + ", " + pdbId + " do not match. "
                                + "Did you load different structures as an MD by intention?");
                    }
                } else if ((PDBReader.startsWithIgnoreCase(pdbLine, "ATOM") || PDBReader.startsWithIgnoreCase(pdbLine, "HETATM"))) {
                    atomPositions.add(new Vector3f(
                            Float.parseFloat(PDBReader.safeSubstring(pdbLine, 30, 38).trim()),
                            Float.parseFloat(PDBReader.safeSubstring(pdbLine, 38, 46).trim()),
                            Float.parseFloat(PDBReader.safeSubstring(pdbLine, 46, 54).trim())));
                }
            }
        } catch (IOException ioe) {
            throw new StructureLoaderException(ioe.getMessage());
        }
        // throw when snapshot atom count differs from structure's atom count
        if (structure.getAtomCount() != atomPositions.size()) {
            String structureFileOrPdbId = structureFile != null
                    ? structureFile.getName() : structure.getPDBId();
            
            throw new StructureInconsistenceException(String.format(
                    "Atom counts in structures: %s (%d), %s (%d) do not match.",
                    structureFileOrPdbId, structure.getAtomCount(),
                    sourceFile, atomPositions.size()));
        }
        structure.addSnapshot(atomPositions);
    }

    @Override
    protected void loadOrExportTrajectory(File sourceFile, Structure structure, int snapshotLimit, File targetDirectory) {
        throw new UnsupportedOperationException("Operation not supported");
    }

    @Override
    public void convertDynamicsToPDBSequence(File topology, File[] trajectoryFiles, File dir) {
        throw new UnsupportedOperationException("Conversion of dynamics from PDB to PDB not supported");
    }

}
