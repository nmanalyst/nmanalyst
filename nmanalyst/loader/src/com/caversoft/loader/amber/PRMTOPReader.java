package com.caversoft.loader.amber;

import com.caversoft.loader.FormatException;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.exception.StructureInconsistenceException;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads Amber PARM7/PRMTOP file format.
 * @see http://ambermd.org/formats.html
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurcik</a>
 */
public class PRMTOPReader implements AutoCloseable {

    public static final int OFFSET_20a4 = 4;
    public static final int OFFSET_10I8 = 8;
    /**
     * Input.
     */
    private BufferedReader in;
    /**
     * Loaded structure.
     */
    private Structure structure;
    private int totalNumAtoms = 0;
    private int totalNumResidues = 0;
    private int totalNumBondsHyd = 0;
    private int totalNumBonds = 0;
    /**
     * Number of extra points in the topology file
     */
    private int numExtraPoints = 0;
    /**
     * Temporary container for structure elements.
     */
    private Map<Integer, Atom> atoms;
    private List<Residue> residues;
    private List<Chain> chains;
    private int totalLoadedRes = 0;
    /**
     * Extra point indices that were skipped during the structure loading.
     */
    private List<Integer> extraPointIndices;

    public PRMTOPReader(Reader in) {
        if (in instanceof BufferedReader) {
            this.in = (BufferedReader) in;
        } else {
            this.in = new BufferedReader(in);
        }
    }

    public StructureResult readStructure() throws FormatException, IOException {
        if (in == null) {
            throw new IllegalStateException("Reader was closed");
        }

        resetValues();

        Chain chain = new Chain();
        chain.setIdentifier("A");
        structure.addChain(chain);

        chain.setStructure(structure);

        chains.add(chain);

        String actualLine;

        int numOfLines = 0;
        // iterates through all unnecessary lines
        while ((actualLine = in.readLine()) != null && !actualLine.toLowerCase().startsWith("%flag pointers")) {
            numOfLines++;
        }
        if (numOfLines == 0) {
            throw new FormatException("Bad format, no data");
        }

        // parse lines with important values such as number of atoms, number of residues...
        parsePointers(in);
        
        // parse other lines
        while ((actualLine = in.readLine()) != null) {
            if (actualLine.toLowerCase().startsWith("%flag atom_name")) {
                parseAtoms(in);
            } else if (actualLine.toLowerCase().startsWith("%flag residue_label")) {
                parseResidues(in);
            } else if (actualLine.toLowerCase().startsWith("%flag residue_pointer")) {
                parseResiduePointers(in);
            } else if (actualLine.toLowerCase().startsWith("%flag bonds_inc_hydrogen")) {
                parseBonds(in, totalNumBondsHyd);
            } else if (actualLine.toLowerCase().startsWith("%flag bonds_without_hydrogen")) {
                parseBonds(in, totalNumBonds);
            }
        }

        // Jan Byška - the residues are already stored using tempStoreResidue method
        /*for (Residue residue : residues) {
            chain.addResidue(residue);
        }*/
        
        return new StructureResult(structure, extraPointIndices);
    }

    @Override
    public void close() throws IOException {
        if (in != null) {
            in.close();
            in = null;
        }
    }

    private void resetValues() {
        structure = new Structure();
        atoms = new HashMap<>();
        residues = new ArrayList<>();
        chains = new ArrayList<>();
        extraPointIndices = new ArrayList<>();
    }

    private void parsePointers(BufferedReader in) throws FormatException, IOException {
        String actualLine = in.readLine();
        if (actualLine == null || !actualLine.trim().equalsIgnoreCase("%format(10i8)")) {
            throw new FormatException("Bad format");
        }

        actualLine = in.readLine();
        String num = actualLine.substring(0, 8).trim();
        totalNumAtoms = Integer.parseInt(num);
        num = actualLine.substring(16, 24).trim();
        totalNumBondsHyd = Integer.parseInt(num);
        num = actualLine.substring(24, 32).trim();
        totalNumBonds = Integer.parseInt(num);

        actualLine = in.readLine();
        num = actualLine.substring(8, 16).trim();
        totalNumResidues = Integer.parseInt(num);

        // unnecessary line
        in.readLine();

        // last line with NUMEXTRA and/or NCOPY
        actualLine = in.readLine();
        num = actualLine.substring(0, 8).trim();
        numExtraPoints = Integer.parseInt(num);
    }

