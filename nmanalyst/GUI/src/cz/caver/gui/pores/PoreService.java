package cz.caver.gui.pores;

import com.caversoft.structure.Structure;
import com.caversoft.structure.algorithm.dssp2.DSSP2;
import com.caversoft.structure.algorithm.dssp2.DSSPException;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.secondary.SecondaryStructure;
import com.caversoft.structure.secondary.SecondaryStructureElement;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;
import org.openide.util.lookup.ServiceProvider;

/**
 * Service for computing of pore direction represented by vector of loaded active structure
 *
 * @author Andrej Kuročenko <author13@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
@ServiceProvider(service = PoreService.class)
public class PoreService {

    /**
     * Minimal allowed weight of secondary structure element for which vector will be computed. Vectors with lower weight are
     * ignored
     */
    private static final int MIN_SS_ELEMENT_ALLOWED_LENGTH = 15;
    private List<Vector3f> ssStartPoints = new ArrayList<>();
    private List<Vector3f> ssEndPoints = new ArrayList<>();
    private List<Vector3f> ssVectors = new ArrayList<>();

    public void computeSSLimits(Structure structure, boolean employSymmetry) throws DSSPException {
        ssStartPoints.clear();
        ssEndPoints.clear();
        ssVectors.clear();

        int i = 0;
        for (Chain molecule : structure.getChains()) {
            if ((molecule.isSymmetryBaseChain() || employSymmetry) && !molecule.hasNoAminoAcidResidue()) {
                SecondaryStructure secondaryStructure = molecule.getSecondaryStructure(0);

                if (secondaryStructure == null) {
                    DSSP2.computeDSSP(structure, structure.getCurrentKeyFrameSafe(), false);                    
                    secondaryStructure = molecule.getSecondaryStructure(0);
                }

                for (SecondaryStructureElement sse : secondaryStructure.getSecondaryStructureElements()) {
                    // ingoring coil elements
                    if ((sse.getTypeFamily() == SecondaryStructureTypeFamily.HELIX) || (sse.getTypeFamily() == SecondaryStructureTypeFamily.STRAND)) {
                        // ignoring short elements
                        if (sse.getLenght() >= MIN_SS_ELEMENT_ALLOWED_LENGTH) {
                            // identifying start & end residues of the secondary structure element
                            Residue firstResidue = molecule.getResidues().get(sse.getStartIndex());
                            Residue lastResidue = molecule.getResidues().get(sse.getEndIndex());
                            //System.out.println(firstResidue);
                            //System.out.println(lastResidue);

                            // identifying start & end points of the resulting direction vector
                            ssVectors.add(createVector(firstResidue.getAlphaCarbonPosition(), lastResidue.getAlphaCarbonPosition()));
                            float angle = ssVectors.get(0).angle(ssVectors.get(i));

                            if (angle < 1.57079637) {
                                ssStartPoints.add(firstResidue.getAlphaCarbonPosition());
                                ssEndPoints.add(lastResidue.getAlphaCarbonPosition());
                            } else {
                                ssStartPoints.add(lastResidue.getAlphaCarbonPosition());
                                ssEndPoints.add(firstResidue.getAlphaCarbonPosition());
                            }
                            i++;
                        }
                    }
                }
            }
        }

//        for (int i = 1; i < ssVectors.size(); i++) {
//            
//            
//                Vector3f tmp = ssStartPoints.get(i);
//                ssStartPoints.get(i) = new Vector3f(ssEndPoints.get(i));
//                ssStartPoints.get(i).x = ssEndPoints.get(i).y;
//                ssStartPoints.get(i).z = ssEndPoints.get(i).z;
//                ssEndPoints.get(i).x = tmp.x;
//                ssEndPoints.get(i).y = tmp.y;
//                ssEndPoints.get(i).z = tmp.z;
//            
//        }
    }

    public List<Vector3f> getSsStartPoints() {
        return ssStartPoints;
    }

    public List<Vector3f> getSsEndPoints() {
        return ssEndPoints;
    }

    public List<Vector3f> getSsVectors() {
        return ssVectors;
    }

    /**
     * Gets vector as tuple of verices which represents pore direction of loaded active structure
     *
     * @return vector as tuple of vertices ({@code tuple.getFirst()} vertex represents beginning of vector,
     * {@code tuple.getSecond()} vertex represents end of vector) which represents direction of pore of structure
     * @throws IllegalStateException if there is no active structure
     */
//    public Tuple<Vector3f> getPoreVector(Structure structure) {
//        return getStructureVector(structure);
//    }
    /**
     * Gets normalized vector which represents pore direction of loaded active structure
     *
     * @return normalizd vector which represents direction of pore of structure
     * @throws IllegalStateException if there is no active structure
     */
//    public Vector3f getNormalizedPoreVector(Structure structure) {
//        return normalizeVector(getPoreVector(structure));
//    }
    /**
     * Transforms vector represented by tuple of vertices to normalized form
     */
    public Vector3f createVector(Vector3f first, Vector3f second) {
        return new Vector3f(
                second.getX() - first.getX(),
                second.getY() - first.getY(),
                second.getZ() - first.getZ());
    }

