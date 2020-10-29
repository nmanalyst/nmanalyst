package cz.caver.controller.algorithm.tunnelVisualisation;

import com.caversoft.core.math.Interpolation;
import com.caversoft.core.math.geometry.utilities.VectorUtilities;
import com.caversoft.structure.primary.Atom;
import javax.vecmath.Matrix3f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Matúš
 */
class PathVertex {
    private Atom atom;
    private PathVertex endState;
    private PathVertex prevState = null;
    private PathVertex nextState = null;
    private Vector3f center = new Vector3f();
    private int centerW = 0;
    private Vector3f interpolatedPosition = null;
    private float phi;
    protected int frame;
    private int gateCount;
    
    private int firstGateway;
    private int lastGateway;
    
    private static float JUMP_TRESHOLD = 5f;

    public PathVertex(Atom atom, int frame) {
        this.atom = atom;
        this.frame = frame;
    }

    public PathVertex(PathVertex v1, PathVertex v2, int gateCount) {
        this.atom = v1.getAtom();
        this.center = v1.getCenter();
        this.centerW = 1;
        this.frame = v1.frame;
        endState = v2;
        this.gateCount = gateCount;
    }
    
    public PathVertex(PathVertex v1, PathVertex v2, PathVertex v3, PathVertex v4, int gateCount) {
        this.atom = v2.getAtom();
        this.center = v2.getCenter();
        this.centerW = 1;
        this.frame = v2.frame;
        endState = v3;
        prevState = new PathVertex(v1, v2, gateCount);
        nextState = new PathVertex(v3, v4, gateCount);
        this.gateCount = gateCount;
    }

    public float getDistFromEdges() {
        return 1f-Math.abs(firstGateway+lastGateway-gateCount)/(float)gateCount;
    }
    
    public boolean isLowerHalf() {
        return firstGateway+lastGateway < gateCount;
    }
    
    public Atom getAtom() {
        return atom;
    }

    public Atom getAtom2() {
        if (endState == null) {
            return null;
        }
        return endState.getAtom();
    }
    
    public float getCollapseParam(float t) {
        if (atom == endState.atom) {
            return -1;
        }
        Vector3f dist = new Vector3f(getCenter());
        dist.sub(endState.getCenter());
        if (dist.length() < JUMP_TRESHOLD) {
            return -1;
        }
        if (t <= 0.5) {
            float t2 = (t*2-getDistFromEdges()*0.8f)*5;
            if (t2 < 0) t2 = 0;
            if (t2 > 1) t2 = 1;
            return t2;
        } else {
            float t2 = ((1-t)*2-getDistFromEdges()*0.8f)*5;
            if (t2 < 0) t2 = 0;
            if (t2 > 1) t2 = 1;
            return t2;
        }
    }
    
    private Vector3f calculatePhiAndNormal(PathVertex prevVert, PathVertex nextVert, float prevAngle) {
        Vector3f dist = new Vector3f(getCenter());
        dist.sub(endState.getCenter());
        if (atom != endState.atom && dist.length() >= JUMP_TRESHOLD) {
            phi = 0;
            return null;
        }
        Vector3f v1 = new Vector3f(getPosition());
        Vector3f v2 = new Vector3f(endState.getPosition());
        v1.sub(getCenter());
        v2.sub(endState.getCenter());
        phi = v1.angle(v2);
        Vector3f normal = new Vector3f();
        normal.cross(v1, v2);
        
        Vector3f normalEst = new Vector3f(nextVert.getCenter());
        normalEst.sub(prevVert.getCenter());
        
        float nl = normal.length();
        if (nl == 0 || Float.isNaN(nl)) {
            normal = new Vector3f(normalEst);
        }
        normal.normalize();
        if (normalEst.angle(normal) > Math.PI/2f) {
            phi = -phi;
            normal.negate();
        }
        //System.out.println("Prev angle: " + prevAngle);
        //System.out.print(Math.round(phi*180/Math.PI));
        while (Math.abs(phi - prevAngle) > Math.PI) {
            if (phi < prevAngle) {
                phi += Math.PI*2;
            } else if (phi > prevAngle) {
                phi -= Math.PI*2;
            }
            //System.out.print("->" + Math.round(phi*180/Math.PI));
        }
        //System.out.println("");
        return normal;
    }
    
