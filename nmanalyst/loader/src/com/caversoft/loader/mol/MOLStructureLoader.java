package com.caversoft.loader.mol;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.AbstractStructureLoader;
import com.caversoft.loader.exception.AtomNumberFormatException;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * MOL file format loader.
 *
 * @author Lukáš Ďurovský <author24@nmanalyst.invalid>
 * @author Filip Volner <author12@nmanalyst.invalid>
 * @author $Id: MOLStructureLoader.java 166 2013-04-26 08:25:10Z xsustr $
 */
public class MOLStructureLoader extends AbstractStructureLoader {

    private ArrayList<Vector3f> atomPositions;
    private Structure structure;
    private int atomSerialNumber;
    private String atomName;
    private Residue residue;
    private Chain chain;
    private ArrayList<Residue> residues;

    public Structure readStructure(List<String> lines, File sourceFile) throws AtomNumberFormatException {
        resetValues(sourceFile);

        residue = new Residue();

        residue.setId(1);
        residue.setSequenceNumber(1);
        residue.setSequenceIdef("1");
        residue.setIdentifier("TIP3");
        residue.setChain(chain);
        residues.add(residue);
        chain.addResidue(residue); 
        atomSerialNumber = 0;
        //residue = new Residue();

        int lineInFile = 0;
        int numberOfAtoms;
        int numberOfBonds;

        for (int l = 0; l < lines.size(); l++) {
            String molLine = lines.get(l);
            lineInFile++;

            if (lineInFile == 1) {
                //classification = molLine.trim();
            }

            if (lineInFile == 4) {
                molLine = molLine.trim();
                String[] tempCounts = molLine.split("\\s+");
                numberOfAtoms = Integer.parseInt(tempCounts[0]);
                numberOfBonds = Integer.parseInt(tempCounts[1]);

                for (int i = 0; i < numberOfAtoms; i++, l++) {
                    molLine = lines.get(l + 1);
                    lineInFile++;
                    parseAtomLine(molLine);
                }

                for (int j = 0; j < numberOfBonds; j++, l++) {
                    molLine = lines.get(l + 1);
                    lineInFile++;
                    //parseBondLine(molLine);
                }
            }

            if (Thread.interrupted()) {
                return null;
            }
        }

        structure.addSnapshot(atomPositions);
        
        return structure;
    }

    @Override
    protected List<Structure> loadStructureImpl(final File sourceFile) throws StructureLoaderException {
        List<Structure> structures = new ArrayList<>();
        resetValues(sourceFile);

        try {
            BufferedReader br = new BufferedReader(new FileReader(sourceFile));
            String molLine;
            List<String> lines = new ArrayList<>();
            while ((molLine = br.readLine()) != null) {
                lines.add(molLine);
            }
            structure = readStructure(lines, sourceFile);
        } catch (IOException ioe) {
            throw new StructureLoaderException(ioe.getMessage());
        } catch (AtomNumberFormatException anfe) {
            //System.out.println("U" + anfe.getMessage());
            throw new StructureLoaderException(anfe.getMessage());
        }

        System.out.println("\t\tFINISH Method ---> parseTopologyFile(final File)");
        structures.add(structure);
        return structures;
    }

    private void resetValues(File sourceFile) {
        structure = new Structure();
        structure.setSources(Arrays.asList(sourceFile));
        structure.setPDBId(FileUtilities.getFileNameZip(sourceFile.getName()));
        structure.setName(structure.getPDBId());

        chain = new Chain();
        chain.setIdentifier("A");
        structure.addChain(chain);
        residues = new ArrayList<>();
        // temporary container for atom positions in currently loaded snapshot is reset
        atomPositions = new ArrayList<>();

        /*List<File> files = new ArrayList<>();
         files.add(sourceFile);
         // new structure is created
         structure = new Structure();
         structure.setName(sourceFile.getName());
         structure.setSource(files);
         // temporary container for atom positions in currently loaded snapshot is reset
         atomPositions = new ArrayList<>();
         // minimum and maximum temperature factor is reset
         * */
    }

    private void parseAtomLine(String molLine) throws AtomNumberFormatException {
        System.out.println("\t\t\t parseAtomLine: " + molLine);
        Atom atom = new Atom();
        int newSerialNumber = this.getNewSerialNumber();
        atom.setSerialNumber(newSerialNumber);
        atom.setId(newSerialNumber);
        // atom data is extracted
        atomName = molLine.substring(31, 34);
        atom.setName(atomName.trim());
        //atom element
        String atomElement = atomName.trim().substring(0, 1);
        if (Chemistry.verifyAtomElement(atomElement)) {
            atom.setElement((byte) Chemistry.getAtomType(atomElement).getAtomicNumber());
        }

        Vector3f position = new Vector3f(
                Float.parseFloat(molLine.substring(0, 10).trim()),
                Float.parseFloat(molLine.substring(10, 20).trim()),
                Float.parseFloat(molLine.substring(20, 30).trim()));

        atomPositions.add(position);
        residue.addAtom(atom);
        System.out.println("\t\t\t parseAtomLine: " + newSerialNumber);
    }

    private void parseBondLine(String molLine) throws AtomNumberFormatException {
        int firstAtomId = Integer.parseInt(molLine.substring(0, 3).trim());
        int secondAtomId = Integer.parseInt(molLine.substring(3, 6).trim());
        Atom firstAtom = structure.getAtomBySerialNumber(firstAtomId);
        if (firstAtom != null) {
            Atom secondAtom = structure.getAtomBySerialNumber(secondAtomId);
            if (secondAtom != null) {
                Bond bond = new Bond(firstAtom, secondAtom);
                bond.setPredefined(true);
                firstAtom.addBond(bond);
                secondAtom.addBond(bond);
            } else {
                System.out.println("Error with obtaining atom");
            }
        } else {
            System.out.println("Error with obtaining atom");
        }

    }

    private int getNewSerialNumber() {
        atomSerialNumber++;
        return atomSerialNumber;
    }
    
}
