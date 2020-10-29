package cz.caver.controller.algorithm.mutagenesis;

import com.caversoft.loader.pdb.PDBReader;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.algorithm.HydrogenComputation;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.AxisAngle4f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;

/**
 * Class representing residue sidechain mutation.
 *
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
public class Mutation {

    /**
     * Log.
     */
    private Log log = new Log(Mutation.class);
    
    /**
     * Strategy of picking up rotamers from library.
     */
    private RotamerStrategy rotamerStrategy;
    /**
     * Currently mutated structure.
     */
    private Structure structure;
    /**
     * Backup of original residue before starting mutagenesis.
     */
    private Residue originalResidue;
    /**
     * Backup of original residue atom positions before starting mutagenesis.
     */
    private Map<String, Vector3f> originalPositions = new HashMap<>();
    /**
     * Currently mutated residue.
     */
    private Residue mutatedResidue;
    /**
     * Type of currenty used rotamers.
     */
    private RotamerType rotamerType;
    /**
     * Suitable rotamers for this mutation.
     */
    private List<Rotamer> rotamers;
    /**
     * Currently proccesed rotamer.
     */
    private int rotamerIndex;
    /**
     * Currently used rotamer Libary.
     */
    private RotamerLibrary rotamerLibrary;
    /**
     * Path of samples folder.
     */
    public static final String SAMPLES_PATH = "/resources/mutagenesis/samples/";

    /**
     * @param structure Structure to mutate
     * @param residue Residue to mutate
     * @param library Rotamer library
     */
    public Mutation(Structure structure, Residue residue, RotamerLibrary library) {
        mutatedResidue = Residue.newInstance(residue, residue.getChain()/*Chain.newInstance(residue.getChain(), structure.clone())*/); // JB: why create new chain instance?
        originalResidue = residue;
        this.structure = structure;

        for (Atom a : originalResidue.getAllAtoms()) {
            originalPositions.put(a.getName(), new Vector3f(a.getPosition()));
        }

        rotamerType = RotamerType.valueOf(mutatedResidue.getIdentifier());
        setRotamerLibraryPolicy(library);
    }

