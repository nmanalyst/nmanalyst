package com.caversoft.structure.algorithm;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import one.util.streamex.EntryStream;
import one.util.streamex.IntStreamEx;
import one.util.streamex.StreamEx;

/**
 * HAAD (Hydrogen Atom ADdition) Algorithm for geometrical computation of
 * hydrogen atoms in proteins.
 * <p>
 * <b>Note:</b> an instance of the class should be used only one times to
 * compute something.
 *
 * @author <a href="mailto:author09@nmanalyst.invalid">Štěpán Sovík</a>
 * @uathor <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class HydrogenComputation {

    /**
     * Added SPH1 hydrogens.
     */
    private List<Atom> spH1Hydrogens;
    /**
     * Constant for conversion from degrees to radians.
     */
    private static final float DEGREES_TO_RADIANS = (float) (2 * Math.PI / 360);
    /**
     * Bond length constants from CHARMM22 force field.
     */
    private static final float SP3H3_CH_DISTANCE = 1.111f;
    private static final float SP3H3_NH_DISTANCE = 1.04f;
    private static final float SP3H2_CH_DISTANCE = 1.08f;
    private static final float SP3H2_NH_DISTANCE = 0.997f;
    private static final float SP3H1_CH_DISTANCE = 1.083f;
    private static final float SP2H2_NH_DISTANCE = 1.0f;
    private static final float SP2H1_CH_DISTANCE = 1.07f;
    private static final float SP2H1_NH_DISTANCE = 0.976f;
    private static final float SPH1_OH_DISTANCE = 0.96f;
    private static final float SPH1_SH_DISTANCE = 1.334f;
    private static final float SPH1_NH_DISTANCE = 1.0f;
    private static final float PEP_PLANE_NH_DISTANCE = 0.997f;
    /**
     * Bond angle constants from CHARMM22 force field.
     */
    private Map<String, Float> HBondAngles;
    /**
     * Currently processed frame of structure.
     */
    private int frame;
    /**
     * Added atoms.
     */
    private List<Atom> addedAtoms = new ArrayList<>();

    /**
     * Creates new {@code HydrogenComputation} instance.
     */
    public HydrogenComputation() {
        frame = 0;
        spH1Hydrogens = new ArrayList<>();
        HBondAngles = Chemistry.getHBondsAngles();
    }

    public static void addHydrogensToStructure(List<Structure> structures) {
        structures.forEach(s -> {
            new HydrogenComputation().addHydrogensToStructure(s);
        });
    }

    /**
     * Goes through residues of given structure and lets hydrogen atoms
     * positions to be computed in case of amino acid residues. In case of
     * histidine, residue is checked for its protonation settings and hydrogens
     * computed due to protonation.
     *
     * @param structure target structure
     */
    public void addHydrogensToStructure(Structure structure) {
        addedAtoms.clear();
        
        structure.getResidues().forEach(this::addHydrogensToResidue);

        addHydrogensToNTerms(structure);
        //optimizeSPH1HydrogenPositions();

        if (structure.isDynamic()) {
            for (int i = 1; i < structure.getSnapshotCount(); i++) {
                spH1Hydrogens.clear();
                frame++;

                for (Residue r : structure.getResidues()) {
                    addHydrogensToResidue(r, i);
                }

                addHydrogensToNTerms(structure);
                //optimizeSPH1HydrogenPositions();
            }
        }
    }

    public List<Atom> getAddedAtoms() {
        return addedAtoms;
    }

    /**
     * Adds missing hydrogens to N-terminus in every residue chain in structure.
     * <p>
     * <b>Warning:</b> This method adds hydrogens only for a frame which is
     * current according to internal variable {@code frame}.
     * <p>
     * TODO check sequence information if available
     *
     * @param structure structure with missing N-terminus hydrogens
     */
    public void addHydrogensToNTerms(Structure structure) {
        structure.getChains().stream()
                .map(ch -> ch.findNTermResidue())
                .filter(nt -> nt.isPresent())
                .forEach((nt) -> caseNTerminus(nt.get()));
    }

    /**
     * Adds missing oxygen to C-terminus in every residue chain in structure.
     * <p>
     * TODO move to termini fixing code
     *
     * @param structure Structure with missing C-terminus oxygens
     */
    public void addOxygensToCTerms(Structure structure) {
        for (Chain chain : structure.getChains()) {
            if (chain.hasNoAminoAcidResidue()) {
                break;
            }

            Residue resCTerm = IntStreamEx.ofIndices(chain.getResidues())
                    .map(i -> chain.getResidues().size() - i - 1)
                    .mapToObj(i -> chain.getResidues().get(i))
                    .filter(r -> r.isAminoAcid())
                    .findFirst().orElse(null);
            
            if (resCTerm != null && resCTerm.findAtom("OXT") == null) {
                frame = 0; // defensive programming
                caseCTerminus(resCTerm);
                
                if (structure.isDynamic()) {
                    for (int i = 1; i < structure.getSnapshotCount(); i++) {
                        frame++;
                        caseCTerminus(resCTerm);
                    }
                }
            }
        }
    }

    private void addHydrogensToResidue(Residue residue) {
        addHydrogensToResidue(residue, 0);
    }
    
    /**
     * Checks whether residue is an amino acid and then with proper HAAD methods
     * computes positions of hydrogens and adds them to residue.
     *
     * @param residue residue for which H-atoms will be added
     * @param frame snapshot
     */
    public void addHydrogensToResidue(Residue residue, int frame) {
        if (residue.isSolvent()) {
            return;
        }
        
        this.frame = frame;

        if (residue.getIdentifier().equals("LEU")) {
            Atom CB = residue.findAtom("CB");
            Atom CG = residue.findAtom("CG");
            Atom CD1 = residue.findAtom("CD1");
            Atom CD2 = residue.findAtom("CD2");
            Atom CA = residue.findAtom("CA");
            Atom C = residue.findAtom("C");
            Atom N = residue.findAtom("N");

            casePeptidePlane(CA, N);
            caseSP3H3(CB, CG, CD2);
            caseSP3H3(CB, CG, CD1);
            caseSP3H2(CA, CB, CG);
            caseSP3H1(CD2, CG, CB, CD1);
            caseSP3H1(C, CA, CB, N);
            return;
        }

        if (residue.getIdentifier().equals("ALA")) {
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");
            Atom CB = residue.findAtom("CB");

            casePeptidePlane(CA, N);
            caseSP3H3(C, CA, CB);
            caseSP3H1(C, CA, CB, N);
            return;
        }

        if (residue.getIdentifier().equals("PRO")) {
            Atom CB = residue.findAtom("CB");
            Atom CD = residue.findAtom("CD");
            Atom CG = residue.findAtom("CG");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            caseSP3H2(CA, CB, CG);
            caseSP3H2(CB, CG, CD);
            caseSP3H2(CG, CD, N);
            caseSP3H1(C, CA, CB, N);
            return;
        }

        if (residue.getIdentifier().equals("PHE")) {
            Atom CD2 = residue.findAtom("CD2");
            Atom CZ = residue.findAtom("CZ");
            Atom CD1 = residue.findAtom("CD1");
            Atom CG = residue.findAtom("CG");
            Atom CB = residue.findAtom("CB");
            Atom CE1 = residue.findAtom("CE1");
            Atom CE2 = residue.findAtom("CE2");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP3H2(CA, CB, CG);
            caseSP3H1(C, CA, CB, N);
            caseSP2H1(CE2, CZ, CE1);
            caseSP2H1(CD2, CE2, CZ);
            caseSP2H1(CD1, CE1, CZ);
            caseSP2H1(CG, CD2, CE2);
            caseSP2H1(CG, CD1, CE1);
            return;
        }

        if (residue.getIdentifier().equals("THR")) {
            Atom CB = residue.findAtom("CB");
            Atom OG1 = residue.findAtom("OG1");
            Atom CG2 = residue.findAtom("CG2");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP3H3(CA, CB, CG2);
            caseSP3H1(C, CA, CB, N);
            caseSP3H1(CA, CB, CG2, OG1);
            caseSPH1(CA, CB, OG1);
            return;
        }

        if (residue.getIdentifier().equals("GLY")) {
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP3H2(C, CA, N);
            return;
        }

        if (residue.getIdentifier().equals("VAL")) {
            Atom CB = residue.findAtom("CB");
            Atom CG1 = residue.findAtom("CG1");
            Atom CG2 = residue.findAtom("CG2");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP3H3(CA, CB, CG1);
            caseSP3H3(CA, CB, CG2);
            caseSP3H1(C, CA, CB, N);
            caseSP3H1(CA, CB, CG1, CG2);
            return;
        }

        if (residue.getIdentifier().equals("ILE")) {
            Atom CB = residue.findAtom("CB");
            Atom CG1 = residue.findAtom("CG1");
            Atom CG2 = residue.findAtom("CG2");
            Atom CD1 = residue.findAtom("CD1");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP3H3(CB, CG1, CD1);
            caseSP3H3(CA, CB, CG2);
            caseSP3H2(CB, CG1, CD1);
            caseSP3H1(C, CA, CB, N);
            caseSP3H1(CA, CB, CG1, CG2);
            return;
        }

        if (residue.getIdentifier().equals("SER")) {
            Atom CB = residue.findAtom("CB");
            Atom OG = residue.findAtom("OG");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP3H1(C, CA, CB, N);
            caseSP3H2(CA, CB, OG);
            caseSPH1(CA, CB, OG);
            return;
        }

        if (residue.getIdentifier().equals("MET")) {
            Atom CB = residue.findAtom("CB");
            Atom CG = residue.findAtom("CG");
            Atom CE = residue.findAtom("CE");
            Atom SD = residue.findAtom("SD");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP3H3(CG, SD, CE);
            caseSP3H1(C, CA, CB, N);
            caseSP3H2(CA, CB, CG);
            caseSP3H2(CB, CG, SD);
            return;
        }

        if (residue.getIdentifier().equals("ASN")) {
            Atom CB = residue.findAtom("CB");
            Atom CG = residue.findAtom("CG");
            Atom OD1 = residue.findAtom("OD1");
            Atom ND2 = residue.findAtom("ND2");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP3H1(C, CA, CB, N);
            caseSP3H2(CA, CB, CG);
            caseSP2H2(OD1, CG, ND2);
            return;
        }

        if (residue.getIdentifier().equals("GLN")) {
            Atom CD = residue.findAtom("CD");
            Atom OE1 = residue.findAtom("OE1");
            Atom NE2 = residue.findAtom("NE2");
            Atom CG = residue.findAtom("CG");
            Atom CB = residue.findAtom("CB");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP2H2(OE1, CD, NE2);
            caseSP3H2(CB, CG, CD);
            caseSP3H2(CA, CB, CG);
            caseSP3H1(C, CA, CB, N);
            return;
        }

        if (residue.getIdentifier().equals("TRP")) {
            Atom CD2 = residue.findAtom("CD2");
            Atom CZ2 = residue.findAtom("CZ2");
            Atom CD1 = residue.findAtom("CD1");
            Atom CG = residue.findAtom("CG");
            Atom CB = residue.findAtom("CB");
            Atom NE1 = residue.findAtom("NE1");
            Atom CZ3 = residue.findAtom("CZ3");
            Atom CE2 = residue.findAtom("CE2");
            Atom CE3 = residue.findAtom("CE3");
            Atom CH2 = residue.findAtom("CH2");
            Atom CA = residue.findAtom("CA");
            Atom N = residue.findAtom("N");
            Atom C = residue.findAtom("C");

            casePeptidePlane(CA, N);
            caseSP2H1(CE2, NE1, CD1);
            caseSP2H1(CD2, CE3, CZ3);
            caseSP2H1(CE3, CZ3, CH2);
            caseSP2H1(CH2, CZ2, CE2);
            caseSP2H1(CZ3, CH2, CZ2);
            caseSP2H1(NE1, CD1, CG);
            caseSP3H2(CA, CB, CG);
            caseSP3H1(C, CA, CB, N);
            return;
        }

        /* Adding hydrogens to residues with various protonation states */
        if (residue.getIdentifier().startsWith("CY")) {
            addHydrogensToCysResidue(residue);
        }

        if (residue.getIdentifier().startsWith("HI")) {
            addHydrogensToHisResidue(residue);
        }

        if (residue.getIdentifier().startsWith("AS")) {
            addHydrogensToAspResidue(residue);
        }

        if (residue.getIdentifier().startsWith("GL")) {
            addHydrogensToGluResidue(residue);
        }

        if (residue.getIdentifier().startsWith("LY")) {
            addHydrogensToLysResidue(residue);
        }

        if (residue.getIdentifier().startsWith("TY")) {
            addHydrogensToTyrResidue(residue);
        }

        if (residue.getIdentifier().startsWith("AR")) {
            addHydrogensToArgResidue(residue);
        }
    }

    /**
     * Adds hydrogens to Arginine.
     *
     * @param arginine Arginine residue
     */
    private void addHydrogensToArgResidue(Residue arginine) {
        Atom CD = arginine.findAtom("CD");
        Atom CZ = arginine.findAtom("CZ");
        Atom NE = arginine.findAtom("NE");
        Atom CG = arginine.findAtom("CG");
        Atom CB = arginine.findAtom("CB");
        Atom NH1 = arginine.findAtom("NH1");
        Atom NH2 = arginine.findAtom("NH2");
        Atom CA = arginine.findAtom("CA");
        Atom N = arginine.findAtom("N");
        Atom C = arginine.findAtom("C");

        casePeptidePlane(CA, N);
        caseSP3H2(CG, CD, NE);
        caseSP3H2(CB, CG, CD);
        caseSP3H2(CA, CB, CG);
        caseSP3H1(C, CA, CB, N);
        caseSP2H2(NE, CZ, NH1);
        caseSP2H1(CD, NE, CZ);

        if (arginine.getIdentifier().equals("ARG")) {
            caseSP2H2(NE, CZ, NH2);
        } else {
            caseSPH1(NE, CZ, NH2);
        }
    }

    /**
     * Adds hydrogens to Tyrosine.
     *
     * @param tyrosine Tyrosine residue
     */
    private void addHydrogensToTyrResidue(Residue tyrosine) {
        Atom CB = tyrosine.findAtom("CB");
        Atom CD1 = tyrosine.findAtom("CD1");
        Atom CD2 = tyrosine.findAtom("CD2");
        Atom CZ = tyrosine.findAtom("CZ");
        Atom CE2 = tyrosine.findAtom("CE2");
        Atom CA = tyrosine.findAtom("CA");
        Atom N = tyrosine.findAtom("N");
        Atom C = tyrosine.findAtom("C");
        Atom CE1 = tyrosine.findAtom("CE1");
        Atom OH = tyrosine.findAtom("OH");
        Atom CG = tyrosine.findAtom("CG");

        casePeptidePlane(CA, N);
        caseSP2H1(CG, CD1, CE1);
        caseSP2H1(CG, CD2, CE2);
        caseSP2H1(CD1, CE1, CZ);
        caseSP2H1(CD2, CE2, CZ);
        caseSP3H2(CA, CB, CG);
        caseSP3H1(C, CA, CB, N);

        if (tyrosine.getIdentifier().equals("TYR")) {
            caseSPH1(CE2, CZ, OH);
        }
    }

    /**
     * Adds hydrogens to Cysteine.
     *
     * @param cysteine Cysteine residue
     */
    private void addHydrogensToCysResidue(Residue cysteine) {
        Atom CB = cysteine.findAtom("CB");
        Atom SG = cysteine.findAtom("SG");
        Atom CA = cysteine.findAtom("CA");
        Atom N = cysteine.findAtom("N");
        Atom C = cysteine.findAtom("C");

        casePeptidePlane(CA, N);
        caseSP3H1(C, CA, CB, N);
        caseSP3H2(CA, CB, SG);

        if (cysteine.getIdentifier().equals("CYS")) {
            caseSPH1(CA, CB, SG);
        }
    }

    /**
     * Adds hydrogens to Lysine.
     *
     * @param lysine Lysine residue
     */
    private void addHydrogensToLysResidue(Residue lysine) {
        Atom CB = lysine.findAtom("CB");
        Atom CG = lysine.findAtom("CG");
        Atom CE = lysine.findAtom("CE");
        Atom CD = lysine.findAtom("CD");
        Atom NZ = lysine.findAtom("NZ");
        Atom CA = lysine.findAtom("CA");
        Atom N = lysine.findAtom("N");
        Atom C = lysine.findAtom("C");

        casePeptidePlane(CA, N);
        caseSP3H1(C, CA, CB, N);
        caseSP3H2(CA, CB, CG);
        caseSP3H2(CB, CG, CD);
        caseSP3H2(CG, CD, CE);
        caseSP3H2(CD, CE, NZ);

        if (lysine.getIdentifier().equals("LYS")) {
            caseSP3H3(CD, CE, NZ);
        } else {
            caseSP2H2(CD, CE, NZ);
        }
    }

    /**
     * Adds hydrogens to Glutamic acid.
     *
     * @param glutamicAcid Glutamic acid residue
     */
    private void addHydrogensToGluResidue(Residue glutamicAcid) {
        Atom CB = glutamicAcid.findAtom("CB");
        Atom CG = glutamicAcid.findAtom("CG");
        Atom CD = glutamicAcid.findAtom("CD");
        Atom OE2 = glutamicAcid.findAtom("OE2");
        Atom CA = glutamicAcid.findAtom("CA");
        Atom N = glutamicAcid.findAtom("N");
        Atom C = glutamicAcid.findAtom("C");

        casePeptidePlane(CA, N);
        caseSP3H2(CA, CB, CG);
        caseSP3H2(CB, CG, CD);
        caseSP3H1(C, CA, CB, N);

        if (glutamicAcid.getIdentifier().equals("GLH")) {
            caseSPH1(CG, CD, OE2);
        }
    }

    /**
     * Adds hydrogens to Asparatic acid.
     *
     * @param asparaticAcid Asparatic acid residue
     */
    private void addHydrogensToAspResidue(Residue asparaticAcid) {
        Atom CB = asparaticAcid.findAtom("CB");
        Atom CG = asparaticAcid.findAtom("CG");
        Atom OD2 = asparaticAcid.findAtom("OD2");
        Atom CA = asparaticAcid.findAtom("CA");
        Atom N = asparaticAcid.findAtom("N");
        Atom C = asparaticAcid.findAtom("C");

        casePeptidePlane(CA, N);
        caseSP3H2(CA, CB, CG);
        caseSP3H1(C, CA, CB, N);

        if (asparaticAcid.getIdentifier().equals("ASH")) {
            caseSPH1(CB, CG, OD2);
        }
    }

    /**
     * Adds hydrogens to Histidine.
     *
     * @param histidine Histidine residue
     */
    private void addHydrogensToHisResidue(Residue histidine) {
        Atom CB = histidine.findAtom("CB");
        Atom CG = histidine.findAtom("CG");
        Atom CD2 = histidine.findAtom("CD2");
        Atom ND1 = histidine.findAtom("ND1");
        Atom CE1 = histidine.findAtom("CE1");
        Atom CA = histidine.findAtom("CA");
        Atom N = histidine.findAtom("N");
        Atom C = histidine.findAtom("C");
        Atom NE2 = histidine.findAtom("NE2");

        casePeptidePlane(CA, N);
        caseSP3H1(C, CA, CB, N);
        caseSP3H2(CA, CB, CG);
        caseSP2H1(CG, CD2, NE2);
        caseSP2H1(ND1, CE1, NE2);

        if (histidine.getIdentifier().equals("HIS")
                || histidine.getIdentifier().equals("HIE")) {
            caseSP2H1(CD2, NE2, CE1);
        }

        if (histidine.getIdentifier().equals("HID")) {
            caseSP2H1(CG, ND1, CE1);
        }

        if (histidine.getIdentifier().equals("HIP")) {
            caseSP2H1(CD2, NE2, CE1);
            caseSP2H1(CG, ND1, CE1);
        }
    }

    private void caseSP3H3(Atom stagger, Atom vertex, Atom atomCenter) {
        caseSP3H3(stagger, vertex, atomCenter, null);
    }
    
    /**
     * Computes positions of missing hydrogen atoms in orbital sp3. Hydrogens
     * are placed to tetrahedron geometry. Atom {@code vertex} is tetrahedron vertex
     * connected with other atoms in residue. Hydrogens are missing vertexes.
     * Atom {@code atomCenter} is in the center of tetrahedron. Hbond angle in
     * CHARMM22 for this orbital is defined as vertex-atomCenter-hydrogen.
     *
     * @param stagger Atom defining staggered position of orbital sp3
     * @param vertex Tetrahedron vertex atom
     * @param atomCenter Atom with missing three hydrogens
     * @param hydrogenName Hydrogen atom name, Hx but not HNx in case of N-term
     */
    private void caseSP3H3(Atom stagger, Atom vertex, Atom atomCenter, String hydrogenName) {
        if (stagger == null || vertex == null || atomCenter == null) {
            return;
        }

        if (hasHydrogens(atomCenter, 3)) {
            // do not add hydrogens to protonated atom
            renameHydrogens(atomCenter, hydrogenName);
            return;
        }
        
        // picking up missing Hbond angle and length
        float bondAngle = HBondAngles.get(atomCenter.getResidue().getIdentifier()
                + "_" + vertex.getName() + "_" + atomCenter.getName() + "_H");
        float bondLength;
        if (atomCenter.getName().contains("C")) {
            bondLength = SP3H3_CH_DISTANCE;
        } else {
            bondLength = SP3H3_NH_DISTANCE;
        }

        // rotating existing position to proper Hbond angle, optimizing length
        Vector3f vectorA = translateVector(stagger.getPosition(frame), vertex.getPosition(frame));
        Vector3f vectorB = translateVector(vertex.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f rotateAxis = new Vector3f();
        rotateAxis.cross(vectorA, vectorB);
        rotateAxis.normalize();

        Vector3f h = rotateVector(calculateRotationMatrix(rotateAxis, bondAngle), vectorB);
        h = optimizeVectorLength(h, bondLength);

        // change rotate axis, position will be rotated around tetraedr base
        rotateAxis = vectorB;
        rotateAxis.normalize();

        // getting positions of hydrogens (tetraedr vertexes -- h, h1 and h2)
        // positions are moved "-atomCenter.Position"
        Vector3f h1 = rotateVector(calculateRotationMatrix(rotateAxis, 120.0f), h);
        Vector3f h2 = rotateVector(calculateRotationMatrix(rotateAxis, 240.0f), h);

        Vector3f translationBack = new Vector3f(atomCenter.getPosition(frame));
        translationBack.negate();

        // moving positions back to residue geometry
        Vector3f positionH1 = translateVector(h, translationBack);
        Vector3f positionH2 = translateVector(h1, translationBack);
        Vector3f positionH3 = translateVector(h2, translationBack);
        
        addMissingHydrogens(atomCenter, hydrogenName, positionH1, positionH2, positionH3);
        
        // generating hydrogen CHARMM22 names and adding them to residue
//        addHydrogenAtom(positionH1, atomCenter, hydrogenName + "1", false);
//        addHydrogenAtom(positionH2, atomCenter, hydrogenName + "2", false);
//        addHydrogenAtom(positionH3, atomCenter, hydrogenName + "3", false);
    }

    /**
     * Computes position of missing hydrogen atoms in orbital sp3. Hydrogen
     * positions are missing vertexes of tetrahedron formed with vertex
     * andvertexBase. Hbond angle in CHARMM22 is defined as
     * vertex-atomCenter-hydrogen.
     *
     * @param vertex Atom at tetrahedron vertex position connected to other atoms in
     * residue
     * @param atomCenter Atom with missing hydrogen
     * @param vertexBase One of tetrahedron base vertexes
     */
    private void caseSP3H2(Atom vertex, Atom atomCenter, Atom vertexBase) {
        caseSP3H2(vertex, atomCenter, vertexBase, null);
    }
    
    /**
     * Computes position of missing hydrogen atoms in orbital sp3. Hydrogen
     * positions are missing vertices of tetrahedron formed with {@code vertex}
     * and {@code vertexBase}. H-bond angle in CHARMM22 is defined as
     * vertex-atomCenter-hydrogen.
     *
     * @param vertex Atom at tetrahedron vertex position connected to other
     *   atoms in residue
     * @param atomCenter Atom with missing hydrogen
     * @param vertexBase One of tetrahedron base vertexes
     * @param hydrogenName Hydrogen atom name, Hx but not HNx in case of N-term
     */
    private void caseSP3H2(Atom vertex, Atom atomCenter, Atom vertexBase, String hydrogenName) {
        if (vertexBase == null || vertex == null || atomCenter == null) {
            return;
        }
        
        if (hasHydrogens(atomCenter, 2)) {
            // do not add hydrogens to protonated atom
            renameHydrogens(atomCenter, hydrogenName);
            return;
        }

        // picking up missing Hbond angle and length
        float bondAngle = HBondAngles.get(atomCenter.getResidue().getIdentifier()
                + "_" + vertex.getName() + "_" + atomCenter.getName() + "_H");
        float bondLength;
        if (atomCenter.getName().contains("C")) {
            bondLength = SP3H2_CH_DISTANCE;
        } else {
            bondLength = SP3H2_NH_DISTANCE;
        }

        // rotating bond to proper Hbond angle, optimizing length
        Vector3f vectorA = translateVector(vertex.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f vectorB = translateVector(vertexBase.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f rotateAxis = new Vector3f();
        rotateAxis.cross(vectorA, vectorB);
        rotateAxis.normalize();

        Vector3f h = rotateVector(calculateRotationMatrix(rotateAxis, bondAngle), vectorA);
        h = optimizeVectorLength(h, bondLength);

        // change rotate axis, position will be rotated around tetraedr base
        rotateAxis = vectorA;
        rotateAxis.normalize();

        // getting two positions of hydrogens (tetraedr vertexes)
        // (moved "-atomCenter.Position")
        h = rotateVector(calculateRotationMatrix(rotateAxis, 120.0f), h);
        Vector3f h1 = rotateVector(calculateRotationMatrix(rotateAxis, 120.0f), h);

        Vector3f translationBack = new Vector3f(atomCenter.getPosition(frame));
        translationBack.negate();

        // moving back to residue geometry
        Vector3f positionH1 = translateVector(h, translationBack);
        Vector3f positionH2 = translateVector(h1, translationBack);

        addMissingHydrogens(atomCenter, hydrogenName, positionH1, positionH2);
        
        // generating names and adding hydrogens to residue
//        if (hydrogenName == null) {
//            hydrogenName = getHydrogenAtomName(atomCenter);
//        }
//        
//        addHydrogenAtom(positionH2, atomCenter, hydrogenName + "1", false);
//        addHydrogenAtom(positionH1, atomCenter, hydrogenName + "2", false);
    }

    /**
     * Computes position of one missing hydrogen atom in orbital sp3. Hydrogen
     * position is missing vertex of tetraedr formed by vertex, vertexBase and
     * vertexBaseColision atoms. Hbond angle in CHARMM22 is defined as
     * vertex-atomCenter-hydrogen.
     *
     * @param vertex Atom at tetraedr vertex position conected to other atoms in
     *   residue
     * @param atomCenter Atom with missing hydrogen
     * @param vertexBase One of tetraedr base vertexes
     * @param vertexBaseColision One of tetraedr base vertexes
     */
    private void caseSP3H1(Atom vertex, Atom atomCenter, Atom vertexBase,
            Atom vertexBaseColision) {
        
        if (vertexBase == null || vertex == null || atomCenter == null
                || vertexBaseColision == null) {
            return;
        }

        // generate name with respect to atomCenter and adding hydrogen atom
        String hydrogenName = getHydrogenAtomName(atomCenter);
        
        if (hasHydrogens(atomCenter, 1)) {
            // do not add hydrogens to protonated atom
            renameHydrogens(atomCenter, hydrogenName);
            return;
        }
        
        // picking up missing Hbond angle and length
        float bondAngle = HBondAngles.get(atomCenter.getResidue().getIdentifier()
                + "_" + vertex.getName() + "_" + atomCenter.getName() + "_H");
        float bondLength = SP3H1_CH_DISTANCE;

        // rotating bond to proper Hbond angle, optimizing length
        Vector3f vectorA = translateVector(vertex.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f vectorB = translateVector(vertexBase.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f rotateAxis = new Vector3f();
        rotateAxis.cross(vectorA, vectorB);
        rotateAxis.normalize();

        Vector3f h = rotateVector(calculateRotationMatrix(rotateAxis, bondAngle), vectorA);
        h = optimizeVectorLength(h, bondLength);

        // change rotate axis, position will be rotated around tetraedr base
        rotateAxis = vectorA;
        rotateAxis.normalize();

        // getting two possible hydrogen positions (moved "-atomCenter.Position")
        Vector3f possibleH1 = rotateVector(calculateRotationMatrix(rotateAxis, 120.0f), h);
        Vector3f possibleH2 = rotateVector(calculateRotationMatrix(rotateAxis, 240.0f), h);

        Vector3f translationBack = new Vector3f(atomCenter.getPosition(frame));
        translationBack.negate();

        // moving positions back to residue and picking up non-colliding one
        possibleH1 = translateVector(possibleH1, translationBack);
        possibleH2 = translateVector(possibleH2, translationBack);

        Vector3f positionH;
        if (getAtomsDistance(vertexBaseColision.getPosition(frame), possibleH1)
                > getAtomsDistance(vertexBaseColision.getPosition(frame), possibleH2)) {
            positionH = possibleH1;
        } else {
            positionH = possibleH2;
        }

        addHydrogenAtom(positionH, atomCenter, hydrogenName, false);
    }

    /**
     * Computes position of missing hydrogen atoms in orbital sp2. Hydrogen
     * positions are missing vertexes of 'equilateral' triangle formed with atom
     * vertex. Hbond angle in CHARMM22 is defined as vertex-atomCenter-hydrogen.
     *
     * @param vertexTrans Atom defining transposition of hydrogens
     * @param vertex Only known trinagle vertex
     * @param atomCenter Nitrogen with missing hydrogen atoms
     */
    private void caseSP2H2(Atom vertexTrans, Atom vertex, Atom atomCenter) {
        if (vertexTrans == null || vertex == null || atomCenter == null) {
            return;
        }
        
        // generate names with respect to atomCenter and adding hydrogen atoms
        String hydrogenName = getHydrogenAtomName(atomCenter);
        
        if (hasHydrogens(atomCenter, 2)) {
            // do not add hydrogens to protonated atom
            renameHydrogens(atomCenter, hydrogenName);
            return;
        }

        // picking up missing Hbond angles and length
        float bondAngleA = HBondAngles.get(atomCenter.getResidue().getIdentifier()
                + "_" + vertex.getName() + "_" + atomCenter.getName() + "_H1");
        float bondAngleB = HBondAngles.get(atomCenter.getResidue().getIdentifier()
                + "_" + vertex.getName() + "_" + atomCenter.getName() + "_H2");
        float bondLength = SP2H2_NH_DISTANCE;

        // getting plane defined by triangle and atom vertexTrans
        Vector3f vectorA = translateVector(vertex.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f vectorB = translateVector(vertexTrans.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f rotateAxis = new Vector3f();
        rotateAxis.cross(vectorA, vectorB);
        rotateAxis.normalize();

        // computing and optimizing H positions (moved "-atomCenter.Position")
        Vector3f positionH1 = rotateVector(calculateRotationMatrix(rotateAxis,
                Math.max(bondAngleA, bondAngleB)), vectorA);
        Vector3f positionH2 = rotateVector(calculateRotationMatrix(rotateAxis,
                -Math.min(bondAngleA, bondAngleB)), vectorA);

        positionH1 = optimizeVectorLength(positionH1, bondLength);
        positionH2 = optimizeVectorLength(positionH2, bondLength);

        Vector3f translationBack = new Vector3f(atomCenter.getPosition(frame));
        translationBack.negate();

        // moving computed positions to residue
        positionH1 = translateVector(positionH1, translationBack);
        positionH2 = translateVector(positionH2, translationBack);

        addMissingHydrogens(atomCenter, hydrogenName, positionH1, positionH2);
        
//        addHydrogenAtom(positionH2, atomCenter, atomName + "1", false);
//        addHydrogenAtom(positionH1, atomCenter, atomName + "2", false);
    }

    /**
     * Computes position of one missing hydrogen atom in orbital sp2. Hydrogen
     * position is missing vertex of 'equilateral' triangle formed by atoms
     * vertex and vertexPlane in space. Hbond angle in CHARMM22 is defined as
     * vertex-atomCenter-hydrogen.
     *
     * @param vertexPlane One of triangle vertexes
     * @param vertex One of triangle vertexes
     * @param atomCenter Atom with missing sp2H1 hydrogen
     */
    private void caseSP2H1(Atom vertex, Atom atomCenter, Atom vertexPlane) {
        if (vertexPlane == null || vertex == null || atomCenter == null) {
            return;
        }

        // generate name with respect to atomCenter and adding hydrogen atom
        String hydrogenName = getHydrogenAtomName(atomCenter);
        
        if (hasHydrogens(atomCenter, 1)) {
            // do not add hydrogens to protonated atom
            renameHydrogens(atomCenter, hydrogenName);
            return;
        }
        
        // picking up missing Hbond angle and length
        float bondAngle = HBondAngles.get(atomCenter.getResidue().getIdentifier()
                + "_" + vertex.getName() + "_" + atomCenter.getName() + "_H");
        float bondLength;
        if (atomCenter.getName().contains("C")) {
            bondLength = SP2H1_CH_DISTANCE;
        } else {
            bondLength = SP2H1_NH_DISTANCE;
        }

        // getting plane defined by triangle
        Vector3f vectorA = translateVector(vertex.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f vectorB = translateVector(vertexPlane.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f rotateAxis = new Vector3f();
        rotateAxis.cross(vectorA, vectorB);
        rotateAxis.normalize();

        // getting two possible hydrogen positions (moved "-atomCenter.Position")
        vectorA = optimizeVectorLength(vectorA, bondLength);
        Vector3f possibleH1 = rotateVector(calculateRotationMatrix(rotateAxis, bondAngle), vectorA);
        Vector3f possibleH2 = rotateVector(calculateRotationMatrix(rotateAxis, -bondAngle), vectorA);

        Vector3f translationBack = new Vector3f(-atomCenter.getPosition(frame).x,
                -atomCenter.getPosition(frame).y,
                -atomCenter.getPosition(frame).z);

        // moving computed positions to residue
        possibleH1 = translateVector(possibleH1, translationBack);
        possibleH2 = translateVector(possibleH2, translationBack);

        // picking up residue non-colliding position
        Vector3f positionH;
        if (getAtomsDistance(vertexPlane.getPosition(frame), possibleH1)
                > getAtomsDistance(vertexPlane.getPosition(frame), possibleH2)) {
            positionH = possibleH1;
        } else {
            positionH = possibleH2;
        }

        addHydrogenAtom(positionH, atomCenter, hydrogenName, false);
    }

    /**
     * Computes position of missing hydrogen atom in orbital sp. Hbond angle in
     * CHARMM22 is defined as vertex-atomCenter-hydrogen.
     *
     * @param vertexPlane Atom defining trans position of missing hydrogen
     * @param vertex Atom adjacent to atomCenter
     * @param atomCenter Atom with missing spH1 hydrogen
     */
    private void caseSPH1(Atom vertexPlane, Atom vertex, Atom atomCenter) {
        if (vertexPlane == null || vertex == null || atomCenter == null) {
            return;
        }
        
        // generate name with respect to atomCenter and adding hydrogen atom
        String hydrogenName = getHydrogenAtomName(atomCenter);
        
        if (hasHydrogens(atomCenter, 1)) {
            // do not add hydrogens to protonated atom
            renameHydrogens(atomCenter, hydrogenName);
            return;
        }

        // picking up missing Hbond angle and length
        float bondAngle = HBondAngles.get(atomCenter.getResidue().getIdentifier()
                + "_" + vertex.getName() + "_" + atomCenter.getName() + "_H");
        float bondLength;
        if (atomCenter.getName().contains("O")) {
            bondLength = SPH1_OH_DISTANCE;
        } else if (atomCenter.getName().contains("S")) {
            bondLength = SPH1_SH_DISTANCE;
        } else {
            bondLength = SPH1_NH_DISTANCE;
        }

        // getting plane of initial trans position of hydrogen
        Vector3f vectorA = translateVector(vertexPlane.getPosition(frame), vertex.getPosition(frame));
        Vector3f vectorB = translateVector(vertex.getPosition(frame), atomCenter.getPosition(frame));
        Vector3f rotateAxis = new Vector3f();
        rotateAxis.cross(vectorA, vectorB);
        rotateAxis.normalize();

        // getting position of Hbond (Hbond si moved "-atomCenter.Position")
        Vector3f h = rotateVector(calculateRotationMatrix(rotateAxis, bondAngle), vectorB);
        h = optimizeVectorLength(h, bondLength);

        // moving computed hydrogen position to residue
        Vector3f translationBack = new Vector3f(-atomCenter.getPosition(frame).x,
                -atomCenter.getPosition(frame).y,
                -atomCenter.getPosition(frame).z);
        Vector3f position = translateVector(h, translationBack);

        addHydrogenAtom(position, atomCenter, hydrogenName, true);
    }

    /**
     * Computes position of missing hydrogen atom in the planar peptide bond of
     * two adjacent residues.
     *
     * @param CA Alfa carbon atom adjacent to nitrogen atom
     * @param N Nitrogen atom missing hydrogen atom
     */
    private void casePeptidePlane(Atom CA, Atom N) {
        if (CA == null || N == null) {
            return;
        }

        if (hasHydrogens(N, 1)) {
            // do not add hydrogens to protonated atom
            renameHydrogens(N, "H");
            return;
        }
        
        // find N-term = first amino acid
        Residue NTerm = N.getChain().getResidues().stream()
                .filter(r -> r.isAminoAcid())
                .findFirst().get();
        if (N.getResidue().equals(NTerm)) {
            // do not add hydrogen to N-term, will be handled elsewhere
            return;
        }
        
        // getting previous amino acid
        int index = Collections.binarySearch(N.getChain().getResidues(), N.getResidue());
        
        Residue prev = N.getChain().getResidues().get(index - 1);
        if (prev.getSequenceNumber() != N.getResidue().getSequenceNumber() - 1) {
            // coordinates are missing or residue removed
            return;
        }
        
        Atom C = prev.findAtom("C"); // for getting normal vector

        // getting two vectors in plane for cross product
        Vector3f translatedVector = translateVector(CA.getPosition(frame), N.getPosition(frame));
        Vector3f planeVector = translateVector(N.getPosition(frame), C.getPosition(frame));

        Vector3f rotateAxis = new Vector3f();
        rotateAxis.cross(planeVector, translatedVector);
        rotateAxis.normalize();

        // finding proper angle from CHARMM22
        float bondAngle = HBondAngles.get(N.getResidue().getIdentifier() + "_CA_N_H");
        // getting two possible positions of hydrogen
        Vector3f possibleH1 = rotateVector(calculateRotationMatrix(rotateAxis, bondAngle), translatedVector);
        Vector3f possibleH2 = rotateVector(calculateRotationMatrix(rotateAxis, -bondAngle), translatedVector);
        // setting correct bond length
        possibleH1 = optimizeVectorLength(possibleH1, PEP_PLANE_NH_DISTANCE);
        possibleH2 = optimizeVectorLength(possibleH2, PEP_PLANE_NH_DISTANCE);

        // translating vectors back
        Vector3f translationBack = new Vector3f(-N.getPosition(frame).x,
                -N.getPosition(frame).y,
                -N.getPosition(frame).z);
        possibleH1 = translateVector(possibleH1, translationBack);
        possibleH2 = translateVector(possibleH2, translationBack);

        // deciding which position is correct and adding hydrogen
        if (getAtomsDistance(possibleH1, C.getPosition(frame))
                >= getAtomsDistance(possibleH2, C.getPosition(frame))) {
            addHydrogenAtom(possibleH1, N, "H", false);
        } else {
            addHydrogenAtom(possibleH2, N, "H", false);
        }
    }

    /**
     * Gets N terminus residue in chain and adds hydrogens on nitrogen.
     *
     * @param residue First residue in chain, contains N terminus
     */
    public void caseNTerminus(Residue residue) {
        Atom CA = residue.findAtom("CA");
        Atom N = residue.findAtom("N");
        Atom CD = residue.findAtom("CD");
        Atom C = residue.findAtom("C");

        if (residue.getIdentifier().equals("PRO")) {
            caseSP3H2(CA, N, CD, "H");
        } else {
            caseSP3H3(C, CA, N, "H");
        }
    }

    /**
     * Gets C terminus residue and adds missing oxygen to atom C.
     *
     * @param residue Last residue in the chain, contains C terminus
     */
    public void caseCTerminus(Residue residue) {
        Atom CA = residue.findAtom("CA");
        Atom C = residue.findAtom("C");
        Atom O = residue.findAtom("O");

        if (CA == null || C == null || O == null) {
            return;
        }

        // prerating two vectors for getting rotate axis
        // translatedVector will be rotated
        Vector3f translatedVector = translateVector(O.getPosition(frame), C.getPosition(frame));
        Vector3f directVector = translateVector(C.getPosition(frame), CA.getPosition(frame));
        Vector3f rotateAxis = new Vector3f();
        rotateAxis.cross(directVector, translatedVector);
        rotateAxis.normalize();
        // rotation of vector, we get two possible positions of O-atom
        Vector3f positionO1 = rotateVector(calculateRotationMatrix(rotateAxis, -120.0f), translatedVector);
        Vector3f positionO2 = rotateVector(calculateRotationMatrix(rotateAxis, -240.0f), translatedVector);
        // works with normalized vectors, we need translate back to res position
        Vector3f translationBack = new Vector3f(C.getPosition(frame));
        translationBack.negate();

        // deciding which of positons is correct
        positionO1 = translateVector(positionO1, translationBack);
        positionO2 = translateVector(positionO2, translationBack);

        Vector3f finalPosition;
        if (getAtomsDistance(CA.getPosition(frame), positionO1)
                > getAtomsDistance(CA.getPosition(frame), positionO2)) {
            finalPosition = positionO1;
        } else {
            finalPosition = positionO2;
        }

        addOxygenAtom(finalPosition, C);
    }

    /**
     * Creates new hydrogen atom, sets its properties (name, id etc.) and adds
     * this hydrogen do residue and bond to set of bonds in molecule.
     *
     * @param position Position of new hydrogen atom
     * @param connectAtom Heavy atom which hydrogen is connected to
     * @param atomName Hydrogen atom, based on HAAD algorithm
     * @param isSPH1 True if added hydrogen is caseSPH1
     */
    private void addHydrogenAtom(Vector3f position, Atom connectAtom,
            String atomName, boolean isSPH1) {

        if (frame > 0) {
            Atom hyd = connectAtom.getResidue().findAtom(atomName);
            hyd.getStructure().getAtomPositions().addPosition(frame, position);

            if (isSPH1) {
                spH1Hydrogens.add(hyd);
            }
            return;
        }

        Atom hydrogen = new Atom();
        hydrogen.setName(atomName);
        hydrogen.setElement((byte) 1);
        hydrogen.setHetero(connectAtom.isHetero());
        hydrogen.setResidue(connectAtom.getResidue());
        hydrogen.setTemperatureFactor(connectAtom.getTemperatureFactor());

        hydrogen.setSerialNumber(connectAtom.getStructure().generateBigSerialNumber());

        connectAtom.getResidue().addAtom(hydrogen);
        connectAtom.getStructure().addAtomPosition(position);

        Bond bond = new Bond(hydrogen, connectAtom);
        connectAtom.addBond(bond);

        if (isSPH1) {
            spH1Hydrogens.add(hydrogen);
        }

        addedAtoms.add(hydrogen);
    }

    /**
     * Adds oxygen atom to residue.
     *
     * @param position Position of new oxygen atom
     * @param connectAtom Heavy atom which oxygen is connected to
     */
    private void addOxygenAtom(Vector3f position, Atom connectAtom) {
        if (frame > 0) {
            Atom ox = connectAtom.getResidue().findAtom("OXT");
            ox.getStructure().getAtomPositions().addPosition(frame, position);
            return;
        }

        Atom oxygen = new Atom();
        oxygen.setName("OXT");
        oxygen.setElement((byte) 8);
        oxygen.setHetero(false);
        oxygen.setResidue(connectAtom.getResidue());

        Structure structure = connectAtom.getStructure();
        //currentSerialNumber = structure.getAtoms().get(structure.getAtoms().size() - 1).getSerialNumber() + 1;

        oxygen.setSerialNumber(structure.generateBigSerialNumber());

        connectAtom.getResidue().addAtom(oxygen);
        connectAtom.getStructure().addAtomPosition(position);

        Bond bond = new Bond(oxygen, connectAtom);
        connectAtom.addBond(bond);
    }

    private boolean hasHydrogens(Atom atom, int count) {
        return atom.getBonds().stream()
                .filter(b -> b.getOtherAtom(atom).isHydrogen())
                .count() >= count;
    }
    
    private void renameHydrogens(Atom atom, String prefix) {
        // generating hydrogen CHARMM22 names and adding them to residue
        String name = (prefix != null) ? prefix : getHydrogenAtomName(atom);
        
        List<Atom> hydrogens = StreamEx.of(atom.getBonds())
                .map(b -> b.getOtherAtom(atom))
                .filter(a -> a.isHydrogen())
                .toList();
        
        if (hydrogens.size() > 1) {
            EntryStream.of(hydrogens)
                    .forKeyValue((i, h) -> h.setName(name + (i + 1)));
        } else {
            hydrogens.get(0).setName(name);
        }
    }
    
    private void addMissingHydrogens(Atom atom, String prefix, Vector3f ... positions) {
        // generating hydrogen CHARMM22 names and adding them to residue
        String name = (prefix != null) ? prefix : getHydrogenAtomName(atom);
        
        Map<Integer, Atom> merged = mergeHydrogens(atom, positions);
        
        // rename merged hydrogens
        merged.forEach((i, a) -> a.setName(name + i));
        
        // add missing hydrogens
        EntryStream.of(positions)
                .mapKeys(i -> i + 1)
                .filterKeys(i -> merged.containsKey(i) == false)
                .forKeyValue((i, p) -> {
                    addHydrogenAtom(p, atom, name + i, false);
                });
    }
    
    private Map<Integer, Atom> mergeHydrogens(Atom atom, Vector3f[] positions) {
        List<Atom> hydrogens = atom.getBonds().stream()
                .map(b -> b.getOtherAtom(atom))
                .filter(a -> a.isHydrogen())
                .collect(Collectors.toList());
        
        if (hydrogens.isEmpty()) {
            // no hydrogens present
            return Collections.emptyMap();
        } else if (hydrogens.size() == 1) {
            // find closest added hydrogen
            Atom h = hydrogens.get(0);
            return EntryStream.of(positions)
                    .sortedByDouble(a -> VecmathUtils.distance(a.getValue(), h.getPosition(frame)))
                    .limit(1)
                    .mapKeys(i -> i + 1)
                    .mapValues(p -> h)
                    .toMap();
        } else { // hydrogens.size() == 2
            // find optimal two closest added hydrogens
            Atom h1 = hydrogens.get(0);
            Atom h2 = hydrogens.get(1);
            return StreamEx.cartesianPower(2, EntryStream.of(positions).toList())
                    .filter(pp -> pp.get(0).getKey().equals(pp.get(1).getKey()) == false)
                    .sortedByDouble(pp -> {
                        return VecmathUtils.distance(pp.get(0).getValue(), h1.getPosition(frame))
                                + VecmathUtils.distance(pp.get(1).getValue(), h2.getPosition(frame));
                    })
                    .limit(1)
                    .flatMap(pp -> pp.stream().map(Map.Entry::getKey))
                    .map(i -> i + 1)
                    .zipWith(StreamEx.of(h1, h2))
                    .toMap();
        }
    }
    
    /**
     * Calculates the rotation matrix for given axis and angle
     *
     * @param axis Normalized axis of rotation
     * @param angleD Rotational angle in degrees
     * @return Rotation matrix
     */
    private float[][] calculateRotationMatrix(Vector3f axis, float angleD) {
        float[][] matrix = new float[3][3];
        float angleR = angleD * DEGREES_TO_RADIANS;

        matrix[0][0] = (float) (Math.cos(angleR) + axis.x * axis.x * (1 - Math.cos(angleR)));
        matrix[0][1] = (float) (axis.x * axis.y * (1 - Math.cos(angleR)) - axis.z * Math.sin(angleR));
        matrix[0][2] = (float) (axis.x * axis.z * (1 - Math.cos(angleR)) + axis.y * Math.sin(angleR));

        matrix[1][0] = (float) (axis.x * axis.y * (1 - Math.cos(angleR)) + axis.z * Math.sin(angleR));
        matrix[1][1] = (float) (Math.cos(angleR) + axis.y * axis.y * (1 - Math.cos(angleR)));
        matrix[1][2] = (float) (axis.y * axis.z * (1 - Math.cos(angleR)) - axis.x * Math.sin(angleR));

        matrix[2][0] = (float) (axis.x * axis.z * (1 - Math.cos(angleR)) - axis.y * Math.sin(angleR));
        matrix[2][1] = (float) (axis.y * axis.z * (1 - Math.cos(angleR)) + axis.x * Math.sin(angleR));
        matrix[2][2] = (float) (Math.cos(angleR) + axis.z * axis.z * (1 - Math.cos(angleR)));

        return matrix;
    }

    /**
     * Translates given vector with given shift.
     *
     * @param Vector Vector to translate
     * @param Shift Shift vector
     * @return Translated vector
     */
    private Vector3f translateVector(Vector3f vector, Vector3f shift) {
        Vector3f translatedVector = new Vector3f();

        translatedVector.x = (vector.x - shift.x);
        translatedVector.y = (vector.y - shift.y);
        translatedVector.z = (vector.z - shift.z);

        return translatedVector;
    }

    /**
     * Takes rotational matrix and vector and calculates rotated vector
     *
     * @param rotMatrix Rotational matrix in 3D
     * @param vector Vector to be rotated
     * @return Rotated vector
     */
    private Vector3f rotateVector(float[][] rotMatrix, Vector3f vector) {
        Vector3f rotatedVector = new Vector3f();

        rotatedVector.x = (rotMatrix[0][0] * vector.x
                + rotMatrix[0][1] * vector.y
                + rotMatrix[0][2] * vector.z);
        rotatedVector.y = (rotMatrix[1][0] * vector.x
                + rotMatrix[1][1] * vector.y
                + rotMatrix[1][2] * vector.z);
        rotatedVector.z = (rotMatrix[2][0] * vector.x
                + rotMatrix[2][1] * vector.y
                + rotMatrix[2][2] * vector.z);

        return rotatedVector;
    }

    /**
     * Computes distance in 3D between two atoms
     *
     * @param firstVec Position of first atom
     * @param secondVec Position of second atom
     * @return Distance between two atoms
     */
    private float getAtomsDistance(Vector3f firstVec, Vector3f secondVec) {
        Point3f firstPt = new Point3f(firstVec.x, firstVec.y, firstVec.z);
        Point3f secondPt = new Point3f(secondVec.x, secondVec.y, secondVec.z);
        return firstPt.distance(secondPt);
    }

    /**
     * Sets vector length to proper size due to CHARMM22
     *
     * @param vector Vector
     * @param correctLength Bond length from CHARMM22 force field
     * @return
     */
    private Vector3f optimizeVectorLength(Vector3f vector, float correctLength) {
        float constant = correctLength / vector.length();
        vector.scale(constant);
        return vector;
    }

    /**
     * Generates root of name for new hydrogen atom, it doesn't count serial
     * number at last position of name based on number of hydrogens connected to
     * same heavy atom. Due to CHARMM22 standard.
     *
     * @param connectAtom Heavy atom connected to new hydrogen
     * @return Name of hydrogen atom
     */
    private String getHydrogenAtomName(Atom connectAtom) {
        String atomName = connectAtom.getName();
        if (atomName.length() > 1) {
            atomName = atomName.substring(1);
        }
        return "H" + atomName;
    }

    /**
     * Goes through all SPH1 hydrogens added, computes 36 possible positions at
     * ring of cone (step 10 degrees) for every hydrogen and choose the one with
     * smallest energy function.
     */
    public void optimizeSPH1HydrogenPositions() {
        for (Atom hydrogen : spH1Hydrogens) {
            Atom heavyAtom = null, centerAtom = null;

            if (hydrogen.getResidue().getIdentifier().equals("SER")) {
                heavyAtom = hydrogen.getResidue().findAtom("CB");
                centerAtom = hydrogen.getResidue().findAtom("OG");
            }
            if (hydrogen.getResidue().getIdentifier().equals("THR")) {
                heavyAtom = hydrogen.getResidue().findAtom("CB");
                centerAtom = hydrogen.getResidue().findAtom("OG1");
            }
            if (hydrogen.getResidue().getIdentifier().equals("TYR")) {
                heavyAtom = hydrogen.getResidue().findAtom("CZ");
                centerAtom = hydrogen.getResidue().findAtom("OH");
            }
            if (hydrogen.getResidue().getIdentifier().equals("CYS")) {
                heavyAtom = hydrogen.getResidue().findAtom("CB");
                centerAtom = hydrogen.getResidue().findAtom("SG");
            }
            if (hydrogen.getResidue().getIdentifier().equals("ASH")) {
                heavyAtom = hydrogen.getResidue().findAtom("CG");
                centerAtom = hydrogen.getResidue().findAtom("OD2");
            }
            if (hydrogen.getResidue().getIdentifier().equals("GLH")) {
                heavyAtom = hydrogen.getResidue().findAtom("CD");
                centerAtom = hydrogen.getResidue().findAtom("OE2");
            }

            Vector3f rotateVector = translateVector(hydrogen.getPosition(frame), centerAtom.getPosition(frame));
            Vector3f rotateAxis = translateVector(centerAtom.getPosition(frame), heavyAtom.getPosition(frame));
            rotateAxis.normalize();

            Vector3f translationBack = new Vector3f(-centerAtom.getPosition(frame).x,
                    -centerAtom.getPosition(frame).y,
                    -centerAtom.getPosition(frame).z);

            List<Vector3f> positions = new ArrayList<>();
            for (int i = 0; i < 36; i++) {
                Vector3f rotatedVector = rotateVector(calculateRotationMatrix(rotateAxis, i * 10.0f), rotateVector);
                positions.add(translateVector(rotatedVector, translationBack));
            }

            hydrogen.getStructure().setAtomPosition(hydrogen,
                    frame, getLowestEnergyPosition(positions, hydrogen));
        }
    }

    /**
     * Goes through all possible positions and computes energy function for each
     * of them. Choose the smallest one.
     *
     * @param positions Possible hydrogen positions
     * @param atom Hydrogen atom
     * @return Position with smallest energy function
     */
    private Vector3f getLowestEnergyPosition(List<Vector3f> positions, Atom atom) {

        Vector3f minPosition = null;
        float minPosEnergyValue = Float.MAX_VALUE;

        for (Vector3f position : positions) {
            float energyValue = 0.0f;

            float deltaI = Chemistry.getElementVDWRadius(atom);
            float roI = atom.getResidue().getType().getPartialCharge(atom.getName());

            //Energy function from CHARMM22
            for (Atom chainAtom : atom.getChain().getAtoms()) {
                if (atom.equals(chainAtom)) {
                    break;
                }

                float deltaJ = Chemistry.getElementVDWRadius(chainAtom);
                float rIJ = getAtomsDistance(position, chainAtom.getPosition(frame));
                float deltaIJ = 0.0f;
                if (rIJ < deltaI + deltaJ) {
                    deltaIJ = 10 * (deltaI + deltaJ - rIJ);
                }

                float roJ = 0.0f;
                ResidueType resType = chainAtom.getResidue().getType();
                // residue is unknown
                if (resType == null) {
                    break;
                }
                // getting atom charge from chain
                if (chainAtom.getResidue().getId() == 0
                        || chainAtom.getResidue().getId() == chainAtom.getChain().getResidueCount() - 1) {
                    if (Chemistry.getNTerminus().containsKey(chainAtom.getName())) {
                        roJ = Chemistry.getNTerminus().get(chainAtom.getName());
                    } else if (Chemistry.getCTerminus().containsKey(chainAtom.getName())) {
                        roJ = Chemistry.getCTerminus().get(chainAtom.getName());
                    }
                } else {
                    roJ = resType.getPartialCharge(chainAtom.getName());
                }

                if (roJ == Float.MAX_VALUE) {
                    break;
                }

                float roIJ = 0.0f;
                if (rIJ <= 4.0f) {
                    roIJ = roI * roJ;
                }

                energyValue += deltaIJ + roIJ;
            }

            if (energyValue <= minPosEnergyValue) {
                minPosEnergyValue = energyValue;
                minPosition = position;
            }
        }

        return minPosition;
    }
    
}
