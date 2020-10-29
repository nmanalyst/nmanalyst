package com.caversoft.loader.pqr;

import com.caversoft.loader.exception.AtomElementException;
import com.caversoft.loader.pdb.PDBReader;
import com.caversoft.log.Log;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import javax.vecmath.Vector3f;

/**
 * PQR file reader.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class PQRReader extends PDBReader {
    
    private static Log log = new Log(PQRReader.class);
    
    public PQRReader(Reader in) {
        super(in);
    }
    
    /**
     * Parses one PQR atom line and processes the extracted data.
     *
     * @param pdbLine
     * 
     * @throws NumberFormatException if atom serial number cannot be parsed.
     */
    @Override
    protected void processAtomLine(String pdbLine) throws NumberFormatException {
        // atom element
        String atomElement = "0";
        // new atom with current residue id is created
        Atom atom = new Atom();
        // atom's hetero (ATOM/HETATM) flag is determined
        if (pdbLine.startsWith("HETATM")) {
            atom.setHetero(true);
        }

        String[] data = pdbLine.split("\\s+");
        // atom serial number is extracted, can be decimal or 36-imal
        try {
            // trying decimal number first
            serialNumber = Integer.valueOf(data[1]);
        } catch (NumberFormatException nfe) {
            try {
                // if decimal number extraction fails, 36-imal is tried
                serialNumber = Integer.parseInt(data[1], 36);
            } catch (NumberFormatException nfe36) {
                throw new NumberFormatException("Unknown atom number format: " + data[1]);
            }
        }
        atom.setSerialNumber(serialNumber);
        // atom data is extracted
        atomName = data[2];
        atom.setName(atomName.trim());

        int chainshift = 0;
        if (data.length > 11 || isNumeric(data[data.length - 1])) {
            chainIdentifier = data[4];
        } else {
            chainIdentifier = "A";
            chainshift = 1;
        }
        try {
            residueSequenceNumber = Integer.valueOf(data[5 - chainshift]);
            residueSequenceIdef = Integer.toString(residueSequenceNumber);
        } catch (NumberFormatException ex) {
            residueSequenceIdef = data[3 - chainshift].trim();
            residueSequenceNumber++;
        }
        //residueInsertionCode = pdbLine.substring(26, 27).charAt(0);

        Vector3f position = new Vector3f(
                Float.parseFloat(data[6 - chainshift].replace(",", ".")),
                Float.parseFloat(data[7 - chainshift].replace(",", ".")),
                Float.parseFloat(data[8 - chainshift].replace(",", ".")));

        atomPositions.add(position);

        // check if chain (molecule) identifier has changed from the last one or residue sequence number is lower than the previous one
        if ((!chainIdentifier.equals(lastChainIdentifier)) || (residueSequenceNumber < lastResidueSequenceNumber)) {
            // if molecule already exists, it is set as currently loaded molecule
            if (structure.chainExists(chainIdentifier)) {
                chain = structure.getChain(chainIdentifier);
            } else {
                // new molecule is created
                chain = new Chain();
                chain.setIdentifier(chainIdentifier);
                // molecule is added to the structure
                structure.addChain(chain);
            }
        }

        // check, if residue sequence number has changed
        if ((residueSequenceNumber != lastResidueSequenceNumber) || (residueInsertionCode != lastResidueInsertionCode)) {
            // new residue is created and sequence number and insertion code is assigned
            residue = new Residue();
            residue.setSequenceNumber(residueSequenceNumber);
            residue.setSequenceIdef(residueSequenceIdef);
            residue.setInsertionCode(residueInsertionCode);
            residueIdentifier = data[3];
            residue.setIdentifier(residueIdentifier);
            // residue is added to structure
            chain.addResidue(residue);
        }

        // atom data verification
        try {
            // atom element identifier verification if element name present in PDB file
//            if (!atomElement.equals("0")) {
//                // if atom element consists of two characters, the second one is converted to lower case
//                if (atomElement.length() == 2) {
//                    atomElement = String.valueOf(atomElement.charAt(0)) + atomElement.toLowerCase().charAt(1);
//                }
//                if (Chemistry.verifyAtomElement(atomElement)) {
//                    atom.setElement((byte) Chemistry.getAtomType(atomElement).getAtomicNumber());
//                }
//            }
            // atom element verification, if element name wrong or not present in PDB file
            if (atom.getElement() == 0) {
                // if position 13 of atomName is a character...
                // ...atom element identifier composed of positions 13 and 14 is verified (and consequently set)
                if (Chemistry.verifyAtomElement(atomName)) {
                    atom.setElement((byte) Chemistry.getAtomType(atomName).getAtomicNumber());
                } else if (Chemistry.verifyAtomElement(atomName.substring(0, 2))) {
                    // ...or element identifier composed of position 13 is verified (and consequently set)
                    atom.setElement((byte) Chemistry.getAtomType(atomName.substring(0, 2)).getAtomicNumber());
                } else if (Chemistry.verifyAtomElement(atomName.substring(0, 1))) {
                    // ...or element identifier composed of position 13 is verified (and consequently set)
                    atom.setElement((byte) Chemistry.getAtomType(atomName.substring(0, 1)).getAtomicNumber());
                } else {
                    // ...or UnknownAtomElementException is thrown.
                    notLoadedAtoms++;
                    throw new AtomElementException("Error: Atom " + serialNumber + " " + atomName.trim() + " has unknown element type and will not be added to structure!");
                }
            }
            // atom CAlpha flag is set
            if (atom.getElement() == Chemistry.getAtomType("C").getAtomicNumber()) {
                atom.setAlphaCarbon(atom.getName().contains("CA"));
            }

            // atom is added to current residue
            residue.addAtom(atom);

            float charge = Float.parseFloat(data[9 - chainshift].trim().replace(",", "."));
            atom.setPartialCharge(charge);

            //float customRadius = Float.parseFloat(data[10].trim());
            //atom.setCustomRadius(customRadius);
        } catch (AtomElementException aee) {
            log.error(aee.getMessage());
        }
        // records of last loaded structure elements are updated
        lastResidueSequenceNumber = residueSequenceNumber;
        lastResidueInsertionCode = residueInsertionCode;
        lastChainIdentifier = chainIdentifier;
    }
    
    private boolean isNumeric(String str) {
        return str.matches("-?\\d+(\\.\\d+)?");  //match a number with optional '-' and decimal.
    }
    
    /**
     * Determines whether a PDB file is in PQR format.
     *
     * @param file
     * @return
     */
    public static boolean isPQRFileFormat(File file) {
        // the difference is in column no. 64 - it is not a dot
        //PDB: ATOM      1  N   ILE A  15      11.749  81.774  51.160  1.00 13.80           N
        //PQR: ATOM      1  N   ILE    15      11.749  81.774  51.160 -0.3200 2.0000
        //PQR: ATOM      1  N   GLU     3     -22.348 -18.959   6.491  0.0017   1.550       N
        String line;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("ATOM") || line.startsWith("HETATM")) {
                    if ((line.length() > 63) && (line.charAt(63) != '.')) {
                        return true;
                    }
                }
            }

            return false;
        } catch (IOException ex) {
            log.error("Failed to check PQR file format for file " + file, ex);
            return false;
        }
    }
    
}
