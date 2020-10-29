package com.caversoft.structure.algorithm.dssp2;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class MPoint {

    double mX, mY, mZ;

    MPoint() {
        
    }
    
    MPoint(MPoint point) {
        this(point.mX, point.mY, point.mZ);
    }
    
    MPoint(double x, double y, double z) {
        mX = x;
        mY = y;
        mZ = z;
    }
    
    MPoint sub(MPoint other) {
        return new MPoint(mX - other.mX, mY - other.mY, mZ - other.mZ);
    }

}