    private void parseAtoms(BufferedReader in) throws FormatException, IOException {
        String actualLine = in.readLine();
        if (actualLine == null || !actualLine.toLowerCase().startsWith("%format(20a4)")) {
            throw new FormatException("Bad format after %FLAG ATOM_NAME, expected %FORMAT(20a4)");
        }

        //variable 'iterates' determines, how many lines are name of atoms stored on
        int iterates = (totalNumAtoms) / 20;
        if (totalNumAtoms % 20 != 0) {
            iterates++;
        }

        int atomSeqNumCounter = 0;
        int atomSourceIndex = -1; // the index of the atom in the source (will be imediatelly incresed to 0 in the loop)

        for (int i = 0; i < iterates; i++) {
            actualLine = in.readLine();

            for (int j = 0; j < actualLine.length(); j += OFFSET_20a4) {
                atomSourceIndex++; // we need to increase the source file index every time
                String atomLabel = actualLine.substring(j, j + OFFSET_20a4).trim();

                // skipping of the extra points.  
                if (numExtraPoints > 0 && atomLabel.startsWith("EPW")) {
                    // stores the skiped positions
                    extraPointIndices.add(atomSourceIndex);
                    continue;
                }

                atomSeqNumCounter++; // we increase sequence number only if we really store the atom
                tempStoreAtom(atomSourceIndex, atomSeqNumCounter, atomLabel);
            }
        }
    }

    private void parseResidues(BufferedReader in) throws FormatException, IOException {
        String actualLine = in.readLine();
        if (actualLine == null || !actualLine.toLowerCase().startsWith("%format(20a4)")) {
            throw new FormatException("Bad format after %FLAG REDIUE_LABEL, expected %FORMAT(20a4)");
        }

        int residueSeqNumCounter = 0;

        //variable 'iterates' determines, how many lines are name of residues stored on
        int iterates = totalNumResidues / 20;
        if (totalNumResidues % 20 != 0) {
            iterates++;
        }

        for (int i = 0; i < iterates; i++) {
            actualLine = in.readLine();
            for (int j = 0; j < actualLine.length(); j += 4) {
                residueSeqNumCounter++;
                String residueLabel = actualLine.substring(j, j + OFFSET_20a4).trim();
                tempStoreResidue(residueSeqNumCounter, residueLabel);
            }
        }
    }

    private void parseResiduePointers(BufferedReader in) throws FormatException, IOException {
        String actualLine = in.readLine();
        if (actualLine == null || !actualLine.toLowerCase().startsWith("%format(10i8)")) {
            throw new FormatException("Bad format after %FLAG RESIDUE_POINTER, expected %FORMAT(10I8)");
        }

        int residuePointerSeqNumCounter = 0;

        // determine how many lines are residue pointers stored on
        int lines = totalNumResidues / 10;
        if (totalNumResidues % 10 != 0) {
            lines++;
        }

        int residuePointer;
        int residuePointerOld = -1;
        for (int k = 0; k < lines; k++) {
            actualLine = in.readLine();
            for (int i = 0; i < actualLine.length(); i += OFFSET_10I8) {
                residuePointerSeqNumCounter++;
                String pointer = actualLine.substring(i, i + OFFSET_10I8).trim();
                residuePointer = Integer.parseInt(pointer);
                if (residuePointerSeqNumCounter == totalNumResidues) {
                    Residue previousResidue = residues.get(residuePointerSeqNumCounter - 2);
                    //System.out.println("Reziduum sa priradi atomom: " + (residuePointerOld) + " -- " + (residuePointer - 1));
                    for (int j = residuePointerOld; j < residuePointer; j++) {
                        int index = j - 1; // indices in source file strats from 1
                        // checks if the requested index is not one of the skipped atoms
                        if (atoms.containsKey(index)) {
                            previousResidue.addAtom(atoms.get(index)); // if not then assign the atom to the residue
                        }
                    }
                    // add last residue
                    Residue lastResidue = residues.get(totalNumResidues - 1);
                    for (int j = residuePointer; j <= totalNumAtoms; j++) {
                        int index = j - 1; // indices in source file strats from 1
                        // checks if the requested index is not one of the skipped atoms
                        if (atoms.containsKey(index)) {
                            lastResidue.addAtom(atoms.get(index)); // if not then assign the atom to the residue
                        }
                    }
                } else if (residuePointerSeqNumCounter > 1) {
                    Residue previousResidue = residues.get(residuePointerSeqNumCounter - 2);
                    //System.out.println("Reziduum sa priradi atomom: " + (residuePointerOld) + " -- " + (residuePointer - 1));
                    for (int j = residuePointerOld; j < residuePointer; j++) {
                        int index = j - 1; // indices in source file strats from 1
                        // checks if the requested index is not one of the skipped atoms
                        if (atoms.containsKey(index)) {
                            previousResidue.addAtom(atoms.get(index)); // if not then assign the atom to the residue
                        }
                    }
                }
                residuePointerOld = residuePointer;
            }
        }
    }

