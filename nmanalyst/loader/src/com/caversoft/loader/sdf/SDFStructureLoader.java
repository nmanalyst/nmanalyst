package com.caversoft.loader.sdf;

import com.caversoft.loader.AbstractStructureLoader;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.loader.mol.MOLStructureLoader;
import com.caversoft.structure.Structure;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.openide.util.Exceptions;

/**
 * SDF file format loader. In fact multiple MOL's in one SDF separated by $$$$
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class SDFStructureLoader extends AbstractStructureLoader {

    @Override
    protected List<Structure> loadStructureImpl(final File sourceFile) throws StructureLoaderException {
        List<Structure> structures = new ArrayList<>();
        
        List<List<String>> rawData = new ArrayList<>();

        try (BufferedReader br = new BufferedReader(new FileReader(sourceFile))) {
            List<String> structRawData = new ArrayList<>();
            rawData.add(structRawData);

            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().equals("$$$$")) {
                    structRawData = new ArrayList<>();
                    rawData.add(structRawData);
                    continue;
                }

                structRawData.add(line);
            }

        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }

        MOLStructureLoader molLoader = new MOLStructureLoader();
        if (!rawData.isEmpty()) {
            for (List<String> structRawData : rawData) {
                if (structRawData.size() < 2) {
                    continue;
                }

                try {
                    Structure struct = molLoader.readStructure(structRawData, sourceFile);

                    if (struct != null) {
                        structures.add(struct);
                    }
                } catch (Exception ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }

        System.out.println("\t\tFINISH Method ---> parseTopologyFile(final File)");
        
        return structures;
    }
    
}
