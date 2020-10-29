package com.caversoft.loader.pdb;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.AbstractStructureLoader;
import com.caversoft.loader.exception.AtomElementException;
import com.caversoft.loader.exception.AtomNumberFormatException;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.structure.Structure;
import com.caversoft.structure.algorithm.HydrogenComputation;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.exception.StructureInconsistenceException;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.secondary.SecondaryStructureElement;
import com.caversoft.structure.secondary.SecondaryStructureElementType;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.vecmath.Vector3f;

/**
 * PDB file format loader. <<singleton>>
 */
public class PDBStructureLoader3DM extends AbstractStructureLoader {

    // variables for PDB loader internal statistics
    // counter of not loaded ATOM/HETATM lines
    private int notLoadedAtoms;
    // number of loaded frames (number of loaded files in case of PDB)
    private int loadedFrames;
    // variables for file parsing purposes
    // structure pdb code
    private String code;
    // structure classification
    private String classification;
    // structure model id
    private String modelId;
    // atom PDB id
    private int pdbId;
    // atom PDB name
    private String atomName;
    // PDB chain identifier
    private String chainIdentifier;
    // last loaded PDB chain identifier for detection of chain change
    private String lastChainIdentifier;
    // residue identifier
    private String residueIdentifier = null;
    // residue PDB sequence number
    private int residueSequenceNumber;
    // residue PDB sequence string
    private String residueSequenceIdef;
    private String lastResidueSequenceIdef = "";
    // last loaded residue PDB sequence number for detection of residue change
    private int lastResidueSequenceNumber;
    // residue insertion code
    private char residueInsertionCode;
    // last loaded residue insertion code for detection of residue change
    private char lastResidueInsertionCode;
    // minimal and maximal values of temperature factor throughout the whole structure
    private float minTemperatureFactor, maxTemperatureFactor;
    // variables for currently loaded struture elements exceeding one PDB line
    // currently loaded structure
    private Structure structure;
    // currently loaded chain
    private Chain chain;
    // currently loaded residue
    private Residue residue;
    // temporary container for atom positions of currently loaded frame
    private ArrayList<Vector3f> atomPositions;
    // set of Secondary Structure Elements
    private Set<SecondaryStructureElement> secStructElems;

