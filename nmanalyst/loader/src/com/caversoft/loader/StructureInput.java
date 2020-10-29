package com.caversoft.loader;

import com.caversoft.structure.Structure;
import java.io.File;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 * @author xjurc
 */
public interface StructureInput {
    
    Structure readStructure(File file);
    
    List<Structure> readStructures(File file);
    
    Structure readStructure(File topology, File trajectory);
    
    Structure readStructure(File topology, File[] snapshots);
    
    List<Vector3f[]> readTrajectory(Structure structure, File trajectory);
    
    List<Vector3f[]> readTrajectory(Structure structure, File[] snapshots);
    
}
