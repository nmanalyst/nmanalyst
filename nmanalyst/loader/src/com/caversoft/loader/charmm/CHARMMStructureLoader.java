package com.caversoft.loader.charmm;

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
import com.caversoft.structure.io.RandomAccessAtomPositionsInput;
import com.caversoft.structure.tertiary.BufferedAtomPositions;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Lukáš Ďurovský <author24@nmanalyst.invalid>
 * @author Filip Volner <author12@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class CHARMMStructureLoader extends AbstractDynamicsLoader {

    /**
     * DCD trajectory inputs.
     */
    private List<RandomAccessDCDInputStream> dcdStreams = new ArrayList<>();

    @Override
    protected List<Structure> loadStructureImpl(File file) throws StructureLoaderException {
        if (new PDBStructureFileFilter().accept(file)) {
            // load from PDB
            return new PDBStructureLoader().loadStructureSync(file);
        } else {
            // load from PSF
            try (PSFReader in = new PSFReader(LoaderUtils.determineInputReader(file))) {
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
            throws StructureLoaderException, StructureInconsistenceException, InterruptedException {
        int snapshotCount = 0;

        for (File trajFile : sourceFiles) {
            try (InputStream is = LoaderUtils.determineInputStream(trajFile)) {
                if (is instanceof RandomAccessInputStream) {
                    // snapshot counting using random access can be optimized
                    RandomAccessDCDInputStream dcd = new RandomAccessDCDInputStream((RandomAccessInputStream) is);
                    snapshotCount += dcd.getSnapshotCount();
                } else {
                    // count snapshots sequentially
                    DCDInputStream dcd = new DCDInputStream(is);
                    while (true) {
                        // enable interruption
                        if (Thread.interrupted()) {
                            throw new InterruptedException();
                        }

                        dcd.readPositions();
                        snapshotCount++;
                    }
                }
            } catch (EOFException ex) {
                // we reached end of the file
            } catch (IOException ex) {
                throw new StructureLoaderException("Failed to parse trajectory: " + trajFile, ex);
            }
        }

        return snapshotCount;
    }

    @Override
    protected void loadOrExportTrajectory(File file, Structure structure, int snapshotLimit, File targetDir)
            throws StructureLoaderException, StructureInconsistenceException, StructureExportException, InterruptedException {
        try (DCDInputStream is = new DCDInputStream(LoaderUtils.determineInputStream(file))) {
            int snapshotCount = 0;
            // read snapshots one by one allowing task cancellation
            while (snapshotCount < snapshotLimit || snapshotLimit == -1) {
                // enable interruption
                if (Thread.interrupted()) {
                    throw new InterruptedException();
                }

                List<Vector3f> positions = is.readPositions();
                addOrExportSnapshot(structure, positions, snapshotCount, file, targetDir);
                snapshotCount++;
            }
        } catch (EOFException ex) {
            // EOF
        } catch (IOException ex) {
            throw new StructureLoaderException("Failed to read trajectory", ex);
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
            InputStream is = LoaderUtils.determineInputStream(trajectory);
            if (is instanceof RandomAccessInputStream) {
                RandomAccessDCDInputStream in = new RandomAccessDCDInputStream((RandomAccessInputStream) is);
                // check trajectory
                checkTrajectory(in);
                inputs.add(in);
                dcdStreams.add(in);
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
        for (RandomAccessDCDInputStream dcd : dcdStreams) {
            closeQuietly(dcd);
        }
        dcdStreams.clear();
    }

}
