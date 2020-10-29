package com.caversoft.loader;

import com.caversoft.structure.Structure;
import java.io.File;
import java.util.Collections;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class StructureLoaderEvent {

    private final File topology;
    private final File[] trajectoryFiles;
    private final int trimmedAtoms;
    private final List<Structure> structures;
    private final Throwable cause;

    private StructureLoaderEvent(File file, List<Structure> structures, Throwable cause) {
        this.topology = file;
        this.trajectoryFiles = null;
        this.trimmedAtoms = 0;
        this.structures = (structures != null) ? Collections.unmodifiableList(structures) : null;
        this.cause = cause;
    }
    
    private StructureLoaderEvent(File topology, File[] trajectoryFiles, int trimmedAtoms, Structure structure, Throwable cause) {
        this.topology = topology;
        this.trajectoryFiles = trajectoryFiles;
        this.trimmedAtoms = trimmedAtoms;
        this.structures = (structure != null) ? Collections.singletonList(structure) : null;
        this.cause = cause;
    }
    
    public static StructureLoaderEvent structureFailed(File file, Throwable cause) {
        return new StructureLoaderEvent(file, null, cause);
    }
    
    public static StructureLoaderEvent structuresLoaded(File file, List<Structure> structure) {
        return new StructureLoaderEvent(file, structure, null);
    }
    
    public static StructureLoaderEvent dynamicsFailed(File topology, File[] trajectoryFiles, Throwable cause) {
        return new StructureLoaderEvent(topology, trajectoryFiles, 0, null, cause);
    }
    
    public static StructureLoaderEvent dynamicsLoaded(File topology, File[] trajectoryFiles, int trimmedAtoms, Structure structure) {
        return new StructureLoaderEvent(topology, trajectoryFiles, trimmedAtoms, structure, null);
    }
    
    public boolean isFailed() {
        return cause != null;
    }
    
    public boolean isLoaded() {
        return structures != null;
    }
    
    public boolean isDynamics() {
        return trajectoryFiles != null;
    }

    public File getTopology() {
        return topology;
    }
    
    public File getFile() {
        return getTopology();
    }

    public File[] getTrajectoryFiles() {
        return trajectoryFiles;
    }

    public int getTrimmedAtoms() {
        return trimmedAtoms;
    }
    
    public Structure getStructure() {
        return structures.get(0);
    }
    
    public List<Structure> getStructures() {
        return structures;
    }
    
    public int getStructureCount() {
        return structures.size();
    }

    public Throwable getCause() {
        return cause;
    }
    
}