    public List<Structure> loadStructureFromString(String pdbCode, String data, File sourceFile) throws StructureLoaderException {
        List<Structure> structures = new ArrayList<>();
        secStructElems = new HashSet<>();
        notLoadedAtoms = 0;
        loadedFrames = 0;
        code = null;
        classification = null;

        resetValues(sourceFile);
        // if more files are given, structure is loaded from the first file
        try {
            BufferedReader br = new BufferedReader(new StringReader(data));
            String pdbLine;
            while ((pdbLine = br.readLine()) != null) {
                // loading header from PDB file
                if (pdbLine.startsWith("HEADER")) {
                    if (pdbLine.length() >= 50) {
                        // structure classification
                        classification = pdbLine.substring(10, 50).trim();
                        if (pdbLine.length() >= 66) {
                            // structure code
                            code = pdbLine.substring(62, 66).trim();
                        }
                    }
                }
                if (pdbLine.startsWith("MODEL")) {
                    resetValues(sourceFile);

                    if (code == null) {
                        structure.setPDBId(pdbCode);
                    } else {
                        structure.setPDBId(code);
                    }
                    // structure name is set
                    modelId = pdbLine.substring(10, 14).trim();
                    structure.setModelId(Integer.parseInt(modelId));
                    structure.setName(structure.getPDBId() + "(" + modelId + ")");
                    structure.setClassification(classification);
                }
                if (pdbLine.startsWith("ENDMDL")) {
                    // if no atoms loaded throw exception
                    if (structure.getAtomCount() == 0) {
                        throw new StructureLoaderException();
                    }
                    // first frame of atom positions is added to the structure
                    structure.addSnapshot(atomPositions);
                    structure.setMinTemperatureFactor(minTemperatureFactor);
                    structure.setMaxTemperatureFactor(maxTemperatureFactor);
                    structures.add(structure);
                }
                // HELIX line are processed
                if (pdbLine.startsWith("HELIX")) {
                    processHelixLine(pdbLine.trim());
                }
                // SHEET line are processed
                if (pdbLine.startsWith("SHEET")) {
                    processSheetLine(pdbLine.trim());
                }
                // loading atom records from PDB file
                if ((pdbLine.startsWith("ATOM") || pdbLine.startsWith("HETATM"))) {
                    processAtomLine(pdbLine);
                }
                // end of currently loaded chain
                if (pdbLine.startsWith("TER")) {
                    lastChainIdentifier = "0";
                }
                // bonds are loaded, if present in the PDB file
                if (pdbLine.startsWith("CONECT")) {
                    processConectLine(pdbLine.trim());
                }
            }
        } catch (IOException ioe) {
            throw new StructureLoaderException(ioe.getMessage());
        } catch (AtomNumberFormatException anfe) {
            System.out.println("Unknown atom number format: " + anfe.getMessage());
            throw new StructureLoaderException(anfe.getMessage());
        }

        loadedFrames++;

        // if only one structure was present in the file
        if (structures.isEmpty()) {
            // structure code is set; if no code loaded, it is generated from the source file name
            if (code == null) {
                structure.setPDBId(pdbCode);
            } else {
                structure.setPDBId(code);
            }
            // structure name is set according to the code
            structure.setName(structure.getPDBId());
            // structure classification is set; if no classification loadded, classification is set as unknown
            if (classification == null) {
                structure.setClassification("UNKNOWN");
            } else {
                structure.setClassification(classification);
            }
            // if no atoms loaded throw exception
            if (structure.getAtomCount() == 0) {
                throw new StructureLoaderException();
            }
            // first frame of atom positions is added to the structure
            structure.addSnapshot(atomPositions);
            structure.setMinTemperatureFactor(minTemperatureFactor);
            structure.setMaxTemperatureFactor(maxTemperatureFactor);
            for (Residue res : structure.getResidues()) {
                // preferred alternate location of completely loaded residue is computed
                res.processAlternateLocations();
//                if (!res.getRemovedAlternateLocations().isEmpty()) {
//                    consoleController.fireConsoleLineOutputEvent(structure.getName() +
//                            ": removed atoms with alternate locations " + res.getRemovedAlternateLocations().toString()
//                            + " in residue " + res.getSequenceNumber() + " " + res.getIdentifier());
//                }
            }

            // missing C-terminus oxygen is added
            HydrogenComputation hc = new HydrogenComputation();
            hc.addOxygensToCTerms(structure);

            // structure is added to list of structures obtained from current file
            structures.add(structure);
        }
        return structures;
    }

    //@Override
    //public Structure loadDynamicsImpl(File topologyFile, File[] trajectoryFiles, int snapshotLimit) {
    //}

    //@Override
    //protected void parseTrajectoryFile(final File sourceFile, final Structure structure, final int snapshotLimit) {
    //}

    //@Override
    //public int countSnapshots(Structure structure, File[] sourceFiles) throws StructureLoaderException, StructureInconsistenceException {
    //    return sourceFiles.length;
    //}

    //@Override
    //protected void parseTrajectoryFile(final File sourceFile, final Structure structure, final int snapshotLimit, File targetDirectory) {
    //}

    @Override
    protected List<Structure> loadStructureImpl(File sourceFile) throws StructureLoaderException {
        String pdbCode = FileUtilities.getFileNameZip(sourceFile.getName());

        StringBuilder sb = new StringBuilder();
        try {
            BufferedReader br = new BufferedReader(new FileReader(sourceFile));
            String pdbLine;
            while ((pdbLine = br.readLine()) != null) {
                sb.append(pdbLine).append("\n");
            }
        } catch (IOException ex) {
            throw new StructureLoaderException("Structure loading failed", ex);
        }

        // file is loaded
        return loadStructureFromString(pdbCode, sb.toString(), sourceFile);
    }

    /**
     * Resets variables before loading another structure.
     *
     * @param structureSource new structure source
     */
    private void resetValues(File structureSource) {
        lastChainIdentifier = "";
        lastResidueSequenceNumber = Integer.MIN_VALUE;
        lastResidueInsertionCode = ' ';
        // new structure is created
        structure = new Structure();
        structure.setSources(Arrays.asList(structureSource));
        // temporary container for atom positions in currently loaded frame is reset
        atomPositions = new ArrayList<>();
        // minimum and maximum temperature factor is reset
        minTemperatureFactor = Float.MAX_VALUE;
        maxTemperatureFactor = Float.MIN_VALUE;
    }