//    /**
//     * Transforms vector represented by tuple of vertices to normalized form
//     */
//    public Vector3f normalizeVector(Vector3f first, Vector3f second) {
//
//        return new Vector3f(
//                second.getX() - first.getX(),
//                second.getY() - first.getY(),
//                second.getZ() - first.getZ());
//    }
    /**
     * Computes vector representing pore direction by averaging direction vectors of all structure molecules
     */
//    private Tuple<Vector3f> getStructureVector(Structure structure) {
//
//        List<Tuple<Vector3f>> moleculeVectors = new ArrayList<>();
//        for (Molecule molecule : structure.getMolecules()) {
//            moleculeVectors.add(getMoleculeVector(molecule));
//        }
//
//        return getAverageTuple(moleculeVectors);
//    }
    /**
     * Computes vector representing pore direction by averaging direction vectors of all secondary structure elements of first
     * structure snapshot
     */
//    private Tuple<Vector3f> getMoleculeVector(Molecule molecule) {
//
//        SecondaryStructure secondaryStructure = molecule.getSecondaryStructure(0);
//
//        
//        List<Tuple<Vector3f>> secondaryStructureElementVectors = new ArrayList<>();
//
//        for (SecondaryStructureElement element : secondaryStructure.getSecondaryStructureElements()) {
//            if (element.getLenght() >= MIN_SS_ELEMENT_ALLOWED_LENGTH) { 
//                Tuple<Vector3f> elementVector = getSecondaryElementVector(element, residueMapById);
//                secondaryStructureElementVectors.add(elementVector);
//            }
//        }
//
//        return getAverageTuple(secondaryStructureElementVectors);
//    }
    /**
     * Converts list of residues to map where key is {@code residue.id} and value is {@code residue}.
     */
    private Map<Integer, Residue> toResidueMapById(List<Residue> residues) {

        Map<Integer, Residue> residueMapById = new HashMap<>();
        for (Residue residue : residues) {
            residueMapById.put(residue.getSequenceNumber(), residue);
        }

        return residueMapById;
    }

    /**
     * Gets vector which starts at averaged location of first residue atoms of secondary structure element and ends at averaged
     * location of last residue atoms
     *
     * @param element secondary structure element
     * @param residues map of residues where key is {@code id} of residue
     * @return vector represented as tuple of vertices which starts at secondary structure element beginning and ends at secondary
     * structure element ending
     */
//    private Tuple<Vector3f> getSecondaryElementVector(SecondaryStructureElement element, Map<Integer, Residue> residues) {
//
//
//
//        if (firstResidue != null && lastResidue != null) {
//            Vector3f firstResidueAveragePosition = getAverageAtomsPosition(firstResidue.getAtoms());
//            Vector3f lastResidueAveragePosition = getAverageAtomsPosition(lastResidue.getAtoms());
//
//            return new Tuple<>(firstResidueAveragePosition, lastResidueAveragePosition);
//        } else {
//            return new Tuple<>(new Vector3f(), new Vector3f());
//        }
//
//    }
//    /**
//     * Gets vertex which is retrieved by averaging positions of atoms from input
//     * list
//     */
//    private Vector3f getAverageAtomsPosition(List<Atom> atoms) {
//        List<Vector3f> atomsPosition = new ArrayList<>();
//        for (Atom atom : atoms) {
//            atomsPosition.add(atom.getPositionInFirstFrame());
//        }
//
//        return averageVertexPosition(atomsPosition);
//    }
    /**
     * Creates new vector represented by tuple of vertices by averaging starting and ending points of all vertices, result vector
     * starts at averaged starting points and ends at averaged anding points
     */
//    private Tuple<Vector3f> getAverageTuple(List<Tuple<Vector3f>> tuples) {
//
//        List<Vector3f> startPositions = new ArrayList<>();
//        List<Vector3f> endPositions = new ArrayList<>();
//
//        for (Tuple<Vector3f> tuple : tuples) {
//            startPositions.add(tuple.getFirst());
//            endPositions.add(tuple.getSecond());
//        }
//
//        Vector3f averageVertexStartPosition = averageVertexPosition(startPositions);
//        Vector3f averageVertexEndPosition = averageVertexPosition(endPositions);
//
//        return new Tuple<>(averageVertexStartPosition, averageVertexEndPosition);
//    }
    /**
     * Averages position of list of vertices. If list is empty, then [0,0,0] vertex is returned
     */
    public Vector3f averageVertexPosition(List<Vector3f> vertices) {
        if (vertices.isEmpty()) {
            return new Vector3f();
        } else {
            float x = 0, y = 0, z = 0;
            for (Vector3f vertex : vertices) {
                x += vertex.x;
                y += vertex.y;
                z += vertex.z;
            }

            int n = vertices.size();
            return new Vector3f(x / n, y / n, z / n);
        }
    }
}
