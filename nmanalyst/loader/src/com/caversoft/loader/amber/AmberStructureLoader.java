package com.caversoft.loader.amber;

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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.vecmath.Vector3f;
import org.apache.commons.io.FilenameUtils;

/**
 * Amber molecular dynamics loader. Supports ASCII trajectory format and NetCDF binary format.
 *
 * @author Lukáš Ďurovský <author24@nmanalyst.invalid>
 * @author Filip Volner <author12@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class AmberStructureLoader extends AbstractDynamicsLoader {

    /**
     * NetCDF file format extensions.
     */
    private static final String[] NETCDF_EXTS = new String[] { "nc", "netcdf" };

    /**
     * Possible extra points when topology is loaded using PRMTOP reader.
     */
    private List<Integer> extraPointIndices = Collections.emptyList();
    /**
     * NetCDF or unzipped Traj trajectory inputs.
     */
    private List<NetCDFFileInputStream> ncStreams = new ArrayList<>();
    private List<RandomAccessTrajReader> trReaders = new ArrayList<>();

    @Override
    protected List<Structure> loadStructureImpl(File file) throws StructureLoaderException {
        if (new PDBStructureFileFilter().accept(file)) {
            // load from PDB
            return new PDBStructureLoader().loadStructureSync(file);
        } else {
            // load from PRMTOP
            try (PRMTOPReader in = new PRMTOPReader(LoaderUtils.determineInputReader(file))) {
                PRMTOPReader.StructureResult sr = in.readStructure();

                // keep extra point indices for further processing (loading or conversion)
                if (sr.getExtraPointIndices().size() > 0) {
                    extraPointIndices = new ArrayList<>(sr.getExtraPointIndices());
                }
                
                Structure structure = sr.getStructure();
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

    /**
     * @inheritDoc
     * <p>
     * Support for exporting dynamics to PDB's.
     */
    @Override
    protected int countSnapshots(Structure structure, File[] trajectoryFiles)
            throws StructureLoaderException, InterruptedException {
        
        int snapshotCount = 0;

        for (File trajFile : trajectoryFiles) {
            NetCDFFileInputStream ncin = null;
            TrajReader tr = null;
            try {
                if (FilenameUtils.isExtension(trajFile.getName(), NETCDF_EXTS)) {
                    // binary NetCDF
                    ncin = new NetCDFFileInputStream(trajFile);
                    snapshotCount += ncin.getSnapshotCount();
                } else {
                    // text trajectory (might be ZIPped)
                    InputStream in = LoaderUtils.determineInputStream(trajFile);
                    if (in instanceof RandomAccessInputStream) {
                        // snapshot counting using random access can be optimized
                        RandomAccessTrajReader ratr = new RandomAccessTrajReader(
                                (RandomAccessInputStream) in, structure.getAtomCount());
                        tr = ratr;
                        snapshotCount += ratr.getSnapshotCount();
                    } else {
                        tr = new TrajReader(in, structure.getAtomCount());
                        // count snapshots sequentially
                        while (true) {
                            // enable interruption
                            if (Thread.interrupted()) {
                                throw new InterruptedException();
                            }

                            tr.readPositions();
                            snapshotCount++;
                        }
                    }
                }
            } catch (EOFException ex) {
                // we reached end of the file
            } catch (IOException ex) {
                throw new StructureLoaderException("Failed to read trajectory: " + trajFile, ex);
            } finally {
                if (ncin != null) {
                    closeQuietly(ncin);
                }
                if (tr != null) {
                    closeQuietly(tr);
                }
            }
        }

        return snapshotCount;
    }

    @Override
    protected void loadOrExportTrajectory(File file, Structure structure, int snapshotLimit, File exportDir)
            throws StructureLoaderException, StructureInconsistenceException, StructureExportException, InterruptedException {
        
        if (file == null) {
            throw new IllegalArgumentException("Input trajectory file is null");
        }
        if (structure == null) {
            throw new IllegalArgumentException("Structure is null");
        }

        NetCDFFileInputStream ncin = null;
        TrajReader tr = null;
        try {
            AtomPositionsInput in;
            if (FilenameUtils.isExtension(file.getName(), NETCDF_EXTS)) {
                ncin = new NetCDFFileInputStream(file);
                in = ncin;
            } else {
                tr = new TrajReader(LoaderUtils.determineInputStream(file), structure.getAtomCount());
                in = tr;
            }

            int snapshotCount = 0;
            
            // hash indices of extra points that were not loaded
            Set<Integer> skippedPositions = extraPointIndices.isEmpty()
                    ? Collections.emptySet()
                    : new HashSet<>(extraPointIndices);
            
            // read snapshots one by one allowing task cancellation
            while (snapshotCount < snapshotLimit || snapshotLimit == -1) {
                // enable interruption
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }

                List<Vector3f> positions = in.readPositions();
                // removes the positions corresponding to the extra points that were not loaded
                if (!skippedPositions.isEmpty()) {
                    positions = IntStream.range(0, positions.size())
                            .filter(i -> skippedPositions.contains(i) == false)
                            .mapToObj(positions::get)
                            .collect(Collectors.toList());
                }

                addOrExportSnapshot(structure, positions, snapshotCount, file, exportDir);
                snapshotCount++;
            }
        } catch (EOFException | IllegalArgumentException ex) {
            // everything was read
        } catch (IOException ex) {
            throw new StructureLoaderException("Failed to read trajectory", ex);
        } finally {
            if (ncin != null) {
                closeQuietly(ncin);
            }
            if (tr != null) {
                closeQuietly(tr);
            }
        }
    }

    @Override
    public DynamicsResult loadDynamicsImpl(File topology, File[] trajectories, int snapshotLimit)
            throws StructureLoaderException, StructureInconsistenceException, IOException, InterruptedException {
        
        Structure structure = loadTopology(topology);

        // determine whether input will be buffered
        boolean buffered = true;
        List<RandomAccessAtomPositionsInput> inputs = new ArrayList<>();
        for (File trajectory : trajectories) {
            if (FilenameUtils.isExtension(trajectory.getName(), NETCDF_EXTS)) {
                NetCDFFileInputStream in = new NetCDFFileInputStream(trajectory);
                checkTrajectory(in);
                inputs.add(in);
                ncStreams.add(in);
            } else {
                InputStream in = LoaderUtils.determineInputStream(trajectory);
                if (in instanceof RandomAccessInputStream) {
                    RandomAccessTrajReader tr = new RandomAccessTrajReader(
                            (RandomAccessInputStream) in, structure.getAtomCount());
                    checkTrajectory(tr);
                    inputs.add(tr);
                    trReaders.add(tr);
                } else {
                    buffered = false;
                    break;
                }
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

            // removes the extra point indices from the positions
            // this effectively sets the breaks for extra points that were not loaded
            if (!extraPointIndices.isEmpty()) {
                bap.removePositions(extraPointIndices);
            }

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
        ncStreams.forEach(this::closeQuietly);
        trReaders.forEach(this::closeQuietly);
        ncStreams.clear();
        trReaders.clear();
    }

}