    public void calculateInterpolation(float t, PathVertex prevVert, PathVertex nextVert, float prevAngle, float prevPrevAngle, float nextPrevAngle, Vector3f collapsePoint) {
//        if (interpolatedPosition != null) {
//            return;
//        }
//        if (atom == nextState.atom) {
//            phi = 0;
//            interpolatedPosition = getPosition();
//            return;
//        }
        
        // presun skokom
        float tc = getCollapseParam(t);
        if (tc >= 0) {
            interpolatedPosition = new Vector3f();
            if (t <= 0.5) {
                interpolatedPosition.interpolate(getPosition(), collapsePoint, tc);
            } else {
                interpolatedPosition.interpolate(endState.getPosition(), collapsePoint, tc);
            }
            phi = 0;
            return;
        }
        
        // presun interpolaciou
        Vector3f normal = calculatePhiAndNormal(prevVert, nextVert, prevAngle);
        float phiDest;
        float rDest;
        
        Vector3f v1 = new Vector3f(getPosition());
        Vector3f v2 = new Vector3f(endState.getPosition());
        v1.sub(getCenter());
        v2.sub(endState.getCenter());
        float r1 = v1.length();
        float r2 = v2.length();
        
        if (prevState == null) {
            // linearna interpolacia
            phiDest = phi*t;
            rDest = r1*(1-t) + r2*t;
        } else {
            // kubicka interpolacia
            prevState.calculatePhiAndNormal(prevVert.prevState, nextVert.prevState, prevPrevAngle);
            nextState.calculatePhiAndNormal(prevVert.nextState, nextVert.nextState, nextPrevAngle);
            
//            System.out.println(prevState.frame + " " + frame + " " + endState.frame + " " + nextState.frame);
            
            phiDest = Interpolation.hermitInterpolate(0, phi, -prevState.phi, phi+nextState.phi, t);
//            if (Math.abs(getDistFromEdges()) == 1) {
//                System.out.println(-prevState.phi + " " + phi + " " + (phi+nextState.phi));
//                System.out.println("");
//            }
            
            Vector3f v0 = new Vector3f(prevState.getPosition());
            Vector3f v3 = new Vector3f(nextState.getPosition());
            v0.sub(prevState.getCenter());
            v3.sub(nextState.getCenter());
            float r0 = v0.length();
            float r3 = v3.length();
            rDest = Interpolation.hermitInterpolate(r1, r2, r0, r3, t);
        }
        
        Matrix3f rotation = VectorUtilities.getRotationMatrix(normal, phiDest);
        rotation.transform(v1);
        v1.scale(rDest/r1);
//        v2.sub(v1);
//        System.out.println(v2.length() < 0.0001 ? "OK" : "FAIL");
        v1.add(getInterpolatedCenter(t));
        interpolatedPosition = v1;
    }
        
//    public Vector3f getInterpolatedPosition(float t) {        
//        Vector3f v = new Vector3f();
//        v.interpolate(getPosition(), nextState.getPosition(), t);
//        return v;
//    }
    
    public Vector3f getPosition() {
        return atom.getPosition(frame);
    }

    public Vector3f getInterpolatedPosition() {
        return interpolatedPosition;
    }

    public float getInterpolatedAngle() {
        return phi;
    }
    
    public float getPrevStateInterpolatedAngle() {
        if (prevState == null) {
            return Float.NaN;
        }
        return prevState.phi;
    }
    
    public float getNextStateInterpolatedAngle() {
        if (nextState == null) {
            return Float.NaN;
        }
        return nextState.phi;
    }
    
    public int getLastGateway() {
        return lastGateway;
    }

    public void setLastGateway(int lastGateway) {
        this.lastGateway = lastGateway;
    }

    public int getFirstGateway() {
        return firstGateway;
    }

    public void setFirstGateway(int firstGateway) {
        this.firstGateway = firstGateway;
    }
    
    public void addCenter(Vector3f pos) {
        center.add(pos);
        centerW++;
    }

    public Vector3f getCenter() {
        if (centerW > 1) {
            center.scale(1/(float)centerW);
            centerW = 1;
        }
        return center;
    }
    
    public Vector3f getEndStateCenter() {
        return endState.getCenter();
    }
    
    public Vector3f getInterpolatedCenter(float t) {
        if (prevState == null) {
            Vector3f iCtr = new Vector3f();
            iCtr.interpolate(getCenter(), endState.getCenter(), t);
            return iCtr;
        } else {
            return Interpolation.hermitInterpolate(getCenter(), endState.getCenter(), 
                    prevState.getCenter(), nextState.getCenter(), t);
        }
    }

    boolean isInterpolated() {
        return interpolatedPosition != null;
    }
}
