package cz.caver.controller.algorithm.tunnelVisualisation;

import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import javax.vecmath.Vector3f;

/**
 *
 * @author Matúš
 */
class HexPathVertex extends PathVertex {
    private Atom neighbAtom;
    private Atom farAtom;

    public HexPathVertex(Atom atom, Atom neighbAtom, Atom farAtom, int frame) {
        super(atom, frame);
        this.neighbAtom = neighbAtom;
        this.farAtom = farAtom;
    }

    public HexPathVertex(PathVertex v1, PathVertex v2, int gateCount) {
        super(v1, v2, gateCount);
        neighbAtom = ((HexPathVertex)v1).neighbAtom;
        farAtom = ((HexPathVertex)v1).farAtom;
    }
    
    private float distFromFarAtom(Vector3f pt) {
        Vector3f tmp = new Vector3f(pt);
        tmp.sub(farAtom.getPosition());
        return tmp.length();
    }

    @Override
    public Vector3f getPosition() {
        Vector3f pos = new Vector3f(getAtom().getPosition(frame));
        Vector3f dir = new Vector3f(neighbAtom.getPosition(frame));
        dir.sub(pos);
        float r = Chemistry.getElementVDWRadius(getAtom());
        float rn = Chemistry.getElementVDWRadius(neighbAtom);
        float d = dir.length();
        dir.normalize();
        if (r + rn > d) { // ak sa atomy na tejto hrane pretinaju, vratime ich priesecnik
            // priesecnik dvoch kruznic podla http://paulbourke.net/geometry/2circle/
            float a = (r*r - rn*rn + d*d)/(2*d);
            float h = (float) Math.sqrt(r*r-a*a);
            dir.normalize();
            dir.scale(a);
            pos.add(dir);
            Vector3f dir2 = new Vector3f(farAtom.getPosition(frame));
            dir2.sub(pos);
            Vector3f norm = new Vector3f();
            norm.cross(dir, dir2);
            dir2.cross(dir, norm);
            dir2.normalize();
            dir2.scale(h);
            Vector3f pos2 = new Vector3f(pos);
            pos.add(dir2);
            pos2.sub(dir2);
            if (distFromFarAtom(pos) < distFromFarAtom(pos2)) {
                return pos;
            } else {
                return pos2;
            }
        } else { // normalne
            dir.scale(r);
            pos.add(dir);
            return pos;
        }
    }

    public Atom getNeighbAtom() {
        return neighbAtom;
    }
}