//    public HashMap<Atom, Vector3f> getOriginalPositions() {
//        return this.originalPositions;
//    }
    private void setRotamerStrategy(RotamerStrategy rs) {
        rotamerStrategy = rs;
        rotamerStrategy.setRotamerLibrary(rotamerLibrary);
    }

    public int getRotamerIndex() {
        return rotamerIndex;
    }

    public void setRotamerIndex(int rotamerIndex) {
        this.rotamerIndex = rotamerIndex;
    }

    public int getRotamersCount() {
        return rotamers.size();
    }

    public Rotamer getRotamer(int index) {
        return rotamers.get(index);
    }

    public Residue getMutatedResidue() {
        return mutatedResidue;
    }

    public Residue getOriginalResidue() {
        return originalResidue;
    }

    public void setOriginalResidue(Residue residue) {
        originalResidue = residue;
    }

    public RotamerLibrary getUsedRotamerLibrary() {
        return rotamerLibrary;
    }

    public void setRotamer(Rotamer rotamer) {
        rotamerIndex = rotamers.indexOf(rotamer);
    }

    public RotamerType getRotamerType() {
        return rotamerType;
    }

    public void setRotamerLibrary(RotamerLibrary library) {
        setRotamerLibraryPolicy(library);
    }

    public float getProbability() {
        return rotamers.get(rotamerIndex).getProbability();
    }

    /**
     * Increases rotamer index.
     */
    public void nextRotamer() {
        /* rotamerIndex overflows back to 0 */
        rotamerIndex = (rotamerIndex + 1) % rotamers.size();
    }

    /**
     * Decreases rotamer index.
     */
    public void previousRotamer() {
        rotamerIndex = rotamerIndex - 1;
        /* rotamerIndex underflows back to maximum rotamerIndex */
        if (rotamerIndex < 0) {
            rotamerIndex += rotamers.size();
        }
    }

    public Structure getStructure() {
        return structure;
    }

    /**
     * @return Standard deviation of currently used rotamer, average deviation in case of dependent rotamer
     */
    public float getStandardDeviation() {
        if (this.rotamers.get(rotamerIndex) instanceof IndependentRotamer) {
            return ((IndependentRotamer) this.rotamers.get(rotamerIndex)).getStandardDeviation();
        } else {
            return ((DependentRotamer) this.rotamers.get(rotamerIndex)).getAvgStandardDeviation();
        }
    }

    /**
     * @return String of deviation values separated by '|'
     */
    public String getStandardDeviationFormatted() {
        if (this.rotamers.get(rotamerIndex) instanceof IndependentRotamer) {
            return ((IndependentRotamer) this.rotamers.get(rotamerIndex)).getStandardDeviationFormatted();
        } else {
            return ((DependentRotamer) this.rotamers.get(rotamerIndex)).getStandardDeviationFormatted();
        }
    }

    /**
     * Sets currently used rotamer library and picks up suitable rotamer strategy for this library. It also generates list of
     * suitable rotamers from given rotamer library for this mutation.
     *
     * @param library Given rotamer library
     */
    private void setRotamerLibraryPolicy(RotamerLibrary library) {
        rotamerLibrary = library;

        if (rotamerLibrary.isBackboneDependent()) {
            setRotamerStrategy(new DependentStrategy());
        } else {
            setRotamerStrategy(new IndependentStrategy());
        }
        rotamerStrategy.setRotamerLibrary(library);

        rotamers = rotamerStrategy.getRotamers(rotamerType, originalResidue, originalPositions);
        rotamerIndex = 0;
    }

    /**
     * Sets new rotamer type. It changes residue type of mutated residue.
     *
     * @param rotamerType New mutation rotamer type
     */
    public void setRotamerType(RotamerType rotamerType) {
        /* Loading sample residue of given rotamer type */
        Residue rotamerSample;
        rotamerSample = loadSampleResidue(rotamerType);

        /* Aligning loaded sample residue to mutedResidue */
        alignToMutation(rotamerSample);

        /* Replacing mutedResidue by sample, handling possible C/N terminus and hydrogens */
        structure.mutateResidue(mutatedResidue, rotamerSample, null);
        handleHydrogens(mutatedResidue);
        handleResidueTerminalPositions(mutatedResidue); /* Handling N/C terminal position */

        this.rotamerType = rotamerType;

        /* No rotamers for ALA and GLY in libraries */
        if (rotamerType == RotamerType.ALA || rotamerType == RotamerType.GLY) {
            return;
        }

        /* Getting rotamers for current rotamer type based on type of library */
        rotamers = rotamerStrategy.getRotamers(rotamerType, originalResidue, originalPositions);
        rotamerIndex = 0;
    }

    /**
     * Loads sample residue for given rotamer (residue) type
     *
     * @param rotamerType
     * @return Residue of given rotamer (residue) type
     */
    public Residue loadSampleResidue(RotamerType rotamerType) {
        String sampleName = rotamerType.toString().toLowerCase() + ".sample";
        Residue sample = null;

        try (PDBReader r = new PDBReader(new InputStreamReader(Mutation.class.getResourceAsStream(SAMPLES_PATH + sampleName)))) {
            sample = r.readStructures().get(0).getResidues().get(0);
        } catch (IOException ex) {
            log.error("Failed to load rotamer residue", ex);
        } catch (InterruptedException ex) {
            // never happens
        }

        if (sample != null) {
            /* Removing OXT if present, only residue without C terminus is needed */
            Atom OXT = sample.findAtom("OXT");
            if (OXT != null) {
                sample.removeAtom(OXT);
            }
        }

        return sample;
    }

    /**
     * If mutated residue is N terminus then it adds hydrogens to H. If mutated residue is C terminus then it adds OXT atom to it.
     *
     * @param residue Handled residue
     */
    public void handleResidueTerminalPositions(Residue residue) {
        Chain chain = originalResidue.getChain();

        /* Handling C terminus */
        int resID = originalResidue.getChain().getResidues().size() - 1;
        while (!chain.getResidues().get(resID).isAminoAcid()) {
            resID--;
        }
        if (chain.getResidues().get(resID).equals(originalResidue)) {
            HydrogenComputation hc = new HydrogenComputation();
            hc.caseCTerminus(residue);
        }

        /* Handling N terminus */
        if (mutatedResidue.getStructure().isHydrogenPresent()) {
            if (chain.getResidues().get(0).equals(originalResidue)) {
                Atom HN = residue.findAtom("HN");
                if (HN != null) {
                    residue.removeAtom(HN);
                    HydrogenComputation hc = new HydrogenComputation();
                    hc.caseNTerminus(residue);
                }
            }
        }
    }

    /**
     * If mutated residue has hydrogens then it adds hydrogens to given residue
     *
     * @param residue Handled residue
     */
    public void handleHydrogens(Residue residue) {
        if (mutatedResidue.getStructure().isHydrogenPresent()) {
            HydrogenComputation hc = new HydrogenComputation();
            for (int i = 0; i < mutatedResidue.getStructure().getSnapshotCount(); i++) {
                hc.addHydrogensToResidue(residue, i);
            }
        }
    }

    /**
     * Combines given three matrices into one transform matrix A(B(C(x))).
     *
     * @param A first matrix
     * @param B second matrix
     * @param C third matrix
     * @return Matrix A*(B*C)
     */
    public Matrix4f getTransformMatrix(Matrix4f A, Matrix4f B, Matrix4f C) {
        Matrix4f result = new Matrix4f();
        result.setIdentity();
        result.mul(B, C);
        result.mul(A, result);
        return result;
    }

    public void transformAtoms(List<Atom> atoms, Matrix4f matrix) {
        transformAtoms(atoms, matrix, true);
    }

    /**
     * Transform atoms positions with given transform matrix.
     *
     * @param atoms List of atoms to transform
     * @param matrix Transform matrix
     */
    public void transformAtoms(List<Atom> atoms, Matrix4f matrix, boolean wholeDynamics) {
        if (atoms.isEmpty()) {
            return;
        }

        Structure struct = atoms.get(0).getStructure();

        for (Atom atom : atoms) {
            for (int i = 0; i < struct.getSnapshotCount(); i++) {
                Point3f point = new Point3f(atom.getPosition(i));
                matrix.transform(point);
                //this.originalPositions.put(atom, new Vector3f(point)); // na co toto tady je?
                atom.setPosition(i, new Vector3f(point));
            }
        }
    }

    /**
     * Generates lists of atoms defining chi angles. Angles are generated from chi1 to chi5. Count of them is given by parameter
     * count.
     *
     * @param count Chi angles count
     * @return List of lists of atoms representing chi angles
     */
    public List<List<Atom>> generateChiAngles(int count) {
        List<List<Atom>> chiAngles = new ArrayList<>();

        /* Branch indicators for all chi angles are known and used */
        if (count > 0) {
            chiAngles.add(findChiAngleAtoms('N', 'A', 'B', 'G'));
        }

        if (count > 1) {
            chiAngles.add(findChiAngleAtoms('A', 'B', 'G', 'D'));
        }

        if (count > 2) {
            chiAngles.add(findChiAngleAtoms('B', 'G', 'D', 'E'));
        }

        if (count > 3) {
            chiAngles.add(findChiAngleAtoms('G', 'D', 'E', 'Z'));
        }

        if (count > 4) {
            chiAngles.add(findChiAngleAtoms('D', 'E', 'Z', 'H'));
        }
        return chiAngles;
    }

    /**
     * Finds atoms of chi angle defined by branch indicators. Chi angle A-B-C-D.
     *
     * @param A Branch indicator of atom A
     * @param B Branch indicator of atom B
     * @param C Branch indicator of atom C
     * @param D Branch indicator of atom D
     * @return List of 4 atoms representing chi angle.
     */
    public List<Atom> findChiAngleAtoms(char A, char B, char C, char D) {
        List<Atom> chiAngle = new ArrayList<>();
        chiAngle.add(findBranchIndicatorAtom(A));
        chiAngle.add(findBranchIndicatorAtom(B));
        chiAngle.add(findBranchIndicatorAtom(C));
        chiAngle.add(findBranchIndicatorAtom(D));
        return chiAngle;
    }

    /**
     * Searches atom in mutedResidue with given branch indicator.
     *
     * @param indicator Branch indicator (eg. A for CA, G for CG, H for NH etc.)
     * @return Atom with given branch indicator.
     */
    public Atom findBranchIndicatorAtom(char indicator) {
        if (indicator == 'N') {
            return mutatedResidue.findAtom(Character.toString(indicator));
        } else {
            for (Atom a : mutatedResidue.getAtoms()) {
                if (a.getName().length() > 1) {
                    if (a.getName().charAt(1) == indicator && a.getName().charAt(0) != 'H') {
                        if (a.getName().length() > 2) {
                            if (a.getName().charAt(2) == '1') {
                                return a;
                            }
                        } else {
                            return a;
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * Mutate residue stored in mutatedResidue, based on index to list of rotamers.
     */
    public void mutateResidue() {
        List<List<Atom>> chis = generateChiAngles(Chemistry.getChiAnglesCount().get(rotamerType.toString()));

        /* Transforming atoms of aminoacid side chain with respect to chi1,
         chi2, chi3, chi4 and chi5 (if defined) */
        for (int i = 0; i < chis.size(); i++) {
            /* Getting atoms positions defining dihedral angle chi (i+1) */
            List<Atom> dihAtoms = chis.get(i);
            Vector3f B = dihAtoms.get(1).getPosition();
            Vector3f C = dihAtoms.get(2).getPosition();

            /* Defining rotate axis of transformation based on chi (i+1) */
            Vector3f rotateAxis = new Vector3f(C.x - B.x, C.y - B.y, C.z - B.z);
            rotateAxis.normalize();

            /* Computing size of rotation, direction is given by axis */
            float currentAngle = getSignedChiAngle(chis.get(i));
            float targetAngle = rotamers.get(rotamerIndex).getChi(i);
            float rotationAngle = -currentAngle + targetAngle;
            rotationAngle = (float) ((rotationAngle * Math.PI) / 180);

            /* Constructing transform matrix */
            /* Translation matrices */
            Matrix4f translationToC = getTranslationMatrix(C, -1);
            Matrix4f translationFromC = getTranslationMatrix(C, 1);

            /* Rotation matrices */
            Matrix4f rotation = getRotationMatrix(rotateAxis, rotationAngle);

            /* Combining matrices to one transform matrix - matrix */
            Matrix4f matrix = getTransformMatrix(translationFromC, rotation, translationToC);

            /* Transforming position of atoms being behind chi_i angle */
            transformAtoms(getAtomsBehind(dihAtoms.get(2)), matrix);
        }
    }

    /**
     * Picks up and returns list of atoms behind given atom in side chain of mutated residue. Given atom is not included in that
     * list, but there are hydrogens connected to it.
     *
     * @param atom Given atom in side chain.
     * @return List of atoms behind atom
     */
    public List<Atom> getAtomsBehind(Atom atom) {
        ArrayList<Atom> atoms = new ArrayList<>();

        Set<Character> indicators = new HashSet<>();
        indicators.add(atom.getName().charAt(1));

        /* Getting heavy atoms */
        for (Atom a : mutatedResidue.getAtoms()) {
            if (a.getName().equals("OXT")) {
                continue;
            }
            if (a.getId() > atom.getId() && !(a.getElement() == 1)) {
                atoms.add(a);
                indicators.add(a.getName().length() > 1 ? a.getName().charAt(1) : a.getName().charAt(0));
            }
        }

        /* Getting hydrogens */
        for (Atom a : mutatedResidue.getAtoms()) {
            if (a.getName().equals("H")) {
                continue;
            }
            if (a.getName().startsWith("H")) {
                if (indicators.contains(a.getName().charAt(1))) {
                    atoms.add(a);
                }
            } else if (a.getName().startsWith("1") || a.getName().startsWith("2")) {
                if (indicators.contains(a.getName().charAt(2))) {
                    atoms.add(a);
                }
            }
        }

        /* Handling special case of Isoleucin, side chain si splitting at position
         of CG1 atom, CG2 atom and its hydrogens msut be removed */
        if (atom.getResidue().getIdentifier().equals("ILE") && atom.getName().equals("CG1")) {
            ArrayList<Atom> isoleucinCase = new ArrayList<>();
            for (Atom a : atoms) {
                if (!a.getName().contains("G2")) {
                    isoleucinCase.add(a);
                }
            }
            atoms = isoleucinCase;
        }

        return atoms;
    }

    /**
     * Computes size of dihedral angle stored in attribute 'chi' in mutated residue.
     *
     * @param chi Atoms representing dihedral angle
     * 
     * @return Signed size of dihedral angle 'chi[0]-chi[1]-chi[2]-chi[3]'
     */
    public static float getSignedChiAngle(List<Atom> chi) {
        Vector3f chi0 = chi.get(0).getPosition();
        Vector3f chi1 = chi.get(1).getPosition();
        Vector3f chi2 = chi.get(2).getPosition();
        Vector3f chi3 = chi.get(3).getPosition();
        
        return getSignedChiAngle(chi0, chi1, chi2, chi3);
    }
    
    /**
     * Computes size of dihedral angle stored in attribute 'chi' in mutate
     * 
     * @param chi0 Atom 0 position
     * @param chi1 Atom 1 position
     * @param chi2 Atom 2 position
     * @param chi3 Atom 3 position

     * @return Signed size of dihedral angle 'chi[0]-chi[1]-chi[2]-chi[3]'
     */
    public static float getSignedChiAngle(Vector3f chi0, Vector3f chi1, Vector3f chi2, Vector3f chi3) {
        Vector3f A = chi0;
        Vector3f B = chi1;
        Vector3f C = chi2;
        Vector3f D = chi3;

        /* Computing vectors defining planes ABC and BCD */
        Vector3f AB = new Vector3f(B.x - A.x, B.y - A.y, B.z - A.z);
        Vector3f BC = new Vector3f(C.x - B.x, C.y - B.y, C.z - B.z);
        Vector3f CD = new Vector3f(D.x - C.x, D.y - C.y, D.z - C.z);

        /* Computing normal vectors of planes ABC and BCD */
        Vector3f ABC = new Vector3f();
        ABC.cross(AB, BC);
        Vector3f BCD = new Vector3f();
        BCD.cross(BC, CD);

        /* At this point, the angle is always positive, its based on cosinus */
        float angle = ABC.angle(BCD);
        angle = (float) (angle * (180 / Math.PI));

        /* Getting sign */
        Vector3f signVector = new Vector3f();
        signVector.cross(BCD, ABC);

        float referenceAngle = signVector.angle(BC);
        referenceAngle = (float) (referenceAngle * (180 / Math.PI));

        /* In righthanded system angle is negative, if signVector and vector BC
         have same directions */
        if (referenceAngle < 1.0) {
            angle = -1 * angle;
        } else {
            angle = 1 * angle;
        }

        return angle;
    }

    /**
     * Restores mutation. It puts back to structure original residue.
     */
    public void restoreMutation() {
        Residue temp = originalResidue; // Residue.newInstance(originalResidue, Chain.newInstance(originalResidue.getChain(), originalResidue.getStructure().clone()));

        structure.mutateResidue(mutatedResidue, temp, originalPositions);

        /* Dealing with hydrogens, which may have been added during the mutation */
        // TODO: naopak, kdyz byly a byly odebrany
//        if (mutatedResidue.getStructure().isHydrogenPresent()) {
//            HydrogenComputation hc = new HydrogenComputation();
//            hc.addHydrogensToResidue(temp);
//
//            structure.refreshAllAtoms();
//            structure.refreshAtoms();
//        }
    }

    /**
     * Releases reference of rotamer library
     */
    public void disposeRotamerLibrary() {
        rotamerLibrary = null;
        rotamers = null;
    }

    @Override
    public String toString() {
        String name = structure.getName();
        String chain = originalResidue.getChain().getIdentifier();
        String resSN = Integer.toString(originalResidue.getSequenceNumber());
        String mutation = originalResidue.getIdentifier() + "@" + mutatedResidue.getIdentifier();
        return name + " | " + chain + " | " + resSN + " | " + mutation;
    }

    /**
     * It takes given residue and translates/aligns it to the same position as original residue of this mutation.
     *
     * @param residue Given residue
     */
    public void alignToMutation(Residue residue) {
        /* In original */
        Vector3f oCA = originalPositions.get("CA"); // originalResidue.findAtom("CA").getPosition();
        Vector3f oC = originalPositions.get("C"); // originalResidue.findAtom("C").getPosition();
        Vector3f oN = originalPositions.get("N"); // originalResidue.findAtom("N").getPosition();

        Vector3f oCAtoN = normalizedVectorSubtraction(oN, oCA);
        Vector3f oCAtoC = normalizedVectorSubtraction(oC, oCA);
        Vector3f oHalf = normalizedVectorAddition(oCAtoC, oCAtoN);

        if (oHalf.length() == 0.0f) {
            oHalf = getOrthogonalVector(oCAtoC);
        }

        /* In residue */
        Vector3f rCA = residue.findAtom("CA").getPosition();
        Vector3f rC = residue.findAtom("C").getPosition();
        Vector3f rN = residue.findAtom("N").getPosition();

        Vector3f rCAtoN = normalizedVectorSubtraction(rN, rCA);
        Vector3f rCAtoC = normalizedVectorSubtraction(rC, rCA);
        Vector3f rHalf = normalizedVectorAddition(rCAtoC, rCAtoN);

        if (rHalf.length() == 0.0f) {
            rHalf = getOrthogonalVector(rCAtoC);
        }

        /* Rotace o 180 podle souctu "strednich" vektoru rezidui */
        Vector3f axis = normalizedVectorAddition(rHalf, oHalf);
        if (axis.length() == 0.0f) {
            axis = getOrthogonalVector(oHalf);
        }

        Matrix4f rotation = getRotationMatrix(axis, (float) Math.PI);
        Matrix4f translateThere = getTranslationMatrix(rCA, -1);
        Matrix4f translateBack = getTranslationMatrix(oCA, 1);
        Matrix4f rMatrix = getTransformMatrix(translateBack, rotation, translateThere);

        /* Update pouzivanych vektoru v residuu */
        Vector3f rCrotated = transformVector(rMatrix, rC);
        Vector3f rNrotated = transformVector(rMatrix, rN);
        Vector3f rCArotated = transformVector(rMatrix, rCA);

        Vector3f rCAtoNrotated = normalizedVectorSubtraction(rNrotated, rCArotated);
        Vector3f rCAtoCrotated = normalizedVectorSubtraction(rCrotated, rCArotated);
        Vector3f rHalfrotated = normalizedVectorAddition(rCAtoCrotated, rCAtoNrotated);

        if (rHalfrotated.length() == 0.0f) {
            rHalfrotated = getOrthogonalVector(rCAtoCrotated);
        }

        /* Rotace podle stredniho vektoru */
        Vector3f normA = new Vector3f();
        normA.cross(rCAtoNrotated, rCAtoCrotated);
        Vector3f normB = new Vector3f();
        normB.cross(oCAtoN, oCAtoC);

        float angle = normA.angle(normB);

        Matrix4f rotation2;
        Matrix4f rotationA = getRotationMatrix(rHalfrotated, angle);
        Matrix4f rotationB = getRotationMatrix(rHalfrotated, -1 * ((float) Math.PI - angle));
        Matrix4f rotationC = getRotationMatrix(rHalfrotated, -angle);
        Matrix4f rotationD = getRotationMatrix(rHalfrotated, (float) Math.PI - angle);

        translateThere = getTranslationMatrix(oCA, -1);
        translateBack = getTranslationMatrix(oCA, 1);
        Matrix4f rMatrixA = getTransformMatrix(translateBack, rotationA, translateThere);
        Matrix4f rMatrixB = getTransformMatrix(translateBack, rotationB, translateThere);
        Matrix4f rMatrixC = getTransformMatrix(translateBack, rotationC, translateThere);
        Matrix4f rMatrixD = getTransformMatrix(translateBack, rotationD, translateThere);

        Matrix4f tempX = getSuitableRotationMatrix(rMatrixA, rMatrixB, oC, rCrotated);
        Matrix4f tempY = getSuitableRotationMatrix(rMatrixC, rMatrixD, oC, rCrotated);
        Matrix4f test = getSuitableRotationMatrix(tempX, tempY, oC, rCrotated);

        if (test.equals(rMatrixA)) {
            rotation2 = rotationA;
        } else if (test.equals(rMatrixB)) {
            rotation2 = rotationB;
        } else if (test.equals(rMatrixC)) {
            rotation2 = rotationC;
        } else {
            rotation2 = rotationD;
        }

        translateThere = getTranslationMatrix(rCA, -1);
        Matrix4f id = new Matrix4f();
        id.setIdentity();

        Matrix4f finalR = getTransformMatrix(rotation2, id, rotation);
        finalR = getTransformMatrix(translateBack, finalR, translateThere);

        transformAtoms(residue.getAtoms(), finalR);
    }

    /**
     * Computes orthogonal vector to given vector.
     *
     * @param vector
     * @return Orthogonal vector to vector
     */
    public Vector3f getOrthogonalVector(Vector3f vector) {
        float x = Math.abs(vector.x);
        float y = Math.abs(vector.y);
        float z = Math.abs(vector.z);
        Vector3f temp;
        if (x > y) {
            if (x > z) {
                temp = new Vector3f(0.0f, x, 0.0f);
            } else {
                temp = new Vector3f(0.0f, z, 0.0f);
            }
        } else if (y > z) { // tady sem pridal else?
            temp = new Vector3f(y, 0.0f, 0.0f);
        } else {
            temp = new Vector3f(z, 0.0f, 0.0f);
        }
        Vector3f res = new Vector3f();
        res.cross(vector, temp);
        res.normalize();
        return res;
    }

    /**
     * Computes rotation matrix for given axis and angle of rotation.
     *
     * @param axis Axis of rotation
     * @param angle Angle of rotation
     * @return Rotation matrix
     */
    public Matrix4f getRotationMatrix(Vector3f axis, float angle) {
        Matrix4f matrix = new Matrix4f();
        matrix.setIdentity();
        matrix.setRotation(new AxisAngle4f(axis.x, axis.y, axis.z, angle));
        return matrix;
    }

    /**
     * Computes translation matrix for given direction.
     *
     * @param direction Direction of translation
     * @param orientation Orientation, 1 indicates direction, -1 opposite direction
     * @return Translation matrix
     */
    public Matrix4f getTranslationMatrix(Vector3f direction, int orientation) {
        if (Math.abs(orientation) == 1) {
            Matrix4f matrix = new Matrix4f();
            matrix.setIdentity();
            matrix.setTranslation(new Vector3f(orientation * direction.x, orientation * direction.y, orientation * direction.z));
            return matrix;
        } else {
            return new Matrix4f();
        }
    }

    /**
     * Transforms vector by transform matrix.
     *
     * @param transformMatrix
     * @param vec
     * @return Vector obtained as transformation of vec by transformMatrix
     */
    public Vector3f transformVector(Matrix4f transformMatrix, Vector3f vec) {
        Point3f result = new Point3f(vec);
        transformMatrix.transform(result);
        return new Vector3f(result);
    }

    /**
     * Adds and normalizes vectors.
     *
     * @param vec1
     * @param vec2
     * @return Normalized vector vec1 + vec2
     */
    public Vector3f normalizedVectorAddition(Vector3f vec1, Vector3f vec2) {
        Vector3f result = new Vector3f();
        result.add(vec1, vec2);
        result.normalize();
        return result;
    }

    /**
     * Subtracts and normalizes vectors.
     *
     * @param vec1
     * @param vec2
     * @return Normalized vector vec1 - vec2
     */
    public Vector3f normalizedVectorSubtraction(Vector3f vec1, Vector3f vec2) {
        Vector3f result = new Vector3f();
        result.sub(vec1, vec2);
        result.normalize();
        return result;
    }

    /**
     * Picks up suitable rotation matrix from given matrices. Pick up criterion is smaller distance between target vector and
     * transformed vector ref.
     *
     * @param A Rotation matrix
     * @param B Rotation matrix
     * @param target Target vector position
     * @param ref Testing vector
     * @return Matrix which transforms ref closer to target
     */
    public Matrix4f getSuitableRotationMatrix(Matrix4f A, Matrix4f B, Vector3f target, Vector3f ref) {
        Vector3f pA = transformVector(A, ref);
        Vector3f pB = transformVector(B, ref);

        Point3f pAp = new Point3f(pA);
        Point3f pBp = new Point3f(pB);
        Point3f pTarget = new Point3f(target);

        if (pAp.distance(pTarget) < pBp.distance(pTarget)) {
            return A;
        } else {
            return B;
        }
    }
}
