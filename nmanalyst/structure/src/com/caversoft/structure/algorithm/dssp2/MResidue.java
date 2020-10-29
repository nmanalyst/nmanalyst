package com.caversoft.structure.algorithm.dssp2;

import static com.caversoft.structure.algorithm.dssp2.DSSP2.*;
import static com.caversoft.structure.algorithm.dssp2.MBridgeType.*;
import static com.caversoft.structure.algorithm.dssp2.MHelixFlag.*;
import static com.caversoft.structure.algorithm.dssp2.MResidueType.*;
import static com.caversoft.structure.algorithm.dssp2.MSecondaryStructure.loop;
import static com.caversoft.structure.algorithm.dssp2.Primitives3D.kPI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class MResidue {

    String mChainID = "";
    MResidue mPrev;
    MResidue mNext;
    int mSeqNumber, mNumber;
    String mInsertionCode;
    MResidueType mType;
     int mSSBridgeNr;
    double mAccessibility;
    MSecondaryStructure mSecondaryStructure;
    MAtom mC, mN, mCA, mO, mH;
    HBond[] mHBondDonor = new HBond[2], mHBondAcceptor = new HBond[2];
    List<MAtom> mSideChain = new ArrayList<>();
    MBridgeParner[] mBetaPartner = new MBridgeParner[2];
    int mSheet;
    MHelixFlag[] mHelixFlags = new MHelixFlag[3];	//
    boolean mBend;
    MPoint[] mBox = new MPoint[2];		// The 3D box containing all atoms
    MPoint mCenter = new MPoint();		// and the 3d Sphere containing all atoms
    double mRadius;

    private static final MAtom kNullAtom = new MAtom();
    
    MResidue() {
        
    }
    
    MResidue(int inNumber, MResidue inPrevious, List<MAtom> inAtoms) {
        mPrev = inPrevious;
        mNext = null;
        mSeqNumber = inAtoms.get(0).mResSeq;
        mNumber = inNumber;
        mInsertionCode = inAtoms.get(0).mICode;
        mType = MapResidue(inAtoms.get(0).mResName);
        mSSBridgeNr = 0;
        mAccessibility = 0;
        mSecondaryStructure = loop;
        mSheet = 0;
        if (mPrev != null) {
            mPrev.mNext = this;
        }

        Arrays.fill(mHelixFlags, helixNone);

        mBetaPartner[0] = new MBridgeParner();
        mBetaPartner[1] = new MBridgeParner();
        mBetaPartner[0].residue = mBetaPartner[1].residue = null;

        mHBondDonor[0] = new HBond();
        mHBondDonor[1] = new HBond();
        mHBondAcceptor[0] = new HBond();
        mHBondAcceptor[1] = new HBond();
        mHBondDonor[0].energy = mHBondDonor[1].energy = mHBondAcceptor[0].energy = mHBondAcceptor[1].energy = 0;
        mHBondDonor[0].residue = mHBondDonor[1].residue = mHBondAcceptor[0].residue = mHBondAcceptor[1].residue = null;

        mN = mCA = mC = mO = kNullAtom;

        for (MAtom atom : inAtoms) {
            if (mChainID.isEmpty()) {
                mChainID = atom.mChainID;
            }

            if (MapResidue(atom.mResName) != mType) {
                throw new IllegalArgumentException("inconsistent residue types in atom records for residue "
                        + inNumber + " (" + atom.mResName + " != " + inAtoms.get(0).mResName + ")");
            }

            if (atom.mResSeq != mSeqNumber) {
                throw new IllegalArgumentException("inconsistent residue sequence numbers ("
                        + atom.mResSeq + " != " + mSeqNumber + ")");
            }

            if ("N".equals(atom.GetName())) {
                mN = atom;
            } else if ("CA".equals(atom.GetName())) {
                mCA = atom;
            } else if ("C".equals(atom.GetName())) {
                mC = atom;
            } else if ("O".equals(atom.GetName())) {
                mO = atom;
            } else {
                mSideChain.add(atom);
            }
        }

        // assign the Hydrogen
        mH = new MAtom(GetN());

        if (mType != kProline && mPrev != null) {
            MAtom pc = mPrev.GetC();
            MAtom po = mPrev.GetO();

            double CODistance = Primitives3D.Distance(pc, po);

            mH.mLoc.mX += (pc.mLoc.mX - po.mLoc.mX) / CODistance;
            mH.mLoc.mY += (pc.mLoc.mY - po.mLoc.mY) / CODistance;
            mH.mLoc.mZ += (pc.mLoc.mZ - po.mLoc.mZ) / CODistance;
        }

        // update the box containing all atoms
        mBox[0] = new MPoint();
        mBox[1] = new MPoint();
        mBox[0].mX = mBox[0].mY = mBox[0].mZ = Double.MAX_VALUE;
        mBox[1].mX = mBox[1].mY = mBox[1].mZ = Double.MIN_VALUE;

        ExtendBox(mN, kRadiusN + 2 * kRadiusWater);
        ExtendBox(mCA, kRadiusCA + 2 * kRadiusWater);
        ExtendBox(mC, kRadiusC + 2 * kRadiusWater);
        ExtendBox(mO, kRadiusO + 2 * kRadiusWater);
        for (MAtom atom : mSideChain) {
            ExtendBox(atom, kRadiusSideAtom + 2 * kRadiusWater);
        }

        mRadius = mBox[1].mX - mBox[0].mX;
        if (mRadius < mBox[1].mY - mBox[0].mY) {
            mRadius = mBox[1].mY - mBox[0].mY;
        }
        if (mRadius < mBox[1].mZ - mBox[0].mZ) {
            mRadius = mBox[1].mZ - mBox[0].mZ;
        }

        mCenter.mX = (mBox[0].mX + mBox[1].mX) / 2;
        mCenter.mY = (mBox[0].mY + mBox[1].mY) / 2;
        mCenter.mZ = (mBox[0].mZ + mBox[1].mZ) / 2;

        if (VERBOSE > 3) {
            System.out.println("Created residue " + mN.mResName);
        }
    }
    
    MResidue(MResidue residue) {
        mChainID = residue.mChainID;
	mPrev = null;
	mNext = null;
	mSeqNumber = residue.mSeqNumber;
	mNumber = residue.mNumber;
	mType = residue.mType;
	mSSBridgeNr = residue.mSSBridgeNr;
	mAccessibility = residue.mAccessibility;
	mSecondaryStructure = residue.mSecondaryStructure;
	mC = residue.mC;
	mN = residue.mN;
	mCA = residue.mCA;
	mO = residue.mO;
	mH = residue.mH;
	mSideChain = residue.mSideChain;
	mSheet = residue.mSheet;
	mBend = residue.mBend;
	mCenter = residue.mCenter;
	mRadius = residue.mRadius;
        
        mHBondDonor = Arrays.copyOf(residue.mHBondDonor, residue.mHBondDonor.length);
        mHBondAcceptor = Arrays.copyOf(residue.mHBondAcceptor, residue.mHBondAcceptor.length);
        mBetaPartner = Arrays.copyOf(residue.mBetaPartner, residue.mBetaPartner.length);
        mHelixFlags = Arrays.copyOf(residue.mHelixFlags, residue.mHelixFlags.length);
        mBox = Arrays.copyOf(residue.mBox, residue.mBox.length);
    }
    
    String GetChainID() {
        return mChainID;
    }

    MResidueType GetType() {
        return mType;
    }

    MAtom GetCAlpha() {
        return mCA;
    }

    MAtom GetC() {
        return mC;
    }

    MAtom GetN() {
        return mN;
    }

    MAtom GetO() {
        return mO;
    }

    MAtom GetH() {
        return mH;
    }

    void SetSecondaryStructure(MSecondaryStructure inSS) {
        mSecondaryStructure = inSS;
    }

    MSecondaryStructure GetSecondaryStructure() {
        return mSecondaryStructure;
    }
    
    MResidue Next() {
        return mNext;
    }

    MResidue Prev() {
        return mPrev;
    }

    void SetPrev(MResidue inResidue) {
        mPrev = inResidue;
        mPrev.mNext = this;
    }
    
    void SetSheet(int inSheet) {
        mSheet = inSheet;
    }
    
    int GetSheet() {
        return mSheet;
    }

    boolean IsBend() {
        return mBend;
    }

    
    void SetBend(boolean inBend) {
        mBend = inBend;
    }
    
    void SetSSBridgeNr(int inBridgeNr) throws DSSPException {
        if (mType != kCysteine) {
            throw new DSSPException("Only cysteine residues can form sulphur bridges");
        }
        mSSBridgeNr = inBridgeNr;
    }
    
    int GetSSBridgeNr() throws DSSPException {
        if (mType != kCysteine) {
            throw new DSSPException("Only cysteine residues can form sulphur bridges");
        }
        return mSSBridgeNr;
    }

    int GetSeqNumber() {
        return mSeqNumber;
    }

    String GetInsertionCode() {
        return mInsertionCode;
    }

    void SetNumber(int inNumber) {
        mNumber = inNumber;
    }
    int GetNumber() {
        return mNumber;
    }
    
    static boolean NoChainBreak(MResidue from, MResidue to) {
        boolean result = true;
        for (MResidue r = from; result && r != to; r = r.mNext) {
            MResidue next = r.mNext;
            if (next == null) {
                result = false;
            } else {
                result = next.mNumber == r.mNumber + 1;
            }
        }
        return result;
    }
    
    void SetChainID(String inChainID) {
        mChainID = inChainID;

        mC.SetChainID(inChainID);
        mCA.SetChainID(inChainID);
        mO.SetChainID(inChainID);
        mN.SetChainID(inChainID);
        mH.SetChainID(inChainID);
        for (MAtom a : mSideChain) {
            a.SetChainID(inChainID);
        }
    }

    boolean ValidDistance(MResidue inNext) {
        return Primitives3D.Distance(GetC(), inNext.GetN()) <= kMaxPeptideBondLength;
    }

    static boolean TestBond(MResidue a, MResidue b) {
        return a.TestBond(b);
    }
    
    boolean TestBond(MResidue other) {
        return (mHBondAcceptor[0].residue == other && mHBondAcceptor[0].energy < kMaxHBondEnergy)
                || (mHBondAcceptor[1].residue == other && mHBondAcceptor[1].energy < kMaxHBondEnergy);
    }
    
    double Phi() {
        double result = 360;
        if (mPrev != null && NoChainBreak(mPrev, this)) {
            result = Primitives3D.DihedralAngle(mPrev.GetC(), GetN(), GetCAlpha(), GetC());
        }
        return result;
    }

    double Psi() {
        double result = 360;
        if (mNext != null && NoChainBreak(this, mNext)) {
            result = Primitives3D.DihedralAngle(GetN(), GetCAlpha(), GetC(), mNext.GetN());
        }
        return result;
    }

    static class Alpha {
        
        double alpha;
        char chirality;

        public Alpha(double alpha, char chirality) {
            this.alpha = alpha;
            this.chirality = chirality;
        }
        
    }
    
    Alpha Alpha() {
        double alhpa = 360;
        char chirality = ' ';

        MResidue nextNext = (mNext != null) ? mNext.Next() : null;
        if (mPrev != null && nextNext != null && NoChainBreak(mPrev, nextNext)) {
            alhpa = Primitives3D.DihedralAngle(mPrev.GetCAlpha(), GetCAlpha(), mNext.GetCAlpha(), nextNext.GetCAlpha());
            if (alhpa < 0) {
                chirality = '-';
            } else {
                chirality = '+';
            }
        }
        return new Alpha(alhpa, chirality);
    }
    
    double Kappa() {
        double result = 360;
        MResidue prevPrev = mPrev != null ? mPrev.Prev() : null;
        MResidue nextNext = mNext != null ? mNext.Next() : null;
        if (prevPrev != null && nextNext != null && NoChainBreak(prevPrev, nextNext)) {
            double ckap = Primitives3D.CosinusAngle(GetCAlpha(), prevPrev.GetCAlpha(), nextNext.GetCAlpha(), GetCAlpha());
            double skap = Math.sqrt(1 - ckap * ckap);
            result = Math.atan2(skap, ckap) * 180 / kPI;
        }
        return result;
    }
    
    double TCO() {
        double result = 0;
        if (mPrev != null && NoChainBreak(mPrev, this)) {
            result = Primitives3D.CosinusAngle(GetC(), GetO(), mPrev.GetC(), mPrev.GetO());
        }
        return result;
    }
    
    void SetBetaPartner(int n, MResidue inResidue, int inLadder, boolean inParallel) {
        assert (n == 0 || n == 1);

        mBetaPartner[n].residue = inResidue;
        mBetaPartner[n].ladder = inLadder;
        mBetaPartner[n].parallel = inParallel;
    }

    MBridgeParner GetBetaPartner(int n) {
        assert (n == 0 || n == 1);
        return mBetaPartner[n];
    }

    MHelixFlag GetHelixFlag(int inHelixStride) {
        assert (inHelixStride == 3 || inHelixStride == 4 || inHelixStride == 5);
        return mHelixFlags[inHelixStride - 3];
    }

    boolean IsHelixStart(int inHelixStride) {
        assert (inHelixStride == 3 || inHelixStride == 4 || inHelixStride == 5);
        return mHelixFlags[inHelixStride - 3] == helixStart || mHelixFlags[inHelixStride - 3] == helixStartAndEnd;
    }

    void SetHelixFlag(int inHelixStride, MHelixFlag inHelixFlag) {
        assert (inHelixStride == 3 || inHelixStride == 4 || inHelixStride == 5);
        mHelixFlags[inHelixStride - 3] = inHelixFlag;
    }
    
    HBond[] Donor() {
        return mHBondDonor;
    }

    HBond[] Acceptor() {
        return mHBondAcceptor;
    }

    // TODO: use the angle to improve bond energy calculation.
    static double CalculateHBondEnergy(MResidue inDonor, MResidue inAcceptor) {
        double result = 0;

        if (inDonor.mType != kProline) {
            double distanceHO = Primitives3D.Distance(inDonor.GetH(), inAcceptor.GetO());
            double distanceHC = Primitives3D.Distance(inDonor.GetH(), inAcceptor.GetC());
            double distanceNC = Primitives3D.Distance(inDonor.GetN(), inAcceptor.GetC());
            double distanceNO = Primitives3D.Distance(inDonor.GetN(), inAcceptor.GetO());

            if (distanceHO < kMinimalDistance || distanceHC < kMinimalDistance || distanceNC < kMinimalDistance || distanceNO < kMinimalDistance) {
                result = kMinHBondEnergy;
            } else {
                result = kCouplingConstant / distanceHO - kCouplingConstant / distanceHC + kCouplingConstant / distanceNC - kCouplingConstant / distanceNO;
            }

            // DSSP compatibility mode:
            result = /*bm::round*/ Math.round(result * 1000) / 1000.0;

            if (result < kMinHBondEnergy) {
                result = kMinHBondEnergy;
            }
        }

        // update donor
        if (result < inDonor.mHBondAcceptor[0].energy) {
            inDonor.mHBondAcceptor[1] = new HBond(inDonor.mHBondAcceptor[0]);
            inDonor.mHBondAcceptor[0].residue = inAcceptor;
            inDonor.mHBondAcceptor[0].energy = result;
        } else if (result < inDonor.mHBondAcceptor[1].energy) {
            inDonor.mHBondAcceptor[1].residue = inAcceptor;
            inDonor.mHBondAcceptor[1].energy = result;
        }

        // and acceptor
        if (result < inAcceptor.mHBondDonor[0].energy) {
            inAcceptor.mHBondDonor[1] = new HBond(inAcceptor.mHBondDonor[0]);
            inAcceptor.mHBondDonor[0].residue = inDonor;
            inAcceptor.mHBondDonor[0].energy = result;
        } else if (result < inAcceptor.mHBondDonor[1].energy) {
            inAcceptor.mHBondDonor[1].residue = inDonor;
            inAcceptor.mHBondDonor[1].energy = result;
        }

        return result;
    }
    
    MBridgeType TestBridge(MResidue test) { // I.   a   d   II. a   d		parallel    
        MResidue a = mPrev;                 //        \		  /
        MResidue b = this;                  //      b   e       b   e
        MResidue c = mNext;                 //        /	          \                      ..
        MResidue d = test.mPrev;            //      c   f       c   f
        MResidue e = test;                  //
        MResidue f = test.mNext;            // III. a <- f  IV. a     f		antiparallel
                                            //                                   
        MBridgeType result = btNoBridge;    //      b    e      b <-> e                  
                                            //
                                            //      c -> d      c     d

        if (a != null && c != null && NoChainBreak(a, c) && d != null && f != null && NoChainBreak(d, f)) {
            if ((TestBond(c, e) && TestBond(e, a)) || (TestBond(f, b) && TestBond(b, d))) {
                result = btParallel;
            } else if ((TestBond(c, d) && TestBond(f, a)) || (TestBond(e, b) && TestBond(b, e))) {
                result = btAntiParallel;
            }
        }

        return result;
    }
    
    void ExtendBox(MAtom atom, double inRadius) {
        if (mBox[0].mX > atom.mLoc.mX - inRadius) {
            mBox[0].mX = atom.mLoc.mX - inRadius;
        }
        if (mBox[0].mY > atom.mLoc.mY - inRadius) {
            mBox[0].mY = atom.mLoc.mY - inRadius;
        }
        if (mBox[0].mZ > atom.mLoc.mZ - inRadius) {
            mBox[0].mZ = atom.mLoc.mZ - inRadius;
        }
        if (mBox[1].mX < atom.mLoc.mX + inRadius) {
            mBox[1].mX = atom.mLoc.mX + inRadius;
        }
        if (mBox[1].mY < atom.mLoc.mY + inRadius) {
            mBox[1].mY = atom.mLoc.mY + inRadius;
        }
        if (mBox[1].mZ < atom.mLoc.mZ + inRadius) {
            mBox[1].mZ = atom.mLoc.mZ + inRadius;
        }
    }

}
