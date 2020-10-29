package com.caversoft.loader.fasta;

import com.caversoft.loader.AbstractStructureFileExporter;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;
import org.openide.util.Exceptions;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class FASTAStructureExporter extends AbstractStructureFileExporter {

    public FASTAStructureExporter() {
        super("FASTA", new FASTAStructureFileFilter());
    }

    @Override
    public void exportStructure(Structure structure, File outputFile) throws StructureExportException {

        try (BufferedWriter w = new BufferedWriter(new FileWriter(outputFile))) {
            for (Chain ch : structure.getChains()) {
                // top row
                w.write(String.format(">%s:%s|PDBID|CHAIN|SEQUENCE\n", structure.toString(), ch.toString()));

                List<Residue> residues = ch.getResidues();

                int counter = 1;
                for (int i = 0; i < residues.size(); i++) {
                    Residue resid = residues.get(i);
                    if (resid.getType() == null || !resid.isAminoAcid()) {
                        continue;
                    }
                    
                    w.write(resid.getType().getShortcut());

                    if (counter % 80 == 0) {
                        w.write("\n");
                    }

                    counter++;
                }
                
                 w.write("\n");
            }

        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    @Override
    public void exportStructure(Structure structure, int snapId, File outputFile) throws StructureExportException {
        exportStructure(structure, outputFile);
    }
}
