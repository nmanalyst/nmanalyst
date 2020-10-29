package com.caversoft.loader.pdb;

import com.caversoft.loader.FormatException;
import com.caversoft.log.Log;
import com.caversoft.structure.Remark;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.secondary.SecondaryStructureElement;
import com.caversoft.structure.secondary.SecondaryStructureElementType;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import com.caversoft.structure.symmetry.Symmetry;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * PDB file reader.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class PDBReader implements AutoCloseable {

    private static Log log = new Log(PDBReader.class);

    /**
     * Input.
     */
    protected BufferedReader in;
    /**
     * Variables for PDB loader internal statistics.
     */
    // counter of not loaded ATOM/HETATM lines
    protected int notLoadedAtoms;
    // number of loaded snapshots (number of loaded files in case of PDB)
    protected int loadedSnapshots;
    /**
     * Variables for file parsing purposes.
     */
    // structure pdb code
    private String code;
    // structure classification
    private String classification;
    // structure model ID
    private int modelId;
    // atom serial number (PDB ID)
    protected int serialNumber;
    // atom PDB name
    protected String atomName;
    // PDB chain identifier
    protected String chainIdentifier;
    // last loaded PDB chain identifier for detection of chain change
    protected String lastChainIdentifier;
    // residue identifier
    protected String residueIdentifier = null;
    // residue PDB sequence number
    protected int residueSequenceNumber;
    // residue PDB sequence string
    protected String residueSequenceIdef;
    // last loaded residue PDB sequence number for detection of residue change
    protected int lastResidueSequenceNumber;
    // residue insertion code
    protected char residueInsertionCode;
    // last loaded residue insertion code for detection of residue change
    protected char lastResidueInsertionCode;
    /**
     * Variables for currently loaded structure elements exceeding one PDB line.
     */
    // currently loaded structure
    protected Structure structure;
    // currently loaded molecule
    protected Chain chain;
    // currently loaded residue
    protected Residue residue;
    // temporary container for atom positions of currently loaded frame
    protected ArrayList<Vector3f> atomPositions;
    // set of Secondary Structure Elements
    protected Set<SecondaryStructureElement> secStructElems;
    protected boolean pendingTermination = false;
    /**
     * Unknown atom elements.
     */
    protected List<String> unknownAtomElements = new ArrayList<>();

    public PDBReader(Reader in) {
        if (in instanceof BufferedReader) {
            this.in = (BufferedReader) in;
        } else {
            this.in = new BufferedReader(in);
        }
    }

    /**
     * Reads all PDB structures.
     *
     * @return PDB structures
     *
     * @throws IOException          if reading fails
     * @throws FormatException      if atom serial number cannot be parsed
     * @throws InterruptedException if the operation was canceled
     */
    public List<Structure> readStructures() throws IOException, InterruptedException {
        if (in == null) {
            throw new IllegalStateException("Reader was closed");
        }

        List<Structure> structures = new ArrayList<>();
        secStructElems = new HashSet<>();
        notLoadedAtoms = 0;
        loadedSnapshots = 0;
        code = null;
        classification = null;
        Set<Integer> modelIds = new HashSet<>();

        resetValues();

        String pdbLine;
        while ((pdbLine = in.readLine()) != null) {
            // check for cancellation
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }

            // loading header from PDB file
            if (startsWithIgnoreCase(pdbLine, "HEADER")) {
                if (pdbLine.length() >= 50) {
                    // structure classification
                    classification = pdbLine.substring(10, 50).trim();
                    if (pdbLine.length() >= 66) {
                        // structure pdb ID
                        code = pdbLine.substring(62, 66).trim().toLowerCase();
                    }
                }
            }
            if (startsWithIgnoreCase(pdbLine, "DBREF")) {
                // uniprot database ID is acquired
                if ("UNP".equals(safeSubstring(pdbLine, 26, 31).trim())) {
                    structure.setUniprotId(safeSubstring(pdbLine, 33, 40).trim());
                }
            }
            if (startsWithIgnoreCase(pdbLine, "MODEL")) {
                resetValues();
                if (code != null) {
                    structure.setPDBId(code);
                }
                // structure name is set
                String[] data = pdbLine.split("\\s+");
                if (data.length >= 2) {
                    try {
                        modelId = Integer.parseInt(data[1]);
                        // ensure unique modelID
                        if (modelIds.contains(modelId)) {
                            // generate unique model ID
                            log.warn("The PDB file contains multiple MODELs with same ID. ID: " + modelId);
                            modelId = generateModelId(modelIds);
                        }
                    } catch (NumberFormatException ex) {
                        // generate unique model ID
                        log.warn("Could not parse MODEL ID. A decimal number is required. ID: " + modelId);
                        modelId = generateModelId(modelIds);
                    }
                } else {
                    // generate unique model ID
                    modelId = generateModelId(modelIds);
                }
                structure.setModelId(modelId);
                structure.setName(structure.getPDBId() + "(" + modelId + ")");
                structure.setClassification(classification);
            }
            if (startsWithIgnoreCase(pdbLine, "ENDMDL")) {
                reportUnknownAtomElements();
                // if no atoms loaded throw exception
                if (structure.getAtomCount() == 0) {
                    log.warn("No atoms found in model " + modelId);
                    continue; // TODO???
                }
                // first frame of atom positions is added to the structure
                structure.addSnapshot(atomPositions);
                structures.add(structure);
            }
            // HELIX line are processed
            if (startsWithIgnoreCase(pdbLine, "HELIX")) {
                processHelixLine(pdbLine.trim());
            }
            // SHEET line are processed
            if (startsWithIgnoreCase(pdbLine, "SHEET")) {
                processSheetLine(pdbLine.trim());
            }
            // loading atom records from PDB file
            if ((startsWithIgnoreCase(pdbLine, "ATOM") || startsWithIgnoreCase(pdbLine, "HETATM"))) {
                try {
                    processAtomLine(pdbLine);
                } catch (NumberFormatException ex) {
                    throw new FormatException("Unexpected number format when parsing: " + pdbLine, ex);
                }
            }
            // end of currently loaded chain
            if (startsWithIgnoreCase(pdbLine, "TER")) {
                pendingTermination = true;
            }
            // bonds are loaded, if present in the PDB file
            if (startsWithIgnoreCase(pdbLine, "CONECT")) {
                processConectLine(pdbLine.trim());
            }
            // remarks are loaded, if present in the PDB file
            if (startsWithIgnoreCase(pdbLine, "REMARK")) {
                parseRemarkLine(pdbLine.trim());
            }
        }

        loadedSnapshots++;

        // if only one structure was present in the file
        if (structures.isEmpty()) {
            reportUnknownAtomElements();
            // structure code is set; if no code loaded, it is generated from the source file name
            if (code != null) {
                structure.setPDBId(code);
            }
            // structure classification is set; if no classification loadded, classification is set as unknown
            if (classification == null) {
                structure.setClassification("UNKNOWN");
            } else {
                structure.setClassification(classification);
            }

            // return empty list if no atoms loaded
            if (structure.getAtomCount() == 0) {
                log.warn("No atoms found");
                return Collections.emptyList();
            }

            // first frame of atom positions is added to the structure
            structure.addSnapshot(atomPositions);

            // TODO move to StructureController in version 3.0
            for (Residue r : structure.getResidues()) {
                // preferred alternate location of completely loaded residue is computed
                r.processAlternateLocations();
                if (!r.getRemovedAlternateLocations().isEmpty()) {
                    log.info(structure.getPDBId()
                            + ": removed atoms with alternate locations " + r.getRemovedAlternateLocations().toString()
                            + " in residue " + r.getSequenceNumber() + " " + r.getIdentifier());
                }
            }

            // process symmetries, if present in REMARKs
            parseSymmetries(structure);

            // structure is added to list of structures obtained from current file
            structures.add(structure);
        }

        return structures;
    }

    private int generateModelId(Set<Integer> modelIds) {
        int id = modelIds.size() + 1;
        while (modelIds.contains(id)) {
            id++;
        }
        modelIds.add(id);
        return id;
    }

    /**
     * Resets variables before loading another structure.
     */
    private void resetValues() {
        lastChainIdentifier = "";
        lastResidueSequenceNumber = Integer.MIN_VALUE;
        lastResidueInsertionCode = ' ';
        // new structure is created
        structure = new Structure();
        // temporary container for atom positions in currently loaded frame is reset
        atomPositions = new ArrayList<>();
    }

    private void reportUnknownAtomElements() {
        int report = 5;
        List<String> atoms = unknownAtomElements.stream()
                .limit(report)
                .collect(Collectors.toList());

        for (String atom : atoms) {
            log.info("Uknown atom element. Extracting atom element from atom name " + atom);
        }

        int more = unknownAtomElements.size() - report;
        if (more > 0) {
            log.info("There were more (" + more + ") uknown atom elements");
        }

        unknownAtomElements.clear();
    }

    /**
     * Parses one PDB atom line and processes the extracted data.
     *
     * @param pdbLine
     *
     * @throws FormatException if atom serial number cannot be parsed
     */
    protected void processAtomLine(String pdbLine) throws FormatException {
        // atom element
        String atomElement = "0";
        // new atom with current residue id is created
        Atom atom = new Atom();
        // atom's hetero (ATOM/HETATM) flag is determined
        if (startsWithIgnoreCase(pdbLine, "HETATM")) {
            atom.setHetero(true);
        }
        // atom serial number is extracted, can be decimal or 36-imal
        try {
            // trying decimal number first
            serialNumber = Integer.valueOf(safeSubstring(pdbLine, 6, 11).trim());
        } catch (NumberFormatException nfe) {
            try {
                // if decimal number extraction fails, 36-imal is tried
                serialNumber = Integer.parseInt(safeSubstring(pdbLine, 6, 11).trim(), 36);
            } catch (NumberFormatException nfe36) {
                throw new FormatException("Unknown atom number format: " + safeSubstring(pdbLine, 6, 11).trim());
            }
        }
        atom.setSerialNumber(serialNumber);
        // atom data is extracted
        atomName = safeSubstring(pdbLine, 12, 16);
        atom.setName(atomName.trim());
        if (safeSubstring(pdbLine, 16, 17).charAt(0) == ' ') {
            atom.setAlternateLocation((char) 0);
        } else {
            atom.setAlternateLocation(safeSubstring(pdbLine, 16, 17).charAt(0));
        }
        chainIdentifier = safeSubstring(pdbLine, 21, 22);
        try {
            residueSequenceNumber = Integer.valueOf(safeSubstring(pdbLine, 22, 26).trim());
            residueSequenceIdef = Integer.toString(residueSequenceNumber);
        } catch (NumberFormatException ex) {
            residueSequenceIdef = safeSubstring(pdbLine, 22, 26).trim();
            residueSequenceNumber++;
        }

        residueInsertionCode = safeSubstring(pdbLine, 26, 27).charAt(0);

        Vector3f position = new Vector3f(
                Float.parseFloat(safeSubstring(pdbLine, 30, 38).trim()),
                Float.parseFloat(safeSubstring(pdbLine, 38, 46).trim()),
                Float.parseFloat(safeSubstring(pdbLine, 46, 54).trim()));

        // random jitter in data in case two atom would end up at the same location
        /*while(atomPositions.contains(position)){
         float rX = (float)Math.random() / 1000.f;
         float rY = (float)Math.random() / 1000.f;
         float rZ = (float)Math.random() / 1000.f;
         position.set(position.x + rX, position.y + rY, position.z + rZ);
         }*/
        atomPositions.add(position);

        if (pdbLine.length() >= 60) {
            // atom occupancy is recorded
            if (!"".equals(pdbLine.substring(54, 60).trim())) {
                atom.setOccupancy(Float.parseFloat(pdbLine.substring(54, 60).trim()));
            } else {
                atom.setOccupancy(1.0f);
            }
            if (pdbLine.length() >= 66) {
                float bFactor = Float.parseFloat(pdbLine.substring(60, 66).trim());
                atom.setTemperatureFactor(bFactor);
                if (pdbLine.length() >= 76) {
                    atom.setSegmentID(pdbLine.substring(72, 76));
                    if (pdbLine.length() >= 78) {
                        atomElement = pdbLine.substring(76, 78).trim();
                        if (pdbLine.length() >= 80) {
                            atom.setCharge(pdbLine.substring(78, 80));
                        }
                    }
                }
            }
        }

        // check if chain identifier not empty, if so estimate the current chain 
        // according to the sequence number
        if (chainIdentifier.trim().isEmpty()) {
            chainIdentifier = estimateChainIdentifier(residueSequenceNumber);
            if (chainIdentifier.trim().isEmpty()) {
                chainIdentifier = "A";
            }
        }

        // enforce chain ID forward continuum // should be more complex
        /*if(structure.chainExists(chainIdentifier) && !chainIdentifier.equals(lastChainIdentifier)){
         chainIdentifier = lastChainIdentifier;
         }*/
        // check if chain (molecule) identifier has changed from the last one or residue sequence number is lower than the previous one
        // or there is pending TER record - according to the documentation all the HETATM records after TER still belongs to the previous chain 
        if ((!chainIdentifier.equals(lastChainIdentifier)) || (residueSequenceNumber < lastResidueSequenceNumber) || (pendingTermination /*&& !atom.isHetero()*/)) {

            // enforce new unique chain ID in case of TER // should be done in cycle
            /*if(pendingTermination)
             {
             chainIdentifier = Chemistry.getChainType(chainCounter + 1).getIdentifier();
             }*/
            if (structure.chainExists(chainIdentifier)) {
                chain = structure.getChain(chainIdentifier);
            } else {
                chain = new Chain();
                // TODO fix this since it ignores the loaded Chain ID
                chain.setIdentifier(chainIdentifier);
                // chain is added to the structure
                structure.addChain(chain);
            }
            pendingTermination = false;
            /*}*/
        }

        // check, if residue sequence number has changed
        if ((residueSequenceNumber != lastResidueSequenceNumber) || (residueInsertionCode != lastResidueInsertionCode)) {
            // try to find existing residue first, TODO protonation software produces such PDBs, which?
            residue = chain.getResidue(residueSequenceIdef);
            if (residue == null) {
                // new residue is created and sequence number and insertion code is assigned
                residue = new Residue();
                residue.setSequenceNumber(residueSequenceNumber);
                residue.setSequenceIdef(residueSequenceIdef);
                residue.setInsertionCode(residueInsertionCode);
                residueIdentifier = safeSubstring(pdbLine, 17, 20).trim();
                residue.setIdentifier(residueIdentifier);
                // residue is added to structure
                chain.addResidue(residue);
            }
        }

        boolean valid = true;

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
            unknownAtomElements.add(atomName.trim());
            // if position 13 of atomName is a character
            if (atomName.charAt(0) != ' ') {
                // atom element identifier composed of positions 13 and 14 is verified (and consequently set)
                boolean hydrogen = atomName.charAt(0) == 'H';
                if (Chemistry.verifyAtomElement(atomName.substring(0, 2))) {
                    atom.setElement((byte) Chemistry.getAtomType(atomName.substring(0, 2)).getAtomicNumber());
                } else if (!hydrogen && Chemistry.verifyAtomElement(atomName.substring(1, 2))) {
                    // or element identifier composed of position 14 is verified (and consequently set)
                    atom.setElement((byte) Chemistry.getAtomType(atomName.substring(1, 2)).getAtomicNumber());
                } else if (Chemistry.verifyAtomElement(atomName.substring(0, 1))) {
                    // or element identifier composed of position 13 is verified (and consequently set)
                    atom.setElement((byte) Chemistry.getAtomType(atomName.substring(0, 1)).getAtomicNumber());
                } else {
                    valid = false;
                    log.error("Atom " + serialNumber + " " + atomName.trim() + " has unknown element type and will not be added to structure");
                    notLoadedAtoms++;
                }
            } else {
                // else element name composed of atomName at position 14 is verified (and consequently set)
                if (Chemistry.verifyAtomElement(atomName.substring(1, 2))) {
                    atom.setElement((byte) Chemistry.getAtomType(atomName.substring(1, 2)).getAtomicNumber());
                } else if (Chemistry.verifyAtomElement(atomName.substring(2, 3))) {
                    // or element identifier composed of position 14 and 15 is verified (and consequently set)
                    atom.setElement((byte) Chemistry.getAtomType(atomName.substring(2, 3)).getAtomicNumber());
                } else if (Chemistry.verifyAtomElement(atomName.substring(3, 4))) {
                    // or rigth WRONG justified one letter element idetifier is found
                    atom.setElement((byte) Chemistry.getAtomType(atomName.substring(3, 4)).getAtomicNumber());
                } else {
                    valid = false;
                    log.error("Atom " + serialNumber + " " + atomName.trim() + " has unknown element type and will not be added to structure");
                    notLoadedAtoms++;
                }
            }
        }

        if (valid) {
            // atom alpha carbon flag is set
            if (atom.getElement() == Chemistry.getAtomType("C").getAtomicNumber()) {
                atom.setAlphaCarbon(atom.getName().contains("CA"));
            }
            // atom is added to current residue
            residue.addAtom(atom);
        }

        // records of last loaded structure elements are updated
        lastResidueSequenceNumber = residueSequenceNumber;
        lastResidueInsertionCode = residueInsertionCode;
        lastChainIdentifier = chainIdentifier;
    }

    /**
     * Estimates a new chain identifier. Mainly in cases where there is no chain identifier provided in the PDB file
     * (e.g., 70S_RF2).
     *
     * @param resSeqNumber
     *
     * @return
     */
    protected String estimateChainIdentifier(int resSeqNumber) {
        String identifier;

        if (resSeqNumber < lastResidueSequenceNumber) {
            identifier = StructureHelper.generateChainIdentifier(structure.getChains());
        } else {
            identifier = lastChainIdentifier;
        }

        return identifier;
    }

    /**
     * Parses one CONECT line in the PDB file and processes the extracted data.
     *
     * @param pdbLine
     *
     * @throws NumberFormatException if atom serial number cannot be parsed.
     */
    private void processConectLine(String pdbLine) {
        // first atom on the line
        int firstAtomSerialNumber;
        try {
            firstAtomSerialNumber = Integer.valueOf(safeSubstring(pdbLine, 6, 11).trim());
        } catch (NumberFormatException nfe) {
            try {
                firstAtomSerialNumber = Integer.valueOf(safeSubstring(pdbLine, 6, 11).trim(), 36);
            } catch (NumberFormatException nfe36) {
                throw new NumberFormatException(safeSubstring(pdbLine, 6, 11).trim());
            }
        }

        Atom firstAtom = structure.getAtomBySerialNumber(firstAtomSerialNumber);
        if (firstAtom == null) {
            return;
        }

        // all remaing atoms on the line, connected to the first atom
        for (int i = 11; i < pdbLine.length(); i += 5) {
            int secondAtomSerialNumber;
            // atom serial number is extracted, can be decimal or 36-imal
            try {
                secondAtomSerialNumber = Integer.valueOf(safeSubstring(pdbLine, i, i + 5).trim());
            } catch (NumberFormatException nfe) {
                try {
                    secondAtomSerialNumber = Integer.valueOf(safeSubstring(pdbLine, i, i + 5).trim(), 36);
                } catch (NumberFormatException nfe36) {
                    throw new NumberFormatException(safeSubstring(pdbLine, i, i + 5).trim());
                }
            }

            Atom secondAtom = structure.getAtomBySerialNumber(secondAtomSerialNumber);
            if (secondAtom == null) {
                return;
            }

            // dont add bonds between two different chains
            // fixes problem with HETATMs in 1P7B
            if (!firstAtom.getChain().equals(secondAtom.getChain())) {
                return;
            }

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
     * Parses HELIX line in PDB File.
     *
     * @param pdbLine
     */
    private void processHelixLine(String pdbLine) {
        try {
            int startIndex = Integer.parseInt(safeSubstring(pdbLine, 21, 25).trim());
            int endIndex = Integer.parseInt(safeSubstring(pdbLine, 33, 37).trim());
            SecondaryStructureElement sselem = new SecondaryStructureElement(startIndex, endIndex);
            sselem.setType(SecondaryStructureElementType.ALPHA_HELIX);
            sselem.setTypeFamily(SecondaryStructureTypeFamily.HELIX);
            this.secStructElems.add(sselem);
        } catch (NumberFormatException nfe) {
            log.error(nfe);
        }
    }

    /**
     * Parses SHEET line in PDB File.
     *
     * @param pdbLine
     */
    private void processSheetLine(String pdbLine) {
        try {
            int startIndex = Integer.parseInt(safeSubstring(pdbLine, 22, 26).trim());
            int endIndex = Integer.parseInt(safeSubstring(pdbLine, 33, 37).trim());
            SecondaryStructureElement sselem = new SecondaryStructureElement(startIndex, endIndex);
            sselem.setType(SecondaryStructureElementType.BETA_STRAND);
            this.secStructElems.add(new SecondaryStructureElement(startIndex, endIndex));
        } catch (NumberFormatException nfe) {
            log.error(nfe);
        }
    }

    /**
     * Parse REMARK line in the PDB file.
     *
     * @param pdbLine
     */
    protected void parseRemarkLine(String pdbLine) {
        try {
            if (pdbLine.length() < 10) {
                return;
            }

            int remarkId = Integer.parseInt(safeSubstring(pdbLine, 7, 10).trim());
            String text = safeSubstring(pdbLine, 10);
            Remark remark = new Remark(remarkId, text);
            structure.addRemark(remark);
        } catch (NumberFormatException nfe) {
            log.warn("Bad remark number format.");
        }
    }

    private void parseSymmetries(Structure structure) {
        List<Remark> symRemarks = structure.getRemark(350);
        if (symRemarks == null || symRemarks.isEmpty()) {
            return;
        }

        int startIndex = 0;
        for (int i = 0; i < symRemarks.size(); i++) {
            //if (symRemarks.get(i).getText().contains("SMTRY1")) {
            if (symRemarks.get(i).getText().contains("BIOMT1")) {
                startIndex = i;
                break;
            }
        }

        List<Symmetry> symmetries = new ArrayList<>();

        int id = 1;
        for (int i = startIndex; i < symRemarks.size(); i += 3) {

            //if(!symRemarks.get(i).getText().contains("SMTRY")) {
            if (!symRemarks.get(i).getText().contains("BIOMT")) {
                break;
            }

            Vector4f v1 = parseSymmetryRemark(symRemarks.get(i).getText());
            Vector4f v2 = parseSymmetryRemark(symRemarks.get(i + 1).getText());
            Vector4f v3 = parseSymmetryRemark(symRemarks.get(i + 2).getText());

            Matrix4f m = new Matrix4f(
                    v1.x, v1.y, v1.z, v1.w,
                    v2.x, v2.y, v2.z, v2.w,
                    v3.x, v3.y, v3.z, v3.w,
                    0f, 0f, 0f, 0f);

            symmetries.add(new Symmetry(Integer.toString(id), m));
            id++;
        }

        structure.setSymmetries(symmetries);
    }

    private Vector4f parseSymmetryRemark(String row) {
        return new Vector4f(
                Float.parseFloat(safeSubstring(row, 13, 23).trim()),
                Float.parseFloat(safeSubstring(row, 23, 33).trim()),
                Float.parseFloat(safeSubstring(row, 33, 43).trim()),
                Float.parseFloat(safeSubstring(row, 43).trim()));
    }

    public static String safeSubstring(String str, int beginIndex) {
        if (str.length() <= beginIndex) {
            return "";
        }
        return str.substring(beginIndex);
    }

    public static String safeSubstring(String str, int beginIndex, int endIndex) {
        if (str.length() <= beginIndex) {
            return "";
        }
        endIndex = Math.min(endIndex, str.length());
        return str.substring(beginIndex, endIndex);
    }

    public static boolean startsWithIgnoreCase(String str, String prefix) {
        return str.toUpperCase().startsWith(prefix);
    }

    @Override
    public void close() throws IOException {
        if (in != null) {
            in.close();
            in = null;
        }
    }

}
