package com.caversoft.loader.pdb;

import com.caversoft.loader.AbstractStructureFileExporter;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.log.Log;
import com.caversoft.structure.Remark;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import java.io.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector3f;
import one.util.streamex.StreamEx;

/**
 * PDB file format exporter.
 * 
 * TODO extract PDB specific code to PDBWriter
 */
public class PDBStructureExporter extends AbstractStructureFileExporter {

    private Log log = new Log(PDBStructureExporter.class);
    
    public PDBStructureExporter() {
        super("PDB", new PDBStructureFileFilter());
    }

    /**
     * Atoms renumbering is performed when exporting selection for example.
     * Selection can contain different atoms from different structure. Thus in
     * that case atom ids could be the same.
     *
     * @param atoms
     * @param snapId
     * @param renumberAtoms
     * @return
     */
    public String exportData(List<Atom> atoms, int snapId, boolean renumberAtoms) {
        return toString(atoms, snapId, renumberAtoms);
    }

    public String exportData(List<Atom> atoms, int snapId) {
        return toString(atoms, snapId, false);
    }

    public static String getFileName(Structure struct, int snapId) {
        return String.format("%s_%05d.pdb", struct.getName(), snapId + 1);
    }

    @Override
    public void exportStructure(Structure structure, File file) throws StructureExportException {
        exportStructure(structure, structure.getCurrentKeyframe(), file);
    }
    
    /**
     * Exports structure to PDB file format. If the structure contains atoms
     * having serial numbers greater than 99999 the atoms are renumbered.
     * 
     * @param structure
     * @param snapId
     * @param file
     * 
     * @throws StructureExportException 
     */
    @Override
    public void exportStructure(Structure structure, int snapId, File file) throws StructureExportException {
        exportStructure(structure, snapId, file, renumber(structure));
    }
    
    public void exportStructure(Structure structure, int snapshot, File file, boolean renumber) throws StructureExportException {
        String atoms = toString(structure.getAtoms(), snapshot, renumber);
        exportStructure(structure, atoms, file);
    }
    
    public void exportStructure(Structure structure, List<? extends Tuple3f> positions, File file) throws StructureExportException {
        String atoms = toString(structure.getAtoms(), positions, renumber(structure));
        exportStructure(structure, atoms, file);
    }
    
