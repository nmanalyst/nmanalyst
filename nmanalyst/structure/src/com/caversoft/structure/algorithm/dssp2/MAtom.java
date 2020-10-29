package com.caversoft.structure.algorithm.dssp2;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class MAtom {

    long mSerial;
    String mName;
    char mAltLoc;
    String mResName;
    String mChainID;
    int mResSeq;
    String mICode;
    MAtomType mType;
    MPoint mLoc = new MPoint();
    double mOccupancy;
    double mTempFactor;
    String mElement;
    int mCharge;

    MAtom() {
        
    }
    
    MAtom(MAtom atom) {
        mSerial = atom.mSerial;
        mName = atom.mName;
        mAltLoc = atom.mAltLoc;
        mResName = atom.mResName;
        mChainID = atom.mChainID;
        mResSeq = atom.mResSeq;
        mICode = atom.mICode;
        mType = atom.mType;
        mLoc = new MPoint(atom.mLoc);
        mOccupancy = atom.mOccupancy;
        mTempFactor = atom.mTempFactor;
        mElement = atom.mElement;
        mCharge = atom.mCharge;
    }
    
    void SetChainID(String inChainID) {
        mChainID = inChainID;
    }

    String GetName() {
        return mName;
    }

    MPoint asMPoint() {
        return mLoc;
    }
    
}