    /**
     * Method parses all lines where bond values are stored on
     *
     * @param in BufferedReader of input file
     * @param numOfBonds total number of bonds to be parsed
     * @throws IOException
     * @throws StructureInconsistenceException
     */
    private void parseBonds(BufferedReader in, int numOfBonds) throws FormatException, IOException {
        String actualLine = in.readLine();
        if (actualLine == null || !actualLine.toLowerCase().startsWith("%format(10i8)")) {
            throw new FormatException("Bad format after %FLAG BONDS_INCLUDING_HYDRODEN, expected %FORMAT(10I8)");
        }

        int numOfValues = numOfBonds * 3;
        int bondValSeqNumCounter = 0;
        int iterates = numOfValues / 10;
        if (numOfValues % 10 != 0) {
            iterates++;
        }

        int firstAtomSeqNum = -1;
        int secondAtomSeqNum;

        for (int k = 0; k < iterates; k++) {
            actualLine = in.readLine();
            for (int i = 0; i < actualLine.length(); i += OFFSET_10I8) {
                bondValSeqNumCounter++;
                switch (bondValSeqNumCounter % 3) {
                    case 1:
                        firstAtomSeqNum = Integer.parseInt(actualLine.substring(i, i + OFFSET_10I8).trim());
                        firstAtomSeqNum = Math.abs(firstAtomSeqNum);
                        firstAtomSeqNum = (firstAtomSeqNum / 3) + 1;
                        break;
                    case 2:
                        secondAtomSeqNum = Integer.parseInt(actualLine.substring(i, i + OFFSET_10I8).trim());
                        secondAtomSeqNum = Math.abs(secondAtomSeqNum);
                        secondAtomSeqNum = (secondAtomSeqNum / 3) + 1;

                        //Atom firstAtom = atoms.get(firstAtomSeqNum - 1);
                        Atom firstAtom = atoms.get(firstAtomSeqNum - 1);
                        //Atom secondAtom = atoms.get(secondAtomSeqNum - 1);
                        Atom secondAtom = atoms.get(secondAtomSeqNum - 1);
                        //Bond bond = new Bond(firstAtom, secondAtom);
                        //chains.get(0).addBond(bond);
                        break;
                    default:
                        break;
                }
            }
        }
    }

    /**
     * Method creates new residue and stores to main chain.
     *
     * @param sequenceNumber sequence number of residue
     * @param identifier name of residue
     */
    private void tempStoreResidue(int sequenceNumber, String identifier) {
        Residue residue = new Residue();
        residue.setIdentifier(identifier);
        residue.setSequenceNumber(sequenceNumber);
        residue.setSequenceIdef(Integer.toString(sequenceNumber));
        residue.setId(totalLoadedRes);
        residue.setChain(chains.get(0));
        chains.get(0).addResidue(residue);
        residues.add(residue);
        totalLoadedRes++;
        //System.out.println("|" + residueLabel + "|" + residueSequenceNumber);
    }

    /**
     *
     * @return the new created atom.
     */
    private void tempStoreAtom(int sourceFileIndex, int atomSerialNumber, String atomName) throws FormatException {
        String atomElement = null;

        for (String elemIdef : Chemistry.getElementIdentifiers()) {
            if (atomName.startsWith(elemIdef)) {
                atomElement = elemIdef;
            }
        }
        if (atomElement == null) {
            throw new FormatException("Unknown atom element of atom " + atomName);
        }

        //System.out.println("-----> IMP: vypis AtomElementu: " + atomElement);
        Atom atom = new Atom();
        atom.setSerialNumber(atomSerialNumber);
        //ID is set automatically
        atom.setName(atomName);
        atom.setElement((byte) Chemistry.getAtomType(atomElement).getAtomicNumber());
        // atom CAlpha flag is set
        if (atom.getElement() == Chemistry.getAtomType("C").getAtomicNumber()) {
            if (atom.getName().contains("CA")) {
                atom.setAlphaCarbon(true);
            }
        }
        chains.get(0).addAtom(atom);
        //totalLoadedAtoms++;
        atoms.put(sourceFileIndex, atom);
        //System.out.println("|" + atomName + "|" + atom.getSerialNumber() + "|");
    }
    
    public static class StructureResult {
        
        private Structure structure;
        private List<Integer> extraPointIndices;

        private StructureResult(Structure structure, List<Integer> extraPointIndices) {
            this.structure = structure;
            this.extraPointIndices = new ArrayList<>(extraPointIndices);
        }

        public Structure getStructure() {
            return structure;
        }

        public List<Integer> getExtraPointIndices() {
            return extraPointIndices;
        }
        
    }

}
