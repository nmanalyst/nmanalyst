package com.caversoft.loader.mol2;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.AbstractStructureLoader;
import com.caversoft.loader.exception.AtomNumberFormatException;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.structure.Structure;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;
import org.openide.util.Exceptions;

/**
 * MOL2 file format loader.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class MOL2StructureLoader extends AbstractStructureLoader {

    private ArrayList<Vector3f> atomPositions;
    private Structure structure;
    private int atomSerialNumber;
    private String atomName;
    private Residue residue;
    private Chain chain;
    private ArrayList<Residue> residues;

    @Override
    protected List<Structure> loadStructureImpl(final File sourceFile) throws StructureLoaderException {
        List<Structure> structures = new ArrayList<>();
        resetValues(sourceFile);
        atomSerialNumber = 0;

        Map<String, List<String>> sections = new HashMap<>();

        try {
            BufferedReader br = new BufferedReader(new FileReader(sourceFile));
            String molLine;

            // split the file into sections            
            List<String> section = null;
            while ((molLine = br.readLine()) != null) {
                molLine = molLine.trim();

                if (molLine.startsWith("#")) { // comments
                    continue;
                } else if (molLine.startsWith("@<TRIPOS>")) { // beginnings of all sections
                    section = new ArrayList<>();
                    sections.put(molLine, section);
                } else {
                    if (section != null) {
                        section.add(molLine);
                    }
                }
            }
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }

        // process sections
        String currentKey = "@<TRIPOS>SUBSTRUCTURE";
        if (!sections.containsKey(currentKey)) {
            return structures;
        }

        Map<String, Residue> substructures = new HashMap<>();
        for(String line : sections.get(currentKey)) {
            Residue residue = parseSubstructureLine(line);
            substructures.put(residue.getIdentifier(), residue);
            
            residue.setChain(chain);
            residues.add(residue);
            chain.addResidue(residue);            
        }

        currentKey = "@<TRIPOS>ATOM";
        if (!sections.containsKey(currentKey)) {
            return structures;
        }
        
        for(String line : sections.get(currentKey)) {
             parseAtomLine(line, substructures);
        }
        
        currentKey = "@<TRIPOS>BOND";
        if (!sections.containsKey(currentKey)) {
            return structures;
        }
        
        for(String line : sections.get(currentKey)) {
            parseBondLine(line);
        }
        
        structure.addSnapshot(atomPositions);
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
    }

    /**
     * Parses lines in the "<TRIPOS>ATOM" section
     * @param molLine
     * @throws AtomNumberFormatException
     */
    private void parseAtomLine(String molLine, Map<String, Residue> substructures) {
        //Format: atom_id atom_name x y z atom_type [subst_id [subst_name [charge [status_bit]]]]
        //atom_id (integer) = the ID number of the atom at the time the file was created. This is provided for reference only and is not used when the .mol2 file is read into SYBYL.
        //atom_name (string) = the name of the atom.
        //x (real) = the x coordinate of the atom.
        //y (real) = the y coordinate of the atom.
        //z (real) = the z coordinate of the atom.
        //atom_type (string) = the SYBYL atom type for the atom.
        //subst_id (integer) = the ID number of the substructure containing the atom.
        //subst_name (string) = the name of the substructure containing the atom.
        //charge (real) = the charge associated with the atom.
        //status_bit (string) = the internal SYBYL status bits associated with the atom. These should never be set by the user. Valid status bits are DSPMOD, TYPECOL, CAP, BACKBONE, DICT, ESSENTIAL, WATER and DIRECT.

        String[] splitted = molLine.split("\\s+");
        String substId = splitted[6];
        String substName = splitted[7];
        
        Atom atom = new Atom();        
        int newSerialNumber = this.getNewSerialNumber();
        atom.setSerialNumber(Integer.parseInt(splitted[0]));
        atom.setId(newSerialNumber);
        atom.setResidue(substructures.get(substName));
        // atom data is extracted
        atomName = splitted[1];
        atom.setName(atomName.trim());
        //atom element
        String atomElement = splitted[5];
        atom.setElement((byte) Mol2AtomTypes.getType(atomElement).getAtomicNumber());
        
        atom.setCharge(splitted[8]);

        Vector3f position = new Vector3f(
                Float.parseFloat(splitted[2]),
                Float.parseFloat(splitted[3]),
                Float.parseFloat(splitted[4]));

        substructures.get(substName).addAtom(atom);
        atomPositions.add(position);
        
        //residue.addAtom(atom);
        //System.out.println("\t\t\t parseAtomLine: " + newSerialNumber);
    }

    /**
     * Parses lines in the "<TRIPOS>BOND" section
     * @param molLine
     * @throws AtomNumberFormatException
     */
    private void parseBondLine(String molLine) {
        //Format: bond_id origin_atom_id target_atom_id bond_type [status_bits]
        //bond_id (integer) = the ID number of the bond at the time the file was created. This is provided for reference only and is not used when the .mol2 file is read into SYBYL.
        //origin_atom_id (integer) = the ID number of the atom at one end of the bond.
        //target_atom_id (integer) = the ID number of the atom at the other end of the bond.
        //bond_type (string) = the SYBYL bond type (see below).
        //status_bits (string) = the internal SYBYL status bits associated with the bond. These should never be set by the user. Valid status bit values are TYPECOL, GROUP, CAP, BACKBONE, DICT and INTERRES.

        //Bond Types:
        //1 = single
        //2 = double
        //3 = triple
        //am = amide
        //ar = aromatic
        //du = dummy
        //un = unknown (cannot be determined from the parameter tables)
        //nc = not connected

        String[] splitted = molLine.split("\\s+");
        int bondId = Integer.parseInt(splitted[0]);
        int firstAtomId = Integer.parseInt(splitted[1]);
        int secondAtomId = Integer.parseInt(splitted[2]);
        String bondType = splitted[3];
        Atom firstAtom = structure.getAtomBySerialNumber(firstAtomId);
        if (firstAtom != null) {
            Atom secondAtom = structure.getAtomBySerialNumber(secondAtomId);
            if (secondAtom != null) {
                Bond bond = new Bond(firstAtom, secondAtom);
                bond.setPredefined(true);
                firstAtom.addBond(bond);
                secondAtom.addBond(bond);

                switch (bondType) {
                    case "1":
                        bond.setArity((byte) 1);
                        break;
                    case "2":
                        bond.setArity((byte) 2);
                        break;
                    case "3":
                        bond.setArity((byte) 3);
                        break;
                }

                // bond.setType(bondType); // TODO: implement???
            } else {
                System.out.println("Error with obtaining atom");
            }
        } else {
            System.out.println("Error with obtaining atom");
        }

    }

    /**
     * Parses lines in the "<TRIPOS>SUBSTRUCTURE" section
     * @param line
     * @return 
     */
    private Residue parseSubstructureLine(String line) {
        //Format: subst_id subst_name root_atom [subst_type [dict_type [chain [sub_type [inter_bonds [status [comment]]]]]]]
        //subst_id (integer) = the ID number of the substructure. This is provided for reference only and is not used by the MOL2 command when reading the file.
        //subst_name (string) = the name of the substructure.
        //root_atom (integer) = the ID number of the substructure's root atom.
        //subst_type - string) = the substructure type: temp, perm, residue, group or domain.
        //dict_type (integer) = the type of dictionary associated with the substructure.
        //chain (string) = the chain to which the substructure belongs (
        //sub_type (string) = the subtype of the chain.
        //inter_bonds (integer) = the number of inter substructure bonds.
        //status (string) = the internal SYBYL status bits. These should never be set by the user. Valid status bit values are LEAF, ROOT, TYPECOL, DICT, BACKWARD and BLOCK.
        //comment (remaining strings on data line) = the comment for the substructure.
        
        String[] splitted = line.split("\\s+");
        
        residue = new Residue();
        residue.setSequenceNumber(Integer.parseInt(splitted[0]));
        residue.setSequenceIdef(splitted[0]);
        //residue.setId(1);
        residue.setIdentifier(splitted[1]);
        
        return residue;
    }
    
    private int getNewSerialNumber() {
        atomSerialNumber++;
        return atomSerialNumber;
    }
    
}
