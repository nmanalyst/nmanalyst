package com.caversoft.loader.gromacs;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.AbstractDynamicsLoader;
import com.caversoft.loader.DynamicsResult;
import com.caversoft.loader.LoaderUtils;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.loader.io.RandomAccessInputStream;
import com.caversoft.loader.pdb.PDBStructureFileFilter;
import com.caversoft.loader.pdb.PDBStructureLoader;
import com.caversoft.structure.Structure;
import com.caversoft.structure.exception.StructureInconsistenceException;
import com.caversoft.structure.io.AtomPositionsInput;
import com.caversoft.structure.io.RandomAccessAtomPositionsInput;
import com.caversoft.structure.tertiary.BufferedAtomPositions;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import org.apache.commons.io.FilenameUtils;

/**
 * Gromacs molecular dynamics loader. This loader supports loading data from
 * {@code Gro} ({@code PDB}) + {@code TRR} or {@code XTC} file formats.
 *
 * @author Lukáš Ďurovský <author24@nmanalyst.invalid>
 * @author Filip Volner <author12@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class GromacsStructureLoader extends AbstractDynamicsLoader {

    private static final String TRR_EXT = "trr";
    private static final String XTC_EXT = "xtc";
    
    /**
     * TRR or XTC trajectory inputs.
     */
    private List<RandomAccessTRRInputStream> trrStreams = new ArrayList<>();
    private List<RandomAccessXTCInputStream> xtcStreams = new ArrayList<>();

    @Override
    protected List<Structure> loadStructureImpl(File file) throws StructureLoaderException {
        if (new PDBStructureFileFilter().accept(file)) {
            // load from PDB
            return new PDBStructureLoader().loadStructureSync(file);
        } else {
            // load from Gro
            try (GroReader in = new GroReader(LoaderUtils.determineInputReader(file))) {
                Structure structure = in.readStructure();

                structure.setPDBId(FileUtilities.getFileNameZip(file.getName()));
                structure.setName(structure.getPDBId());

                List<Structure> structures = new ArrayList<>();
                structures.add(structure);

                return structures;
            } catch (IOException ex) {
                throw new StructureLoaderException("Failed to load topology", ex);
            }
        }
    }

    @Override
    public int countSnapshots(Structure structure, File[] sourceFiles)
            throws StructureLoaderException, InterruptedException {
        int snapshotCount = 0;

        for (File trajFile : sourceFiles) {
            RandomAccessTRRInputStream ratrrin = null;
            TRRInputStream trrin = null;
            XTCInputStream xtcin = null;
            try {
                InputStream in = LoaderUtils.determineInputStream(trajFile);
                if (FilenameUtils.isExtension(trajFile.getName(), TRR_EXT)) {
                    if (in instanceof RandomAccessInputStream) {
                        // count snapshots using random access
                        ratrrin = new RandomAccessTRRInputStream((RandomAccessInputStream) in);
                        snapshotCount += ratrrin.getSnapshotCount();
                    } else {
                        // count snapshots sequentially
                        trrin = new TRRInputStream(in);
                        snapshotCount += countSnapshotsSequentially(trrin);
                    }
                } else {
                    // warn about possible format misinterpretation
                    if (!FilenameUtils.isExtension(trajFile.getName(), XTC_EXT)) {
                        log.warn("Reading file " + trajFile.getPath() + " as XTC, but extension is: "
                                + FilenameUtils.getExtension(trajFile.getName()));
                    }
                    // must count snapshots sequentially due to XTC compression
                    xtcin = new XTCInputStream(LoaderUtils.determineInputStream(trajFile));
                    snapshotCount += countSnapshotsSequentially(xtcin);
                }
            } catch (IOException ex) {
                throw new StructureLoaderException("Failed to parse trajectory: " + trajFile, ex);
            } finally {
                if (ratrrin != null) {
                    closeQuietly(ratrrin);
                }
                if (trrin != null) {
                    closeQuietly(trrin);
                }
                if (xtcin != null) {
                    closeQuietly(xtcin);
                }
            }
        }

        return snapshotCount;
    }

    private int countSnapshotsSequentially(AtomPositionsInput in) throws IOException, InterruptedException {
        int snapshots = 0;
        try {
            while (true) {
                // enable interruption
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }
                
                in.readPositions();
                snapshots++;
            }
        } catch (EOFException ex) {
            // we reached end of file
            return snapshots;
        }
    }
    
    @Override
    public void loadOrExportTrajectory(File file, Structure structure, int snapshotLimit, File targetDir)
            throws StructureLoaderException, StructureInconsistenceException, StructureExportException, InterruptedException {
        if (file == null) {
            throw new IllegalArgumentException("Input trajectory file is null");
        }
        if (structure == null) {
            throw new IllegalArgumentException("Structure is null");
        }
        
        TRRInputStream trrin = null;
        XTCInputStream xtcin = null;
        try {
            AtomPositionsInput in;
            if (FilenameUtils.isExtension(file.getName(), TRR_EXT)) {
                trrin = new TRRInputStream(LoaderUtils.determineInputStream(file));
                in = trrin;
            } else {
                xtcin = new XTCInputStream(LoaderUtils.determineInputStream(file));
                in = xtcin;
            }
            
            int snapshotCount = 0;
            while (snapshotCount < snapshotLimit || snapshotLimit == -1) {
                // enable interruption
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }

                List<Vector3f> coords = in.readPositions();
                addOrExportSnapshot(structure, coords, snapshotCount, file, targetDir);
                snapshotCount++;
            }
        } catch (EOFException ex) {
            // EOF
        } catch (IOException ex) {
            throw new StructureLoaderException("Failed to parse trajectory", ex);
        } finally {
            if (trrin != null) {
                closeQuietly(trrin);
            }
            if (xtcin != null) {
                closeQuietly(xtcin);
            }
        }
    }

    @Override
    public DynamicsResult loadDynamicsImpl(File topology, File[] trajectories, int snapshotLimit)
            throws StructureLoaderException, StructureInconsistenceException, IOException, InterruptedException {
        // structure topology is loaded
        Structure structure = loadTopology(topology);

        // determine whether input will be buffered
        boolean buffered = true;
        List<RandomAccessAtomPositionsInput> inputs = new ArrayList<>();
        for (File trajectory : trajectories) {
            InputStream is = LoaderUtils.determineInputStream(trajectory);
            if (is instanceof RandomAccessInputStream) {
                if (FilenameUtils.isExtension(trajectory.getName(), TRR_EXT)) {
                    RandomAccessTRRInputStream in = new RandomAccessTRRInputStream((RandomAccessInputStream) is);
                    // check trajectory
                    checkTrajectory(in);
                    inputs.add(in);
                    trrStreams.add(in);
                } else {
                    // warn about possible format misinterpretation
                    if (!FilenameUtils.isExtension(trajectory.getName(), XTC_EXT)) {
                        log.warn("Reading file " + trajectory.getPath() + " as XTC, but extension is: "
                                + FilenameUtils.getExtension(trajectory.getName()));
                    }
                    RandomAccessXTCInputStream in = new RandomAccessXTCInputStream((RandomAccessInputStream) is);
                    // check trajectory
                    checkTrajectory(in);
                    inputs.add(in);
                    xtcStreams.add(in);
                }
            } else {
                buffered = false;
                break;
            }
        }

        if (buffered) {
            int topologyAtoms = structure.getAtomCount();
            
            // remove trailing atoms that do not appear in the trajectories
            for (RandomAccessAtomPositionsInput in : inputs) {
                if (in.getSnapshotCount() > 0) {
                    int trajectoryAtoms = in.readPositions(0).size();
                    trimStructure(structure, trajectoryAtoms);
                }
            }

            // load buffered
            BufferedAtomPositions bap = newBufferedAtomPositions(structure, inputs);
            structure.setAtomPositions(bap);

            // set sources
            List<File> sources = getTrajectorySources(trajectories, inputs);
            structure.setSources(sources);
            
            return new DynamicsResult(structure, topologyAtoms, structure.getAtomCount());
        } else {
            close();
            // trajectory will not be buffered
            for (File trajectory : trajectories) {
                loadTrajectory(trajectory, structure, snapshotLimit);
            }
            return new DynamicsResult(structure);
        }
    }

    @Override
    public void close() throws IOException {
        trrStreams.forEach(this::closeQuietly);
        xtcStreams.forEach(this::closeQuietly);
        trrStreams.clear();
        xtcStreams.clear();
    }

}