    /**
     * Parses one PDB atom line and processes the extracted data.
     *
     * @param pdbLine
     * @throws AtomNumberFormatException
     */
    private void processAtomLine(String pdbLine) throws AtomNumberFormatException {
        // atom element
        String atomElement = "0";
        // new atom with current residue id is created
        Atom atom = new Atom();
        // atom's hetero (ATOM/HETATM) flag is determined
        if (pdbLine.startsWith("HETATM")) {
            atom.setHetero(true);
        }
        // atom serial number is extracted, can be decimal or 36-imal
        try {
            // trying decimal number first
            pdbId = Integer.valueOf(pdbLine.substring(6, 11).trim());
        } catch (NumberFormatException nfe) {
            try {
                // if decimal number extraction fails, 36-imal is tried
                pdbId = Integer.parseInt(pdbLine.substring(6, 11).trim(), 36);
            } catch (NumberFormatException nfe36) {
                throw new AtomNumberFormatException(pdbLine.substring(6, 11).trim());
            }
        }
        atom.setSerialNumber(pdbId);
        // atom data is extracted
        atomName = pdbLine.substring(12, 16);
        atom.setName(atomName.trim());
        if (pdbLine.substring(16, 17).charAt(0) == ' ') {
            atom.setAlternateLocation((char) 0);
        } else {
            atom.setAlternateLocation(pdbLine.substring(16, 17).charAt(0));
        }
        chainIdentifier = pdbLine.substring(21, 22);
        residueSequenceIdef = pdbLine.substring(22, 26).trim();
        if (!residueSequenceIdef.equals(lastResidueSequenceIdef)) {
            lastResidueSequenceIdef = residueSequenceIdef;
            residueSequenceNumber++;
        }
        residueInsertionCode = pdbLine.substring(26, 27).charAt(0);

        Vector3f position = new Vector3f(
                Float.parseFloat(pdbLine.substring(30, 38).trim()),
                Float.parseFloat(pdbLine.substring(38, 46).trim()),
                Float.parseFloat(pdbLine.substring(46, 54).trim()));

        atomPositions.add(position);

        if (pdbLine.length() > 54) {
            // atom occupancy is recorded
            if (!"".equals(pdbLine.substring(54, 60).trim())) {
                atom.setOccupancy(Float.parseFloat(pdbLine.substring(54, 60).trim()));
            } else {
                atom.setOccupancy(1.0f);
            }
            if (pdbLine.length() > 60) {
                float currentTemperatureFactor = Float.parseFloat(pdbLine.substring(60, 66).trim());
                atom.setTemperatureFactor(currentTemperatureFactor);
                // update the minimal and maximal value of the temperature factor inside the loaded structure
                if (currentTemperatureFactor < minTemperatureFactor) {
                    minTemperatureFactor = currentTemperatureFactor;
                } else if (currentTemperatureFactor >= maxTemperatureFactor) {
                    maxTemperatureFactor = currentTemperatureFactor;
                }
                if (pdbLine.length() > 75) {
                    atom.setSegmentID(pdbLine.substring(72, 76));
                    if (pdbLine.length() > 76) {
                        atomElement = pdbLine.substring(76, 78).trim();
                        if (pdbLine.length() == 80) {
                            atom.setCharge(pdbLine.substring(78, 80));
                        }
                    }
                }
            }
        }

        // check if chain identifier has changed from the last one or residue sequence number is lower than the previous one
        if ((!chainIdentifier.equals(lastChainIdentifier)) || (residueSequenceNumber < lastResidueSequenceNumber)) {
            // if chain already exists, it is set as currently loaded chain
            if (structure.chainExists(chainIdentifier)) {
                chain = structure.getChain(chainIdentifier);
            } else {
                // new chain is created
                chain = new Chain();
                chain.setIdentifier(chainIdentifier);
                // chain is added to the structure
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
            residueIdentifier = pdbLine.substring(17, 20).trim();
            residue.setIdentifier(residueIdentifier);
            // residue is added to structure
            chain.addResidue(residue);
        }

        // atom data verification
        try {
            // atom element identifier verification if element name present in PDB file
            if (!atomElement.equals("0")) {
                // if atom element consists of two characters, the second one is converted to lower case
                if (atomElement.length() == 2) {
                    atomElement = String.valueOf(atomElement.charAt(0)) + atomElement.toLowerCase().charAt(1);
                }
                if (Chemistry.verifyAtomElement(atomElement)) {
                    atom.setElement((byte) Chemistry.getAtomType(atomElement).getAtomicNumber());
                }
            }
            // atom element verification, if element name wrong or not present in PDB file
            if (atom.getElement() == 0) {
//                System.out.println("Warning: " + atomName.trim() + ": Could not verify element name or element name not present!");
//                System.out.print("Trying to extract element name from atom name...");
                // if position 13 of atomName is a character...
                if (atomName.charAt(0) != ' ') {
                    // ...atom element identifier composed of positions 13 and 14 is verified (and consequently set)
                    if (Chemistry.verifyAtomElement(atomName.substring(0, 2))) {
                        atom.setElement((byte) Chemistry.getAtomType(atomName.substring(0, 2)).getAtomicNumber());
//                        System.out.println(" Success.");
                    } else if (Chemistry.verifyAtomElement(atomName.substring(1, 2))) {
                        // ...or element identifier composed of position 14 is verified (and consequently set)
                        atom.setElement((byte) Chemistry.getAtomType(atomName.substring(1, 2)).getAtomicNumber());
//                        System.out.println(" Success.");
                    } else if (Chemistry.verifyAtomElement(atomName.substring(0, 1))) {
                        // ...or element identifier composed of position 13 is verified (and consequently set)
                        atom.setElement((byte) Chemistry.getAtomType(atomName.substring(0, 1)).getAtomicNumber());
//                        System.out.println(" Success.");
                    } else {
                        // ...or UnknownAtomElementException is thrown.
//                        System.out.println(" Failed.");
                        notLoadedAtoms++;
                        throw new AtomElementException("Error: Atom " + pdbId + " " + atomName.trim() + " has unknown element type and will not be added to structure!");
                    }
                } else {
                    // else element name composed of atomName at position 14 is verified (and consequently set)
                    if (Chemistry.verifyAtomElement(atomName.substring(1, 2))) {
                        atom.setElement((byte) Chemistry.getAtomType(atomName.substring(1, 2)).getAtomicNumber());
//                        System.out.println(" Success.");
                    } else if (Chemistry.verifyAtomElement(atomName.substring(2, 3))) {
                        // ...or element identifier composed of position 14 and 15 is verified (and consequently set)
                        atom.setElement((byte) Chemistry.getAtomType(atomName.substring(2, 3)).getAtomicNumber());
                        //System.out.println(" Success.");
                    } else {
                        // ...or UnknownAtomElementException is thrown.
                        System.out.println(" Failed.");
                        notLoadedAtoms++;
                        throw new AtomElementException("Error: Atom " + pdbId + " " + atomName.trim() + " has unknown element type and will not be added to structure!");
                    }
                }
            }
            // atom CAlpha flag is set
            if (atom.getElement() == Chemistry.getAtomType("C").getAtomicNumber()) {
                atom.setAlphaCarbon(atom.getName().contains("CA"));
            }

            // atom is added to current residue
            residue.addAtom(atom);
        } catch (AtomElementException aee) {
            System.out.println(aee.getMessage());
        }

        // records of last loaded structure elements are updated
        lastResidueSequenceNumber = residueSequenceNumber;
        lastResidueInsertionCode = residueInsertionCode;
        lastChainIdentifier = chainIdentifier;
    }

    /**
     * Parses one CONECT line in the PDB file and processes the extracted data.
     *
     * @param pdbLine
     */
    private void processConectLine(String pdbLine) throws AtomNumberFormatException {
        // first atom on the line
        int firstAtomSerialNumber;
        try {
            firstAtomSerialNumber = Integer.valueOf(pdbLine.substring(6, 11).trim());
        } catch (NumberFormatException nfe) {
            try {
                firstAtomSerialNumber = Integer.valueOf(pdbLine.substring(6, 11).trim(), 36);
            } catch (NumberFormatException nfe36) {
                throw new AtomNumberFormatException(pdbLine.substring(6, 11).trim());
            }
        }

        Atom firstAtom = structure.getAtomBySerialNumber(firstAtomSerialNumber);

        // all remaing atoms on the line, connected to the first atom
        for (int i = 11; i < pdbLine.length(); i += 5) {
            int secondAtomSerialNumber;
            // atom serial number is extracted, can be decimal or 36-imal
            try {
                secondAtomSerialNumber = Integer.valueOf(pdbLine.substring(i, i + 5).trim());
            } catch (NumberFormatException nfe) {
                try {
                    secondAtomSerialNumber = Integer.valueOf(pdbLine.substring(i, i + 5).trim(), 36);
                } catch (NumberFormatException nfe36) {
                    throw new AtomNumberFormatException(pdbLine.substring(i, i + 5).trim());
                }
            }

            Atom secondAtom = structure.getAtomBySerialNumber(secondAtomSerialNumber);

            // if bond doesn't already exist
            if (!firstAtom.hasBondTo(secondAtom)) {
                // and is not ruled out by alternate location
                if (firstAtom.getAlternateLocation() == firstAtom.getResidue().getPreferredAlternateLocation() && secondAtom.getAlternateLocation() == secondAtom.getResidue().getPreferredAlternateLocation()) {
                    Bond bond = new Bond(firstAtom, secondAtom);
                    bond.setPredefined(true);
                    // it is added
                    firstAtom.addBond(bond);
                    if (firstAtom.getChain() != secondAtom.getChain()) {
                        secondAtom.addBond(bond);
                    }
                }
            }
        }
    }

    /**
     * Processes HELIX line in PDB File
     *
     * @param pdbLine
     */
    private void processHelixLine(String pdbLine) {
        try {
            int startIndex = Integer.parseInt(pdbLine.substring(21, 25).trim());
            int endIndex = Integer.parseInt(pdbLine.substring(33, 37).trim());
            SecondaryStructureElement sselem = new SecondaryStructureElement(startIndex, endIndex);
            sselem.setType(SecondaryStructureElementType.ALPHA_HELIX);
            sselem.setTypeFamily(SecondaryStructureTypeFamily.HELIX);
            this.secStructElems.add(sselem);
        } catch (NumberFormatException nfe) {
            System.out.println("*TEST ONLY* Bad number format.");
        }
    }

    /**
     * Processes HELIX line in PDB File
     *
     * @param pdbLine
     */
    private void processSheetLine(String pdbLine) {
        try {
            int startIndex = Integer.parseInt(pdbLine.substring(22, 26).trim());
            int endIndex = Integer.parseInt(pdbLine.substring(33, 37).trim());
            SecondaryStructureElement sselem = new SecondaryStructureElement(startIndex, endIndex);
            sselem.setType(SecondaryStructureElementType.BETA_STRAND);
            this.secStructElems.add(new SecondaryStructureElement(startIndex, endIndex));
        } catch (NumberFormatException nfe) {
            System.out.println("*TEST ONLY* Bad number format.");
        }
    }

    //@Override
    public void loadStructureFrame(File sourceFile, Structure structure) throws StructureLoaderException, StructureInconsistenceException {
        // container for atom positions in a frame representet by given file is initialized
        atomPositions = new ArrayList<>();
        try {
            BufferedReader br = new BufferedReader(new FileReader(sourceFile));
            String pdbLine;
            while ((pdbLine = br.readLine()) != null) {
                // loading header from PDB file
                if (pdbLine.startsWith("HEADER")) {
                    // structure name is compared to loaded name; if they don't match, exception is thrown
                    if (!pdbLine.substring(62, 66).trim().toLowerCase().equals(structure.getPDBId())) {
                        throw new StructureInconsistenceException();
                    }
                } else if ((pdbLine.startsWith("ATOM") || pdbLine.startsWith("HETATM"))) {
                    atomPositions.add(new Vector3f(
                            Float.parseFloat(pdbLine.substring(30, 38).trim()),
                            Float.parseFloat(pdbLine.substring(38, 46).trim()),
                            Float.parseFloat(pdbLine.substring(46, 54).trim())));
                }
            }
        } catch (IOException ioe) {
            throw new StructureLoaderException(ioe.getMessage());
        }
        // if atom count in the frame differs from the structure's atom count StructureInconsistenceException is thrown
        if (structure.getAtomCount() != atomPositions.size()) {
            throw new StructureInconsistenceException();
        }
        structure.addSnapshot(atomPositions);
    }
    
    /**
     * Determines whether the PDB file is from 3DM.
     * @param file
     * @return 
     */
    public static boolean is3DMFormat(File file) {
        // contains following kind of row
        // REMARK  0 THIS IS THE MODEL OF <structure> WITH 3D NUMBERING
         String line;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("REMARK") && line.contains("3D NUMBERING")) {
                    return true;
                }
            }

            return false;
        } catch (FileNotFoundException ex) {
            Logger.getLogger("caver").log(Level.SEVERE, null, ex);
            return false;
        } catch (IOException ex) {
            Logger.getLogger("caver").log(Level.SEVERE, null, ex);
            return false;
        }
    }
    
}
