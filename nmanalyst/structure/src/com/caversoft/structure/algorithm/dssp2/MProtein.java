package com.caversoft.structure.algorithm.dssp2;

import static com.caversoft.structure.algorithm.dssp2.DSSP2.*;
import static com.caversoft.structure.algorithm.dssp2.MAtomType.*;
import static com.caversoft.structure.algorithm.dssp2.MBridgeType.*;
import static com.caversoft.structure.algorithm.dssp2.MHelixFlag.*;
import static com.caversoft.structure.algorithm.dssp2.MSecondaryStructure.*;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class MProtein {

    String mID, mHeader;

    List<String> mDbRef = new ArrayList<>();
    String mCompound = "", mSource = "", mAuthor = "";
    List<MChain> mChains = new ArrayList<>();
    int mResidueCount, mChainBreaks;

    /*std::vector<std::pair<MResidue*,MResidue*> >*/ Map<MResidue, MResidue> mSSBonds = new HashMap<>();
    int mIgnoredWaterMolecules;

    // statistics
    int mNrOfHBondsInParallelBridges, mNrOfHBondsInAntiparallelBridges;
    int[] mParallelBridgesPerLadderHistogram = new int[kHistogramSize];
    int[] mAntiparallelBridgesPerLadderHistogram = new int[kHistogramSize];
    int[] mLaddersPerSheetHistogram = new int[kHistogramSize];

    public String GetID() {
        return mID;
    }

    public String GetHeader() {
        return mHeader;
    }
    
    List<MChain> GetChains() {
        return mChains;
    }
    
    int GetNrOfHBondsInParallelBridges() {
        return mNrOfHBondsInParallelBridges;
    }
    int GetNrOfHBondsInAntiparallelBridges() {
        return mNrOfHBondsInAntiparallelBridges;
    }

    // return true if any of the residues in bridge a is identical to any of the residues in bridge b
    boolean Linked(MBridge a, MBridge b) {
        return !(Collections.disjoint(a.i, b.i)
                && Collections.disjoint(a.i, b.j)
                && Collections.disjoint(a.j, b.i)
                && Collections.disjoint(a.j, b.j));
    }

    void ReadPDB(InputStream is) throws DSSPException, IOException {
        ReadPDB(is, false);
    }

    void ReadPDB(InputStream is, boolean cAlphaOnly) throws IOException, DSSPException {
        BufferedReader in = new BufferedReader(new InputStreamReader(is));

        mResidueCount = 0;
        mChainBreaks = 0;
        mIgnoredWaterMolecules = 0;
        mNrOfHBondsInParallelBridges = 0;
        mNrOfHBondsInAntiparallelBridges = 0;

        Arrays.fill(mParallelBridgesPerLadderHistogram, 0, kHistogramSize, 0);
        Arrays.fill(mAntiparallelBridgesPerLadderHistogram, 0, kHistogramSize, 0);
        Arrays.fill(mLaddersPerSheetHistogram, 0, kHistogramSize, 0);

        Map<MResidueID, MResidueID> ssbonds = new HashMap<>();
        Set<Character> terminatedChains = new HashSet<>();

        boolean model = false;
        List<MAtom> atoms = new ArrayList<>();
        char firstAltLoc = 0;
        boolean atomSeen = false;

        while (true) {
            String line = in.readLine();
            if (line == null || line.isEmpty()) {
                break;
            }

            if (VERBOSE > 3) {
                System.out.println(line);
            }

            if (line.startsWith("HEADER")) {
                mHeader = line.trim();
                if (line.length() >= 66) {
                    mID = line.substring(62, 66);
                } else {
                    mID = "UNDF";
                }
                continue;
            }

            if (line.startsWith("COMPND")) {
                //ba::trim_right(line);
                line = line.trim();
                mCompound = mCompound + line.substring(10);
                continue;
            }

            if (line.startsWith("SOURCE")) {
                //ba::trim_right(line);
                line = line.trim();
                mSource = mSource + line.substring(10);
                continue;
            }

            if (line.startsWith("AUTHOR")) {
                //ba::trim_right(line);
                line = line.trim();
                mAuthor = mAuthor + line.substring(10);
                continue;
            }

            if (line.startsWith("DBREF")) {
                //ba::trim(line);
                line = line.trim();
                mDbRef.add(line);
                continue;
            }

            // brain dead support for only the first model in the file (NMR)
            if (line.startsWith("MODEL")) {
                model = true;
                continue;
            }

            if (line.startsWith("ENDMDL") && model == true) {
                break;
            }

            if (line.startsWith("SSBOND")) {
			//SSBOND   1 CYS A    6    CYS A   11                          1555   1555  2.03  
                //pair<MResidueID,MResidueID> ssbond;
                MResidueID first = new MResidueID();
                MResidueID second = new MResidueID();
                first.chain = line.substring(15, 16);
                first.seqNumber = Integer.parseInt(line.substring(16, 21));
                first.insertionCode = line.substring(21, 22);
                second.chain = line.substring(29, 30);
                second.seqNumber = Integer.parseInt(line.substring(30, 35));
                second.insertionCode = line.substring(35, 36);

                ssbonds.put(first, second);
                continue;
            }

            // add ATOMs only if the chain isn't terminated
            if (terminatedChains.contains(line.charAt(21))) {
                continue;
            }

            if (line.startsWith("TER   ")) {
                if (atoms.isEmpty()) {
                    System.err.println("no atoms read before TER record ");
                    System.err.println(line);
                    continue;
                }

                AddResidue(atoms);
                atoms.clear();
                firstAltLoc = 0;
                atomSeen = false;

                terminatedChains.add(line.charAt(21));

                continue;
            }

            if (line.startsWith("ATOM  ") || line.startsWith("HETATM")) //	1 - 6	Record name "ATOM "
            {
                if (cAlphaOnly && !" CA ".equals(line.substring(12, 16))) {
                    continue;
                }

                atomSeen = line.startsWith("ATOM  ");

                MAtom atom = new MAtom();

                //	7 - 11	Integer serial Atom serial number.
                atom.mSerial = Integer.parseInt(line.substring(6, 11).trim());
                //	13 - 16	Atom name Atom name.
                atom.mName = line.substring(12, 16).trim();
                //	17		Character altLoc Alternate location indicator.
                atom.mAltLoc = line.charAt(16);
                //	18 - 20	Residue name resName Residue name.
                atom.mResName = line.substring(17, 21).trim();
                //	22		Character chainID Chain identifier.
                atom.mChainID = line.substring(21, 22);
                //	23 - 26	Integer resSeq Residue sequence number.
                atom.mResSeq = Integer.parseInt(line.substring(22, 26).trim());
                //	27		AChar iCode Code for insertion of residues.
                atom.mICode = line.substring(26, 27);

                //	31 - 38	Real(8.3) x Orthogonal coordinates for X in Angstroms.
                atom.mLoc.mX = Float.parseFloat(line.substring(30, 38));
                //	39 - 46	Real(8.3) y Orthogonal coordinates for Y in Angstroms.
                atom.mLoc.mY = Float.parseFloat(line.substring(38, 46));
                //	47 - 54	Real(8.3) z Orthogonal coordinates for Z in Angstroms.
                atom.mLoc.mZ = Float.parseFloat(line.substring(46, 54));
                //	55 - 60	Real(6.2) occupancy Occupancy.
                atom.mOccupancy = Float.parseFloat(line.substring(54, 60));
                //	61 - 66	Real(6.2) tempFactor Temperature factor.
                atom.mTempFactor = Float.parseFloat(line.substring(60, 66));
                //	77 - 78	LString(2) element Element symbol, right-justified.
                if (line.length() > 76) {
                    atom.mElement = line.substring(76, 79).trim();
                }
                //	79 - 80	LString(2) charge Charge on the atom.
                atom.mCharge = 0;

//			alternative test, check chain ID as well.
                int lastAtomIdx = atoms.size() - 1;
                if (!atoms.isEmpty()
                        && (!atom.mChainID.equals(atoms.get(lastAtomIdx).mChainID)
                        || (atom.mResSeq != atoms.get(lastAtomIdx).mResSeq
                        || (atom.mResSeq == atoms.get(lastAtomIdx).mResSeq && !atom.mICode.equals(atoms.get(lastAtomIdx).mICode))))) //			if (not atoms.empty() and
                //				(atom.mResSeq != atoms.back().mResSeq or (atom.mResSeq == atoms.back().mResSeq and atom.mICode != atoms.back().mICode)))
                {
                    AddResidue(atoms);
                    atoms.clear();
                    firstAltLoc = 0;
                }

                try {
                    atom.mType = MapElement(line.substring(76, 78));
                } catch (Exception ex) {
                    if (VERBOSE > 0) {
                        ex.printStackTrace(System.err);
                    }
                    atom.mType = kUnknownAtom;
                }

                if (atom.mType == kHydrogen) {
                    continue;
                }

                if (atom.mAltLoc != ' ') {
                    if (firstAltLoc == 0) {
                        firstAltLoc = atom.mAltLoc;
                    }
                    if (atom.mAltLoc == firstAltLoc) {
                        atom.mAltLoc = 'A';
                    }
                }

                if (firstAltLoc != 0 && atom.mAltLoc != ' ' && atom.mAltLoc != firstAltLoc) {
                    if (VERBOSE > 0) {
                        System.err.print("skipping alternate atom record ");
                        System.err.println(atom.mResName);
                    }
                    continue;
                }

                atoms.add(atom);
            }
        }

        if (!atoms.isEmpty()) // we have read atoms without a TER
        {
            if (atomSeen && VERBOSE > 0) {
                System.err.println("ATOM records not terminated by TER record");
            }

            AddResidue(atoms);
        }

        // map the sulfur bridges
	int ssbondNr = 1;
        //typedef pair<MResidueID,MResidueID> SSBond;
        for (Map.Entry<MResidueID, MResidueID> ssbond : ssbonds.entrySet()) {
            try {
                MResidue first = GetResidue(ssbond.getKey().chain, ssbond.getKey().seqNumber, ssbond.getKey().insertionCode);
                MResidue second = GetResidue(ssbond.getValue().chain, ssbond.getValue().seqNumber, ssbond.getValue().insertionCode);

                if (first == second) {
                    throw new DSSPException("first and second residue are the same");
                }

                first.SetSSBridgeNr(ssbondNr);
                second.SetSSBridgeNr(ssbondNr);

                mSSBonds.put(first, second);

                ++ssbondNr;
            } catch (DSSPException ex) {
                if (VERBOSE > 0) {
                    System.err.println("invalid residue referenced in SSBOND record: " + ex.getMessage());
                }
            }
        }

        /*mChains.erase(
         remove_if(mChains.begin(), mChains.end(), boost::bind(&MChain::Empty, _1)),
         mChains.end());*/
        Iterator<MChain> itChain = mChains.iterator();
        while (itChain.hasNext()) {
            MChain chain = itChain.next();
            if (chain.Empty()) {
                itChain.remove();
            }
        }

        if (VERBOSE > 0 && mIgnoredWaterMolecules > 0) {
            System.err.println("Ignored " + mIgnoredWaterMolecules + " water molecules");
        }

        if (mChains.isEmpty()) {
            throw new DSSPException("empty protein, or no valid complete residues");
        }
    }

    String GetCompound() {
        String result = "COMPND    ";
        result += mCompound;
        return result.substring(0, Math.min(result.length(), 80));
    }

    String GetSource() {
        String result = "SOURCE    ";
        result += mSource;
        return result.substring(0, Math.min(result.length(), 80));
    }

    String GetAuthor() {
        String result = "AUTHOR    ";
        result += mAuthor;
        return result.substring(0, Math.min(result.length(), 80));
    }

    static class Statistics {

        int nrOfResidues;
        int nrOfChains;
        int nrOfSSBridges;
        int nrOfIntraChainSSBridges;
        int nrOfHBonds;
        int[] nrOfHBondsPerDistance = new int[11];

    }

    Statistics GetStatistics() {
        Statistics s = new Statistics();
        s.nrOfResidues = mResidueCount;
        s.nrOfChains = mChains.size() + mChainBreaks;
        s.nrOfSSBridges = mSSBonds.size();

        s.nrOfIntraChainSSBridges = 0;
        for (Map.Entry<MResidue, MResidue> ssbond : mSSBonds.entrySet()) {
            if (ssbond.getKey().GetChainID().equals(ssbond.getValue().GetChainID())
                    && (MResidue.NoChainBreak(ssbond.getKey(), ssbond.getValue()) || MResidue.NoChainBreak(ssbond.getKey(), ssbond.getValue()))) {
                ++s.nrOfIntraChainSSBridges;
            }
        }

        s.nrOfHBonds = 0;
        for (MChain chain : mChains) {
            for (MResidue r : chain.GetResidues()) {
                HBond[] donor = r.Donor();

                for (int i = 0; i < 2; ++i) {
                    if (donor[i].residue != null && donor[i].energy < kMaxHBondEnergy) {
                        ++s.nrOfHBonds;
                        /*int32*/
                        int k = donor[i].residue.GetNumber() - r.GetNumber();
                        if (k >= -5 && k <= 5) {
                            s.nrOfHBondsPerDistance[k + 5] += 1;
                        }
                    }
                }
            }
        }

        return s;
    }
    
    int[] GetResiduesPerAlphaHelixHistogram() {
        int[] outHistogram = new int[30];

        for (MChain chain : mChains) {
            int helixLength = 0;

            for (MResidue r : chain.GetResidues()) {
                if (r.GetSecondaryStructure() == alphahelix) {
                    ++helixLength;
                } else if (helixLength > 0) {
                    if (helixLength > kHistogramSize) {
                        helixLength = kHistogramSize;
                    }

                    outHistogram[helixLength - 1] += 1;
                    helixLength = 0;
                }
            }
        }

        return outHistogram;
    }
    
    int[] GetParallelBridgesPerLadderHistogram() {
        return Arrays.copyOf(mParallelBridgesPerLadderHistogram, kHistogramSize);
    }

    int[] GetAntiparallelBridgesPerLadderHistogram() {
        return Arrays.copyOf(mAntiparallelBridgesPerLadderHistogram, kHistogramSize);
    }

    int[] GetLaddersPerSheetHistogram() {
        return Arrays.copyOf(mLaddersPerSheetHistogram, kHistogramSize);
    }
    
    void AddResidue(List<MAtom> inAtoms) {
        boolean hasN = false, hasCA = false, hasC = false, hasO = false;
        for (MAtom atom : inAtoms) {
            if (!hasN && "N".equals(atom.GetName())) {
                hasN = true;
            }
            if (!hasCA && "CA".equals(atom.GetName())) {
                hasCA = true;
            }
            if (!hasC && "C".equals(atom.GetName())) {
                hasC = true;
            }
            if (!hasO && "O".equals(atom.GetName())) {
                hasO = true;
            }
        }

        if (hasN && hasCA && hasC && hasO) {
            MChain chain = GetOrAddChain(inAtoms.get(0).mChainID);
            List<MResidue> residues = chain.GetResidues();

            MResidue prev = null;
            if (!residues.isEmpty()) {
                prev = Utils.getLast(residues);
            }

            int resNumber = mResidueCount + mChains.size() + mChainBreaks;
            MResidue r = new MResidue(resNumber, prev, inAtoms);
            if (prev != null && !prev.ValidDistance(r)) // check for chain breaks
            {
                if (VERBOSE > 0) {
                    System.err.println("The distance between residue " + prev.GetNumber()
                            + " and " + resNumber
                            + " is larger than the maximum peptide bond length");
                }

                ++mChainBreaks;
                r.SetNumber(resNumber + 1);
            }

            residues.add(r);
            ++mResidueCount;
        } else if ("HOH".equals(inAtoms.get(0).mResName)) {
            ++mIgnoredWaterMolecules;
        } else if (VERBOSE > 0) {
            MAtom atom = inAtoms.get(0);
            System.err.println("ignoring incomplete residue " + atom.mResName + " (" + atom.mResSeq + ')');
        }
    }

    MChain GetChain(String inChainID) {
        for (int i = 0; i < mChains.size(); ++i) {
            if (mChains.get(i).GetChainID().equals(inChainID)) {
                return mChains.get(i);
            }
        }

        throw new IllegalStateException("Chain not found");
        //return mChains.get(0);
    }

    MChain GetOrAddChain(String inChainID) {
        for (int i = 0; i < mChains.size(); ++i) {
            if (mChains.get(i).GetChainID().equals(inChainID)) {
                return mChains.get(i);
            }
        }

        MChain chain = new MChain(inChainID);
        mChains.add(chain);
        return chain;
    }

    void CalculateSecondaryStructure() {
        CalculateSecondaryStructure(true);
    }

    void CalculateSecondaryStructure(boolean inPreferPiHelices) {
        List<MResidue> residues = new ArrayList<>(mResidueCount);

        for (MChain chain : mChains) {
            residues.addAll(chain.GetResidues());
        }

        if (VERBOSE > 0) {
            System.out.println("using " + residues.size() + " residues");
        }

        //boost::thread t(boost::bind(&MProtein::CalculateAccessibilities, this, boost::ref(residues)));
        
        CalculateHBondEnergies(residues);
        CalculateBetaSheets(residues);
        CalculateAlphaHelices(residues, inPreferPiHelices);

        //t.join();
    }

    void CalculateHBondEnergies(List<MResidue> inResidues) {
        if (VERBOSE > 0) {
            System.out.println("Calculate H-bond energies");
        }

        // Calculate the HBond energies
        for (int i = 0; i + 1 < inResidues.size(); ++i) {
            MResidue ri = inResidues.get(i);

            for (int j = i + 1; j < inResidues.size(); ++j) {
                MResidue rj = inResidues.get(j);

                if (Primitives3D.Distance(ri.GetCAlpha(), rj.GetCAlpha()) < kMinimalCADistance) {
                    MResidue.CalculateHBondEnergy(ri, rj);
                    if (j != i + 1) {
                        MResidue.CalculateHBondEnergy(rj, ri);
                    }
                }
            }
        }
    }

    // TODO: improve alpha helix calculation by better recognizing pi-helices 
    void CalculateAlphaHelices(List<MResidue> inResidues, boolean inPreferPiHelices) {
        if (VERBOSE > 0) {
            System.out.println("Calculate alhpa helices");
        }

        // Helix and Turn
        for (MChain chain : mChains) {
            for (int stride = 3; stride <= 5; ++stride) {
                List<MResidue> res = new ArrayList<>(chain.GetResidues());
                if (res.size() < stride) {
                    continue;
                }

                for (int i = 0; i + stride < res.size(); ++i) {
                    if (MResidue.TestBond(res.get(i + stride), res.get(i)) && MResidue.NoChainBreak(res.get(i), res.get(i + stride))) {
                        res.get(i + stride).SetHelixFlag(stride, helixEnd);
                        for (int j = i + 1; j < i + stride; ++j) {
                            if (res.get(j).GetHelixFlag(stride) == helixNone) {
                                res.get(j).SetHelixFlag(stride, helixMiddle);
                            }
                        }

                        if (res.get(i).GetHelixFlag(stride) == helixEnd) {
                            res.get(i).SetHelixFlag(stride, helixStartAndEnd);
                        } else {
                            res.get(i).SetHelixFlag(stride, helixStart);
                        }
                    }
                }
            }
        }

        for (MResidue r : inResidues) {
            double kappa = r.Kappa();
            r.SetBend(kappa != 360 && kappa > 70);
        }

        for (int i = 1; i + 4 < inResidues.size(); ++i) {
            if (inResidues.get(i).IsHelixStart(4) && inResidues.get(i - 1).IsHelixStart(4)) {
                for (int j = i; j <= i + 3; ++j) {
                    inResidues.get(j).SetSecondaryStructure(alphahelix);
                }
            }
        }

        for (int i = 1; i + 3 < inResidues.size(); ++i) {
            if (inResidues.get(i).IsHelixStart(3) && inResidues.get(i - 1).IsHelixStart(3)) {
                boolean empty = true;
                for (int j = i; empty && j <= i + 2; ++j) {
                    empty = inResidues.get(j).GetSecondaryStructure() == loop || inResidues.get(j).GetSecondaryStructure() == helix_3;
                }
                if (empty) {
                    for (int j = i; j <= i + 2; ++j) {
                        inResidues.get(j).SetSecondaryStructure(helix_3);
                    }
                }
            }
        }

        for (int i = 1; i + 5 < inResidues.size(); ++i) {
            if (inResidues.get(i).IsHelixStart(5) && inResidues.get(i - 1).IsHelixStart(5)) {
                boolean empty = true;
                for (int j = i; empty && j <= i + 4; ++j) {
                    empty = inResidues.get(j).GetSecondaryStructure() == loop || inResidues.get(j).GetSecondaryStructure() == helix_5
                            || (inPreferPiHelices && inResidues.get(j).GetSecondaryStructure() == alphahelix);
                }
                if (empty) {
                    for (int j = i; j <= i + 4; ++j) {
                        inResidues.get(j).SetSecondaryStructure(helix_5);
                    }
                }
            }
        }

        for (int i = 1; i + 1 < inResidues.size(); ++i) {
            if (inResidues.get(i).GetSecondaryStructure() == loop) {
                boolean isTurn = false;
                for (int stride = 3; stride <= 5 && !isTurn; ++stride) {
                    for (int k = 1; k < stride && !isTurn; ++k) {
                        isTurn = (i >= k) && inResidues.get(i - k).IsHelixStart(stride);
                    }
                }

                if (isTurn) {
                    inResidues.get(i).SetSecondaryStructure(turn);
                } else if (inResidues.get(i).IsBend()) {
                    inResidues.get(i).SetSecondaryStructure(bend);
                }
            }
        }
    }

    void CalculateBetaSheets(List<MResidue> inResidues) {
        if (VERBOSE > 0) {
            System.out.println("Calculate beta sheets");
        }

        // Calculate Bridges
        List<MBridge> bridges = new ArrayList<>();
        if (inResidues.size() > 4) {
            for (int i = 1; i + 4 < inResidues.size(); ++i) {
                MResidue ri = inResidues.get(i);

                for (int j = i + 3; j + 1 < inResidues.size(); ++j) {
                    MResidue rj = inResidues.get(j);

                    MBridgeType type = ri.TestBridge(rj);
                    if (type == btNoBridge) {
                        continue;
                    }

                    boolean found = false;
                    for (MBridge bridge : bridges) {
                        if (type != bridge.type || i != bridge.i.getLast() + 1) {
                            continue;
                        }

                        if (type == btParallel && bridge.j.getLast() + 1 == j) {
                            bridge.i.addLast(i);
                            bridge.j.addLast(j);
                            found = true;
                            break;
                        }

                        if (type == btAntiParallel && bridge.j.getFirst() - 1 == j) {
                            bridge.i.addLast(i);
                            bridge.j.addFirst(j);
                            found = true;
                            break;
                        }
                    }

                    if (!found) {
                        MBridge bridge = new MBridge();

                        bridge.type = type;
                        bridge.i.addLast(i);
                        bridge.chainI = ri.GetChainID();
                        bridge.j.addLast(j);
                        bridge.chainJ = rj.GetChainID();

                        bridges.add(bridge);
                    }
                }
            }
        }

        // extend ladders
        Collections.sort(bridges);

        for (int i = 0; i < bridges.size(); ++i) {
            for (int j = i + 1; j < bridges.size(); ++j) {
                /*uint32*/ int ibi = bridges.get(i).i.getFirst();
                /*uint32*/ int iei = bridges.get(i).i.getLast();
                /*uint32*/ int jbi = bridges.get(i).j.getFirst();
                /*uint32*/ int jei = bridges.get(i).j.getLast();
                /*uint32*/ int ibj = bridges.get(j).i.getFirst();
                /*uint32*/ int iej = bridges.get(j).i.getLast();
                /*uint32*/ int jbj = bridges.get(j).j.getFirst();
                /*uint32*/ int jej = bridges.get(j).j.getLast();

                if (bridges.get(i).type != bridges.get(j).type
                        || MResidue.NoChainBreak(inResidues.get(Math.min(ibi, ibj)), inResidues.get(Math.max(iei, iej))) == false
                        || MResidue.NoChainBreak(inResidues.get(Math.min(jbi, jbj)), inResidues.get(Math.max(jei, jej))) == false
                        || Integer.compareUnsigned(ibj - iei, 5) > 0 /*ibj - iei >= 6*/
                        || (iei >= ibj && ibi <= iej)) {
                    continue;
                }

                boolean bulge;
                if (bridges.get(i).type == btParallel) {
                    // bulge = ((jbj - jei < 6 && ibj - iei < 3) || (jbj - jei < 3));
                    bulge = ((Integer.compareUnsigned(jbj - jei, 6) < 0
                                && Integer.compareUnsigned(ibj - iei, 3) < 0)
                            || (Integer.compareUnsigned(jbj - jei, 3) < 0));
                } else {
                    // bulge = ((jbi - jej < 6 && ibj - iei < 3) || (jbi - jej < 3));
                    bulge = ((Integer.compareUnsigned(jbi - jej, 6) < 0
                                && Integer.compareUnsigned(ibj - iei, 3) < 0)
                            || (Integer.compareUnsigned(jbi - jej, 3) < 0));
                }

                if (bulge) {
                    Utils.addAllAfterLast(bridges.get(i).i, bridges.get(j).i);
                    if (bridges.get(i).type == btParallel) {
                        Utils.addAllAfterLast(bridges.get(i).j, bridges.get(j).j);
                    } else {
                        Utils.addAllBeforeFirst(bridges.get(i).j, bridges.get(j).j);
                    }
                    bridges.remove(j);
                    --j;
                }
            }
        }

        // Sheet
        Set<MBridge> ladderset = new LinkedHashSet<>();
        for (MBridge bridge : bridges) {
            ladderset.add(bridge);

            int n = bridge.i.size();
            if (n > kHistogramSize) {
                n = kHistogramSize;
            }

            if (bridge.type == btParallel) {
                mParallelBridgesPerLadderHistogram[n - 1] += 1;
            } else {
                mAntiparallelBridgesPerLadderHistogram[n - 1] += 1;
            }
        }

        int sheet = 1, ladder = 0;
        while (!ladderset.isEmpty()) {
            Set<MBridge> sheetset = new LinkedHashSet<>();
            Iterator<MBridge> itLadder = ladderset.iterator();
            sheetset.add(itLadder.next());
            //ladderset.erase(ladderset.begin());
            itLadder.remove();

            boolean done = false;
            while (!done) {
                done = true;
                for (MBridge a : sheetset) {
                    for (MBridge b : ladderset) {
                        if (Linked(a, b)) {
                            sheetset.add(b);
                            ladderset.remove(b);
                            done = false;
                            break;
                        }
                    }
                    if (!done) {
                        break;
                    }
                }
            }

            for (MBridge bridge : sheetset) {
                bridge.ladder = ladder;
                bridge.sheet = sheet;
                bridge.link = /*new HashSet<>(*/sheetset/*)*/;

                ++ladder;
            }

            int nrOfLaddersPerSheet = sheetset.size();
            if (nrOfLaddersPerSheet > kHistogramSize) {
                nrOfLaddersPerSheet = kHistogramSize;
            }
            if (nrOfLaddersPerSheet == 1 && sheetset.iterator().next().i.size() > 1) {
                mLaddersPerSheetHistogram[0] += 1;
            } else if (nrOfLaddersPerSheet > 1) {
                mLaddersPerSheetHistogram[nrOfLaddersPerSheet - 1] += 1;
            }

            ++sheet;
        }

        // DEBUG
        /*for (MBridge bridge : bridges) {
            StringBuilder sb = new StringBuilder();
            sb.append("Bridge, type: ").append(bridge.type.ordinal());
            sb.append(", ladder: ").append(bridge.ladder);
            sb.append(", sheet: ").append(bridge.sheet).append(", i: ");
            for (Integer i : bridge.i) {
                sb.append(i).append(" ");
            }
            sb.append(", j: ");
            for (Integer j : bridge.j) {
                sb.append(j).append(" ");
            }
            System.out.println(sb.toString());
        }*/
        
        for (MBridge bridge : bridges) {
            // find out if any of the i and j set members already have
            // a bridge assigned, if so, we're assigning bridge 2

            int betai = 0, betaj = 0;

            for (int l : bridge.i) {
                if (inResidues.get(l).GetBetaPartner(0).residue != null) {
                    betai = 1;
                    break;
                }
            }

            for (int l : bridge.j) {
                if (inResidues.get(l).GetBetaPartner(0).residue != null) {
                    betaj = 1;
                    break;
                }
            }

            MSecondaryStructure ss = betabridge;
            if (bridge.i.size() > 1) {
                ss = strand;
            }

            if (bridge.type == btParallel) {
                mNrOfHBondsInParallelBridges += bridge.i.getLast() - bridge.i.getFirst() + 2;

                Iterator<Integer> j = bridge.j.iterator();
                for (int i : bridge.i) {
                    inResidues.get(i).SetBetaPartner(betai, inResidues.get(j.next()), bridge.ladder, true);
                }

                j = bridge.i.iterator();
                for (int i : bridge.j) {
                    inResidues.get(i).SetBetaPartner(betaj, inResidues.get(j.next()), bridge.ladder, true);
                }
            } else {
                mNrOfHBondsInAntiparallelBridges += bridge.i.getLast() - bridge.i.getFirst() + 2;

                Iterator<Integer> j = bridge.j.descendingIterator();
                for (int i : bridge.i) {
                    inResidues.get(i).SetBetaPartner(betai, inResidues.get(j.next()), bridge.ladder, false);
                }

                j = bridge.i.descendingIterator();
                for (int i : bridge.j) {
                    inResidues.get(i).SetBetaPartner(betaj, inResidues.get(j.next()), bridge.ladder, false);
                }
            }

            for (int i = bridge.i.getFirst(); i <= bridge.i.getLast(); ++i) {
                if (inResidues.get(i).GetSecondaryStructure() != strand) {
                    inResidues.get(i).SetSecondaryStructure(ss);
                }
                inResidues.get(i).SetSheet(bridge.sheet);
            }

            for (int i = bridge.j.getFirst(); i <= bridge.j.getLast(); ++i) {
                if (inResidues.get(i).GetSecondaryStructure() != strand) {
                    inResidues.get(i).SetSecondaryStructure(ss);
                }
                inResidues.get(i).SetSheet(bridge.sheet);
            }
        }
    }
    
    MResidue GetResidue(String inChainID, /*uint16*/ int inSeqNumber, String inInsertionCode) {
        MChain chain = GetChain(inChainID);
        if (chain.GetResidues().isEmpty()) {
            throw new IllegalArgumentException("Invalid chain id " + inChainID);
        }
        return chain.GetResidueBySeqNumber(inSeqNumber, inInsertionCode);
    }

}
