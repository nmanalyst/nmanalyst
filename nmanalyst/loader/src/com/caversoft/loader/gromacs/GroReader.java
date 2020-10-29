package com.caversoft.loader.gromacs;

import com.caversoft.loader.FormatException;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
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
import javax.vecmath.Vector3f;

/**
 * Gromacs (Gromos87 format) topology reader.
 * http://manual.gromacs.org/current/online/gro.html
 * 
 * @author Lukáš Ďurovský <author24@nmanalyst.invalid>
 * @author Filip Volner <author12@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class GroReader implements AutoCloseable {
    
    /**
     * Input.
     */
    private BufferedReader in;
    /**
     * Read structure.
     */
    private Structure structure;
    // currently loaded chain
    private Chain chain;
    // temporary container for atom positions of currently loaded snapshot
    private List<Vector3f> atomPositions;
    // temporary cotainer for residues
    private Map<Integer, Residue> residues;
    //number of last atoms residue sequence
    private Integer lastResidueSeqNum = null;
    
    public GroReader(Reader in) {
        if (in instanceof BufferedReader) {
            this.in = (BufferedReader) in;
        } else {
            this.in = new BufferedReader(in);
        }
    }
    
    public Structure readStructure() throws IOException {
        if (in == null) {
            throw new IllegalStateException("Reader was closed");
        }
        
        resetValues();
        
        try {
            String line = null;

            for (int i = 0; i < 2; i++) {
                if ((line = in.readLine()) == null) {
                    throw new IOException("No data in input file");
                }
            }
            int numberOfAtoms = Integer.parseInt(line.trim());
            for (int i = 0; i < numberOfAtoms; i++) {
                line = in.readLine();
                if (line == null) {
                    throw new IOException("bad data format in input file");
                }
                processGroAtomLine(line);
            }

            //structure.addSnapshot(atomPositions);
            
            return structure;
        } catch (NumberFormatException ex) {
            throw new FormatException("Failed to read structure", ex);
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
        if (structure == null) {
            structure = new Structure();
        }

        chain = new Chain();
        chain.setIdentifier("A");
        structure.addChain(chain);
        residues = new HashMap<>();
        // temporary container for atom positions in currently loaded snapshot is reset
        atomPositions = new ArrayList<>();
    }
    
    private void processGroAtomLine(String line) throws FormatException {
        String atomIdStr = line.substring(15, 20).trim();
        int atomId = Integer.parseInt(atomIdStr);

        String atomName = line.substring(10, 15).trim();
        String atomElement = String.valueOf(atomName.charAt(0));
        
        // This is just a desperate fix, which does not work for Calcium atoms.
        boolean atomOk = Chemistry.verifyAtomElement(atomElement);
        if (!atomOk && atomName.length() > 1) {
            char second  = atomName.charAt(1),
            
            secondX = Character.isLowerCase(second) // we will try both cases
                   ? Character.toUpperCase(second) 
                   : Character.toLowerCase(second);
            
            String s;
            if (atomOk = Chemistry.verifyAtomElement(s = atomElement + second)) {
                atomElement = s;
            } else if (atomOk = Chemistry.verifyAtomElement(s = atomElement + secondX)) {
                atomElement = s;
            }
        }
        if (!atomOk) {
            throw new FormatException("Could not parse atom line: " + line);
        }

        String residueSeqStr = line.substring(0, 5).trim();
        int residueSeq = Integer.parseInt(residueSeqStr);

        String residueIdentifier = line.substring(5, 10).trim();

        String coordXStr = line.substring(20, 28).trim();
        float coordX = Float.parseFloat(coordXStr) * 10;

        String coordYStr = line.substring(28, 36).trim();
        float coordY = Float.parseFloat(coordYStr) * 10;

        String coordZStr = line.substring(36, 44).trim();
        float coordZ = Float.parseFloat(coordZStr) * 10;

        Atom atom = new Atom();
        atom.setSerialNumber(atomId);
        atom.setName(atomName);
        atom.setElement((byte) Chemistry.getAtomType(atomElement).getAtomicNumber());
        // atom alpha carbon flag is set
        if (atom.getElement() == Chemistry.getAtomType("C").getAtomicNumber()) {
            atom.setAlphaCarbon(atom.getName().contains("CA"));
        }

        if (lastResidueSeqNum == null || lastResidueSeqNum != residueSeq) {
            Residue newResidue = new Residue();
            newResidue.setId(residueSeq);
            newResidue.setSequenceNumber(residueSeq);
            newResidue.setSequenceIdef(Integer.toString(residueSeq));
            if (residueIdentifier.length() > 3) {
                newResidue.setIdentifier(residueIdentifier.substring(0, 3));
            } else {
                newResidue.setIdentifier(residueIdentifier);
            }
            newResidue.setChain(chain);
            newResidue.addAtom(atom);
            residues.put(residueSeq, newResidue);
            chain.addResidue(newResidue); 
            lastResidueSeqNum = residueSeq;
        } else {
            residues.get(residueSeq).addAtom(atom);
        }

        Vector3f atomCoord = new Vector3f(coordX, coordY, coordZ);
        atomPositions.add(atomCoord);
    }
    
}
