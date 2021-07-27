package com.caversoft.structure.algorithm.dssp2;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.symmetry.SymmetryController;
import static com.caversoft.structure.algorithm.dssp2.MAtomType.*;
import static com.caversoft.structure.algorithm.dssp2.MResidueType.*;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.secondary.SecondaryStructure;
import com.caversoft.structure.secondary.SecondaryStructureElement;
import com.caversoft.structure.secondary.SecondaryStructureElementType;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Java rewrite of the DSSP rewrite from years 2011-2012. See
 * {@link http://swift.cmbi.ru.nl/gv/dssp/} for more info.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class DSSP2 {

    /**
     * Log.
     */
    private static Log log = new Log(DSSP2.class);
    
    static final int VERBOSE = 0;

    static final double kSSBridgeDistance = 3.0,
            kMinimalDistance = 0.5,
            kMinimalCADistance = 9.0,
            kMinHBondEnergy = -9.9,
            kMaxHBondEnergy = -0.5,
            kCouplingConstant = -27.888, //	= -332 * 0.42 * 0.2
            kMaxPeptideBondLength = 2.5;

    static final double kRadiusN = 1.65,
            kRadiusCA = 1.87,
            kRadiusC = 1.76,
            kRadiusO = 1.4,
            kRadiusSideAtom = 1.8,
            kRadiusWater = 1.4;

    static final int kHistogramSize = 30;

    static final List<MResidueInfo> kResidueInfo = new ArrayList<MResidueInfo>() {
        {
            add(new MResidueInfo(kUnknownResidue, 'X', "UNK"));
            add(new MResidueInfo(kAlanine, 'A', "ALA"));
            add(new MResidueInfo(kArginine, 'R', "ARG"));
            add(new MResidueInfo(kAsparagine, 'N', "ASN"));
            add(new MResidueInfo(kAsparticAcid, 'D', "ASP"));
            add(new MResidueInfo(kCysteine, 'C', "CYS"));
            add(new MResidueInfo(kGlutamicAcid, 'E', "GLU"));
            add(new MResidueInfo(kGlutamine, 'Q', "GLN"));
            add(new MResidueInfo(kGlycine, 'G', "GLY"));
            add(new MResidueInfo(kHistidine, 'H', "HIS"));
            add(new MResidueInfo(kIsoleucine, 'I', "ILE"));
            add(new MResidueInfo(kLeucine, 'L', "LEU"));
            add(new MResidueInfo(kLysine, 'K', "LYS"));
            add(new MResidueInfo(kMethionine, 'M', "MET"));
            add(new MResidueInfo(kPhenylalanine, 'F', "PHE"));
            add(new MResidueInfo(kProline, 'P', "PRO"));
            add(new MResidueInfo(kSerine, 'S', "SER"));
            add(new MResidueInfo(kThreonine, 'T', "THR"));
            add(new MResidueInfo(kTryptophan, 'W', "TRP"));
            add(new MResidueInfo(kTyrosine, 'Y', "TYR"));
            add(new MResidueInfo(kValine, 'V', "VAL"));
        }
    };

    static MAtomType MapElement(String inElement) {
        inElement = inElement.trim();
        inElement = inElement.toUpperCase();

        MAtomType result = kUnknownAtom;
        if ("H".equals(inElement)) {
            result = kHydrogen;
        } else if ("C".equals(inElement)) {
            result = kCarbon;
        } else if ("N".equals(inElement)) {
            result = kNitrogen;
        } else if ("O".equals(inElement)) {
            result = kOxygen;
        } else if ("F".equals(inElement)) {
            result = kFluorine;
        } else if ("P".equals(inElement)) {
            result = kPhosphorus;
        } else if ("S".equals(inElement)) {
            result = kSulfur;
        } else if ("CL".equals(inElement)) {
            result = kChlorine;
        } else if ("K".equals(inElement)) {
            result = kPotassium;
        } else if ("MG".equals(inElement)) {
            result = kMagnesium;
        } else if ("CA".equals(inElement)) {
            result = kCalcium;
        } else if ("ZN".equals(inElement)) {
            result = kZinc;
        } else if ("SE".equals(inElement)) {
            result = kSelenium;
        } else {
            throw new IllegalArgumentException("Unsupported element " + inElement);
        }
        return result;
    }

    static MResidueType MapResidue(String inName) {
        inName = inName.trim();

        MResidueType result = kUnknownResidue;

        for (/*uint32*/int i = 0; i < kResidueTypeCount.ordinal(); ++i) {
            if (inName.equals(kResidueInfo.get(i).name)) {
                result = kResidueInfo.get(i).type;
                break;
            }
        }

        return result;
    }

    static MResidueType MapResidue(char inCode) {
        MResidueType result = kUnknownResidue;

        for (/*uint32*/int i = 0; i < kResidueTypeCount.ordinal(); ++i) {
            if (inCode == kResidueInfo.get(i).code) {
                result = kResidueInfo.get(i).type;
                break;
            }
        }

        return result;
    }

    static void dssp(InputStream in, OutputStream out) throws DSSPException {
        Locale.setDefault(Locale.US);

        MProtein a = new MProtein();

        try {
            a.ReadPDB(in);
        } catch (IOException ex) {
            Logger.getLogger(DSSP2.class.getName()).log(Level.SEVERE, null, ex);
        }

        a.CalculateSecondaryStructure();

        DSSP.WriteDSSP(a, out);
    }

    public static void computeDSSP(Structure structure, int snapshot, boolean includeSymmetries) throws DSSPException {
        MProtein p;
        try {
            p = createProtein(structure, snapshot, includeSymmetries);
            p.CalculateSecondaryStructure();
        } catch (Exception ex) {
            String message = "DSSP calculation for structure " + structure.getName() + " failed";
            log.error(message, ex);
            throw new DSSPException(message, ex);
        }
        
        // clear secondary structures if they were computed before (symmetry on/off forces recomputation)
        for (Chain c : structure.getChains()) {
            c.removeSecondaryStructure(snapshot);
        }
        
        int globalID = -1;
        for (MChain c : p.GetChains()) {
            List<MResidue> rs = c.GetResidues();
            int startId, endId;
            int lastSSEnd = -1;

            for (int i = 0; i < rs.size(); i++) {
                globalID++;
                MSecondaryStructure currentSS = rs.get(i).GetSecondaryStructure();
                MSecondaryStructure nextSS = i < rs.size() - 1 ? rs.get(i + 1).GetSecondaryStructure() : null;

                SecondaryStructureTypeFamily currentSSFamily = getSSFamily(currentSS);
                SecondaryStructureTypeFamily nextSSFamily = nextSS != null ? getSSFamily(nextSS) : SecondaryStructureTypeFamily.COIL;

                // nova struktura alebo koniec sekvencie takze ulozime minulu
                if (currentSSFamily != nextSSFamily || (i == rs.size() - 1) /*|| (i > 0 && structure.getCAlphaAtoms().get(i).getChain() != structure.getCAlphaAtoms().get(i - 1).getChain())*/) {
                    startId = lastSSEnd + 1;
                    endId = i > 0 ? i - 1 : 0;

                    Chain chain = structure.getCAlphaAtoms().get(globalID).getChain();
                    //int localStartID = chain.getLocalAlphaCarbonID(startId);
                    //int localEndID = chain.getLocalAlphaCarbonID(endId);

                    SecondaryStructureElement sse = new SecondaryStructureElement(startId, endId);
                    sse.setType(getSSType(currentSS));
                    sse.setTypeFamily(currentSSFamily);

                    for (int j = startId; j <= endId; j++) {
                        chain.getResidues().get(j).setSecondaryStructureFamily(currentSSFamily);
                    }

                    if (chain.getSecondaryStructure(snapshot) == null) {
                        chain.addSecondaryStructure(snapshot, new SecondaryStructure(chain));
                    }
                    chain.getSecondaryStructure(snapshot).addElement(sse);

                    //System.out.println(newSS.getType() + " start: " + newSS.getStartIndex() + ", end: " + newSS.getEndIndex());
                    lastSSEnd = endId;
                }
            }
        }
        
        // DEBUG
//        try (FileOutputStream fos = new FileOutputStream("/home/xjurc/caver/dssp/" + structure.getName() + "_" + System.currentTimeMillis() / 1000 + ".dssp")) {
//            PrintWriter pw = new PrintWriter(fos);
//            for (Chain ch : structure.getChains()) {
//                pw.println("CHAIN " + ch.getIdentifier());
//                SecondaryStructure ss = ch.getSecondaryStructure(0);
//                if (ss != null) {
//                    for (SecondaryStructureElement sse : ss.getSecondaryStructureElements()) {
//                        pw.print(sse.getType() + " ");
//                        pw.print(sse.getTypeFamily() + " ");
//                        pw.print(sse.getStartIndex() + " ");
//                        pw.println(sse.getEndIndex());
//                    }
//                }
//                pw.println("ENDCHAIN");
//                pw.flush();
//            }
//        } catch (IOException ex) {
//            System.err.println(ex);
//        }
        
        if (!includeSymmetries) {
            // copy secondary structures to symmetry chains
            SymmetryController sc = Lookup.getDefault().lookup(SymmetryController.class);
            for (Chain chain : structure.getChains()) {
                if (!chain.isSymmetryBaseChain()) {
                    sc.applySymmetryOnSecondaryStructures(chain);
                }
            }
        }
        
        // DEBUG
//        try {
//            DSSP.WriteDSSP(p, new FileOutputStream("C:/Users/Adam/caver/dssp/" + structure.getName() + ".dssp"));
//        } catch (FileNotFoundException ex) {
//            Exceptions.printStackTrace(ex);
//        }
    }

    private static MProtein createProtein(Structure structure, int snapshot, boolean includeSymmetries) {
        MProtein p = new MProtein();

        p.mResidueCount = 0;
        p.mChainBreaks = 0;
        p.mIgnoredWaterMolecules = 0;
        p.mNrOfHBondsInParallelBridges = 0;
        p.mNrOfHBondsInAntiparallelBridges = 0;

        Arrays.fill(p.mParallelBridgesPerLadderHistogram, 0, kHistogramSize, 0);
        Arrays.fill(p.mAntiparallelBridgesPerLadderHistogram, 0, kHistogramSize, 0);
        Arrays.fill(p.mLaddersPerSheetHistogram, 0, kHistogramSize, 0);

        p.mID = structure.getPDBId();
        p.mCompound = "UNDF";
        p.mSource = "UNDF";
        p.mAuthor = "UNDF";

        for (Chain c : structure.getChains()) {
            // include symmetries (optional)
            if (!includeSymmetries && !c.isSymmetryBaseChain()) {
                continue;
            }
            
            for (Residue r : c.getResidues()) {
                if (r.isSolvent()) {
                    continue;
                }

                List<MAtom> atoms = new ArrayList<>();
//                char firstAltLoc = 0;

                for (Atom a : r.getAtoms()) {
                    MAtom atom = new MAtom();

                    // Integer serial Atom serial number.
                    atom.mSerial = a.getSerialNumber();
                    // Atom name Atom name.
                    atom.mName = a.getName();
                    // Character altLoc Alternate location indicator.
                    atom.mAltLoc = a.getAlternateLocation();
                    // Residue name resName Residue name.
                    atom.mResName = r.getIdentifier();
                    // Character chainID Chain identifier.
                    atom.mChainID = c.getIdentifier();
                    // Integer resSeq Residue sequence number.
                    atom.mResSeq = r.getSequenceNumber();
                    // AChar iCode Code for insertion of residues.
                    atom.mICode = r.getSequenceIdef();

                    Vector3f pos = a.getPosition(snapshot);
                    // Real(8.3) x Orthogonal coordinates for X in Angstroms.
                    atom.mLoc.mX = pos.x;
                    // Real(8.3) y Orthogonal coordinates for Y in Angstroms.
                    atom.mLoc.mY = pos.y;
                    // Real(8.3) z Orthogonal coordinates for Z in Angstroms.
                    atom.mLoc.mZ = pos.z;
                    // Real(6.2) occupancy Occupancy.
                    atom.mOccupancy = a.getOccupancy();
                    // Real(6.2) tempFactor Temperature factor.
                    atom.mTempFactor = a.getTemperatureFactor();
                    // LString(2) element Element symbol, right-justified.
                    atom.mElement = a.getType().getIdentifier();
                    // LString(2) charge Charge on the atom.
                    atom.mCharge = 0;

                    try {
                        atom.mType = MapElement(atom.mElement);
                    } catch (Exception ex) {
                        if (VERBOSE > 0) {
                            ex.printStackTrace(System.err);
                        }
                        atom.mType = kUnknownAtom;
                    }

                    if (atom.mType == kHydrogen) {
                        continue;
                    }

                    // atoms with only one alternate location are already processed
//                    if (atom.mAltLoc != ' ') {
//                        if (firstAltLoc == 0) {
//                            firstAltLoc = atom.mAltLoc;
//                        }
//                        if (atom.mAltLoc == firstAltLoc) {
//                            atom.mAltLoc = 'A';
//                        }
//                    }
//
//                    if (firstAltLoc != 0 && atom.mAltLoc != ' ' && atom.mAltLoc != firstAltLoc) {
//                        if (VERBOSE > 0) {
//                            System.err.print("skipping alternate atom record ");
//                            System.err.println(atom.mResName);
//                        }
//                        continue;
//                    }

                    atoms.add(atom);
                }

                p.AddResidue(new ArrayList<>(atoms));
                atoms.clear();
            }
        }

        return p;
    }

    private static SecondaryStructureElementType getSSType(MSecondaryStructure ss) {
        SecondaryStructureElementType type;

        switch (ss) {
            case helix_3:
                type = SecondaryStructureElementType.HELIX_3;
                break;

            case alphahelix:
                type = SecondaryStructureElementType.ALPHA_HELIX;
                break;

            case helix_5:
                type = SecondaryStructureElementType.HELIX_PI;
                break;

            case betabridge:
                type = SecondaryStructureElementType.BETA_STRAND;
                break;

            case strand:
                type = SecondaryStructureElementType.EXTENDED_STRAND;
                break;

            default:
                type = SecondaryStructureElementType.COIL;
        }

        return type;
    }

    private static SecondaryStructureTypeFamily getSSFamily(MSecondaryStructure ss) {
        SecondaryStructureTypeFamily family;

        switch (ss) {
            case alphahelix:
            case helix_3:
            case helix_5:
                family = SecondaryStructureTypeFamily.HELIX;
                break;

            case betabridge:
            case strand:
                family = SecondaryStructureTypeFamily.STRAND;
                break;

            default:
                family = SecondaryStructureTypeFamily.COIL;
        }

        return family;
    }

    /**
     * @param args the command line arguments
     */
//    public static void main(String[] args) {
//        try (InputStream in = new FileInputStream("C:\\Users\\Adam\\caver\\1cqw.pdb")) {
//            try (OutputStream out = new FileOutputStream("out.txt")) {
//                dssp(in, out);
//            }
//        } catch (DSSPException | IOException ex) {
//            ex.printStackTrace(System.err);
//        }
//    }

}