    private void exportStructure(Structure structure, String atoms, File file) throws StructureExportException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writeHeader(structure, writer);
            writeRemarks(structure, writer);
            writer.write(atoms);
            //writeConects(structure, writer);
        } catch (IOException ex) {
            throw new StructureExportException("Failed to export to file " + file.getPath(), ex);
        }
    }

    private boolean renumber(Structure structure) {
        return structure.getAtoms().stream()
                .filter(a -> a.getSerialNumber() > 99999)
                .count() > 0;
    }
    
    private void writeHeader(Structure structure, BufferedWriter writer) throws IOException {
        String format = "HEADER    %1$-40s            %2$-4s";
        writer.write(String.format(format, structure.getClassification(), structure.getPDBId()));
        writer.newLine();
    }

    private void writeRemarks(Structure structure, BufferedWriter writer) throws IOException {
        if (structure.getRemarks() == null) {
            return;
        }

        String format = "REMARK %3d%2$-67s";

        List<Integer> remarks = new ArrayList<>(structure.getRemarks().keySet());
        Collections.sort(remarks);

        for (int i : remarks) {
            List<Remark> remarkLines = structure.getRemark(i);
            if (!remarkLines.isEmpty()) {
                for (Remark line : remarkLines) {
                    writer.write(String.format(format, i, line.getText()));
                    writer.newLine();
                }
            }
        }
    }

    private String toString(List<Atom> atoms, int snapshot, boolean renumber) {
        List<Vector3f> positions = atoms.stream()
                .map(a -> a.getPosition(snapshot))
                .collect(Collectors.toList());
        
        return toString(atoms, positions, renumber);
    }
    
    public static String toString(List<Atom> atoms, List<? extends Tuple3f> positions, boolean renumber) {
        StringBuilder sb = new StringBuilder();

        String format = "%1$-6s%2$5d %3$-4s%4$1c%5$3s %6$1s%7$4s" + /*$4d*/ "%8$1c   %9$8.3f%10$8.3f%11$8.3f%12$6.2f%13$6.2f          %14$2s%15$2s";

        // get sorted atoms and positions
        int atomCount = atoms.size();
        List<Atom> sortedAtoms = new ArrayList<>(atomCount);
        List<Tuple3f> sortedPositions = new ArrayList<>(atomCount);
        
        if (renumber) {
            Map<Atom, Tuple3f> atomPositions = new IdentityHashMap<>();
            for (int i = 0; i < atomCount; i++) {
                atomPositions.put(atoms.get(i), positions.get(i));
            }
            
            atomPositions.entrySet().stream()
                    .sorted((a1, a2) -> {
                        // sort by structures
                        int result = Integer.compare(
                                a1.getKey().getStructure().getId(),
                                a2.getKey().getStructure().getId());
                        // then by chains
                        if (result == 0) {
                            result = Integer.compare(
                                    a1.getKey().getChain().getId(),
                                    a2.getKey().getChain().getId());
                        }
                        // then by residues
                        if (result == 0) {
                            return Integer.compare(
                                    a1.getKey().getResidue().getSequenceNumber(),
                                    a2.getKey().getResidue().getSequenceNumber());
                        } else {
                            return result;
                        }
                    })
                    .forEachOrdered(ap -> {
                        sortedAtoms.add(ap.getKey());
                        sortedPositions.add(ap.getValue());
                    });
//            Collections.sort(atoms, new Comparator<Atom>() {
//                @Override
//                public int compare(Atom a1, Atom a2) {
//                    return Integer.compare(a1.getResidue().getSequenceNumber(), a2.getResidue().getSequenceNumber());
//                }
//            });
        } else {
            sortedAtoms.addAll(atoms);
            sortedPositions.addAll(positions);
        }

        // DEBUG
//        debugSort(sortedAtoms, sortedPositions);
        
        Structure structure = sortedAtoms.stream()
                .map(a -> a.getStructure()).findFirst().orElse(null);
        String seqChainIdef = null;
        int seqCounter = 1;
        int seqOffset = 0;
        for (int i = 0; i < atomCount; i++) {
            Atom atom = sortedAtoms.get(i);
            Tuple3f position = sortedPositions.get(i);
            
            if (renumber && !structure.equals(atom.getStructure())) {
                // next structure encountered
                seqOffset += seqChainIdef.charAt(0) - 'A' + 1;
                structure = atom.getStructure();
            }

            // line which is going to be edited, and written to PDB file
            String line, atomType;
            // NEXT ATOM ATTRIBUTES 
            if (atom.isHetero()) {
                atomType = "HETATM";
            } else {
                atomType = "ATOM  ";
            }

            int atomSerialNumber = (renumber ? i + 1 : atom.getSerialNumber());
            String atomName = atom.getName();
            char atomAlternateLocation;
            if (atom.getAlternateLocation() != 0) {
                atomAlternateLocation = atom.getAlternateLocation();
            } else {
                atomAlternateLocation = ' ';
            }
            String atomResidueName = atom.getResidue().getIdentifier();

            if (atomResidueName.length() > 3) {
                atomResidueName = atomResidueName.substring(0, 3);
            }

            String atomChainIdentifier = atom.getChain().getIdentifier();
            int residueSequenceNumber = atom.getResidue().getSequenceNumber();

            // AMBER contains a loooot of waters
            if (residueSequenceNumber >= 10000) {
                if (seqCounter >= 10000) {
                    seqCounter = 1;
                }

                if (seqCounter == 1) {
                    seqChainIdef = Character.toString((char) (seqChainIdef.charAt(0) + 1));
                }

                residueSequenceNumber = seqCounter++;
                atomChainIdentifier = seqChainIdef;
            } else {
                atomChainIdentifier = Character.toString((char) (seqOffset + atomChainIdentifier.charAt(0)));
                seqChainIdef = atomChainIdentifier;
            }

            char residueInsertionCode = atom.getResidue().getInsertionCode();
            float atomOccupancy = atom.getOccupancy();
            float atomTemperatureFactor = atom.getTemperatureFactor();
            String atomElement = Chemistry.getAtomType(atom.getElement()).getIdentifier();
            String atomCharge = atom.getCharge();

            String residueSequenceStr = Integer.toString(residueSequenceNumber);

            if (residueSequenceStr.length() > 4) {
                residueSequenceStr = residueSequenceStr.substring(0, 4);
            }

            //NumberFormat numFormat = NumberFormat.getInstance(Locale.US);

            line = String.format(format, atomType, atomSerialNumber, atomName, atomAlternateLocation,
                    atomResidueName, atomChainIdentifier, residueSequenceStr, residueInsertionCode,
                    position.x, position.y, position.z, atomOccupancy, atomTemperatureFactor,
                    atomElement, atomCharge).replace(',', '.');

            sb.append(line);
            sb.append("\n");
        }

        return sb.toString();
    }
    
    /**
     * Export of lines starting with CONECT.
     *
     * @param structure
     * @param output
     * @throws IOException
     */
    private void writeConects(Structure structure, BufferedWriter writer) throws IOException {
        for (Atom actualAtom : structure.getAtoms()) {
            ArrayList<Atom> predefinedBonds = new ArrayList<>();
            if (actualAtom.hasBonds()) {
                for (Bond actualBond : actualAtom.getBonds()) {
                    if (actualBond.isPredefined()) {
                        Atom secondAtom = actualBond.getFirstAtom().equals(actualAtom) ? actualBond.getSecondAtom() : actualBond.getFirstAtom();
                        if (!predefinedBonds.contains(secondAtom)) {
                            predefinedBonds.add(secondAtom);
                        }
                    }
                }
            }

            if (!predefinedBonds.isEmpty()) {
                StringBuilder lineToWrite = new StringBuilder("CONECT");
                lineToWrite.append(String.format("%5d", actualAtom.getSerialNumber()));

                //Exporting, according to PDB, where at most 4 other atoms can be on one line
                for (int i = 0; i < ((predefinedBonds.size() / 4) + 1) && (4 * i != predefinedBonds.size()); i++) {
                    lineToWrite = new StringBuilder("CONECT");
                    lineToWrite.append(String.format("%5d", actualAtom.getSerialNumber()));
                    for (int j = 4 * i; j < (4 * i + 4) && j < predefinedBonds.size(); j++) {
                        lineToWrite.append(String.format("%5d", predefinedBonds.get(j).getSerialNumber()));
                    }
                    writer.write(lineToWrite.toString());
                    writer.newLine();
                }
            }
        }
    }
    
    private static void debugSort(List<Atom> atoms, List<Tuple3f> positions) {
        Map<Atom, Tuple3f> sorted = StreamEx.of(atoms)
                .zipWith(positions.stream())
                .sorted((ap1, ap2) -> {
                    Atom a1 = ap1.getKey();
                    Atom a2 = ap2.getKey();
                    int result = Integer.compare(a1.getResidue().getSequenceNumber(), a2.getResidue().getSequenceNumber());
                    if (result == 0) {
                        return a1.getName().compareTo(a2.getName());
                    }
                    return result;
                })
                .toCustomMap(LinkedHashMap::new);
        
        atoms.clear();
        atoms.addAll(sorted.keySet());
        positions.clear();
        positions.addAll(sorted.values());
    }
    
}
