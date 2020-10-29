package com.caversoft.loader.charmm;

import com.caversoft.loader.FormatException;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/**
 * http://www.ks.uiuc.edu/Training/Tutorials/namd/namd-tutorial-unix-html/node23.html
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class PSFReader implements AutoCloseable {
    
    /**
     * Input.
     */
    private BufferedReader in;
    /**
     * Loaded structure.
     */
    private Structure structure;
    private int totalNumAtoms = 0;
    private int totalNumBonds = 0;
    /**
     * Format of PSF file.
     */
    private int versionPSF = 0;
    
    public PSFReader(Reader in) {
        if (in instanceof BufferedReader) {
            this.in = (BufferedReader) in;
        } else {
            this.in = new BufferedReader(in);
        }
    }
    
    public Structure readStructure() throws FormatException, IOException {
        if (in == null) {
            throw new IllegalStateException("Reader was closed");
        }
        
        resetValues();
        
        try {
            String line = null;

            while (!(line = in.readLine()).endsWith("!NATOM")) {
                if (line == null) {
                    throw new FormatException("bad data format in input file");
                }
            }

            if (!line.substring(10, 15).equals("NATOM")) {
                versionPSF = 1;
                totalNumAtoms = Integer.parseInt(line.substring(0, 11).trim());
            } else {
                totalNumAtoms = Integer.parseInt(line.substring(0, 9).trim());
            }
            parseAtoms(in);

            in.readLine();
            line = in.readLine();
            if (versionPSF == 1) {
                totalNumBonds = Integer.parseInt(line.substring(0, 11).trim());
            } else {
                totalNumBonds = Integer.parseInt(line.substring(0, 9).trim());
            }
            parseBonds(in);

            //structure.addSnapshot(atomPositions);
            
            return structure;
        } catch (NullPointerException | NumberFormatException ex) {
            throw new FormatException("Failed to parse Topology", ex);
        }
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
    }

    private Chain newChain(String identifier) {
        Chain chain = new Chain();
        chain.setIdentifier(identifier /*StructureHelper.generateChainIdentifier(structure.getChains())*/);
        
        structure.addChain(chain);
        
        return chain;
    }
    
    private void parseAtoms(BufferedReader reader) throws IOException {
        // chains by segment IDs
        Map<String, Chain> chains = new HashMap<>();
        // residues by segmentID:sequenceNumber
        Map<String, Residue> residues = new HashMap<>();
        
        for (int i = 0; i < totalNumAtoms; i++) {
            String line = reader.readLine().trim();

            // new - not tested code
            String[] data = line.split("\\s+");
            String atomIdStr = data[0];
            String segmentId = data[1];
            String residueSeqNumStr = data[2];
            String residueName = data[3];
            String atomName = data[4];
            String atomElementStr = data[4].substring(0, 1);
            
            int atomID = Integer.parseInt(atomIdStr);
            int residueSeqNum = Integer.parseInt(residueSeqNumStr);
            String residueSeqIdef = String.format("%s:%s", segmentId, residueSeqNumStr);

            Atom atom = new Atom();
            atom.setName(atomName);
            atom.setSerialNumber(atomID);

            atom.setElement((byte) Chemistry.getAtomType(atomElementStr).getAtomicNumber());

            // atom alpha carbon flag is set
            if (atom.getElement() == Chemistry.getAtomType("C").getAtomicNumber()) {
                atom.setAlphaCarbon(atom.getName().contains("CA"));
            }

            // get or create chain
            Chain ch = chains.get(segmentId);
            if (ch == null) {
                ch = newChain(segmentId);
                chains.put(segmentId, ch);
            }

            // get or create residue
            Residue r = residues.get(residueSeqIdef);
            if (r == null) {
                r = new Residue();
                r.setIdentifier(residueName);
                r.setSequenceNumber(residueSeqNum);
                r.setSequenceIdef(residueSeqIdef);
                ch.addResidue(r);
                residues.put(residueSeqIdef, r);
            }

            r.addAtom(atom);
        }
    }

    private void parseBonds(BufferedReader reader) throws IOException {
        /*
         int numOfIterates = totalNumBonds / 4;

         String actualLine = null;
         int firstAtomId = 0;
         int secondAtomId = 0;

         for (int i = 1; i < numOfIterates; i++) {
         actualLine = reader.readLine();
         for(int j = 0; j < 4; j++) {
         firstAtomId = Integer.parseInt(actualLine.substring(1 + (j * 16), 8 + (j * 16)).trim());
         secondAtomId = Integer.parseInt(actualLine.substring(9 + (j * 16), 16 + (j * 16)).trim());
         Atom firstAtom = structure.getAtom(firstAtomId);
         Atom secondAtom = structure.getAtom(secondAtomId);
         Bond newBond = new Bond(firstAtom, secondAtom);
         firstAtom.addBond(newBond);
         secondAtom.addBond(newBond);
         }
         }
         if (totalNumBonds % 4 != 0) {
         actualLine = reader.readLine();
         int numBondsLastLine = 0; //number of bonds recorded on last line
         numBondsLastLine = totalNumBonds % 4;
         for(int j = 0; j < numBondsLastLine; j++)
         {
         firstAtomId = Integer.parseInt(actualLine.substring(1 + (j * 16), 8 + (j * 16)).trim());
         secondAtomId = Integer.parseInt(actualLine.substring(9 + (j * 16), 16 + (j * 16)).trim());
         Atom firstAtom = structure.getAtom(firstAtomId);
         Atom secondAtom = structure.getAtom(secondAtomId);
         Bond newBond = new Bond(firstAtom, secondAtom);
         firstAtom.addBond(newBond);
         secondAtom.addBond(newBond);
         }
         }*/
    }
    
}
