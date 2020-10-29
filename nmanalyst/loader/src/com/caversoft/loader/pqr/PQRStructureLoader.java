package com.caversoft.loader.pqr;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.loader.pdb.PDBStructureLoader;
import com.caversoft.loader.LoaderUtils;
import com.caversoft.structure.Structure;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * PDB file format loader.
 */
public class PQRStructureLoader extends PDBStructureLoader {
    
    @Override
    protected List<Structure> loadStructureImpl(File file)
            throws StructureLoaderException, InterruptedException {
        try (PQRReader r = new PQRReader(LoaderUtils.determineInputReader(file))) {
            List<Structure> structures = r.readStructures();
            
            String pdbCode = FileUtilities.getFileNameZip(file.getName());
            for (Structure s : structures) {
                s.setPDBId(pdbCode);
                s.setName(s.getPDBId());
                s.setSources(Arrays.asList(file));
            }
            
            return structures;
        } catch (IOException | InterruptedException ex) {
            throw new StructureLoaderException(ex.getMessage());
        }
    }

    @Override
    public void convertDynamicsToPDBSequence(File topology, File[] trajectoryFiles, File dir) {
        throw new UnsupportedOperationException("Conversion of dynamics from PQR to PDB not supported");
    }

}
