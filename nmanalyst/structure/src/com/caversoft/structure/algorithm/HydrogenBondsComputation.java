package com.caversoft.structure.algorithm;

import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import java.util.*;
import javax.vecmath.Vector3f;

/**
 * Algorithm for detection of hydrogen bonds.
 *
 * @author Matej Ruzon <author26@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class HydrogenBondsComputation {

    private static final float CONSTANT = 3.2f;

    //TODO Structure parameter
    public static void computeHydrogenBonds(Structure structure) {

        Vector3f v;
        Vector3f v1;
        Vector3f v2;
        for (Atom a : structure.getAtoms()) {
            if (a.getElement() == 1) {
                v = a.getFirstSnapshotPosition();
                for (Iterator<Bond> it1 = a.getBonds().iterator(); it1.hasNext();) {
                    Bond b = it1.next();
                    Atom a1 = b.getOtherAtom(a);
                    v1 = a1.getFirstSnapshotPosition();
                    for (Iterator<Atom> it2 = nearAtoms(structure, v1.x, v1.y, v1.z).iterator(); it2.hasNext();) {
                        Atom a2 = it2.next();
                        v2 = a2.getFirstSnapshotPosition();
                        if (checkFreeElectronPairs(a2) && checkBondAngle(v, v1, v2)) {
                            Bond hBond = new Bond(a, a2);
                            structure.addHydrogenBond(hBond);
                        }
                    }
                }
            }
        }
    }

    private static boolean checkBondAngle(Vector3f v, Vector3f v1, Vector3f v2) {
        double l1x = v1.x - v.x;
        double l1y = v1.y - v.y;
        double l2x = v2.x - v.x;
        double l2y = v2.y - v.y;
        double ang1 = Math.atan2(l1y, l1x);
        double ang2 = Math.atan2(l2y, l2x);
        double angle = Math.toDegrees((ang2 - ang1));
        if (angle >= 0) {
            if ((180 >= angle) && (110 <= angle)) {
                return true;
            } else {
                return false;
            }
        } else {
            if ((-110 >= angle) && (-180 <= angle)) {
                return true;
            } else {
                return false;
            }
        }
    }

    private static boolean checkFreeElectronPairs(Atom atom) {
        int valenceElectrons = Chemistry.getAtomType(atom.getElement()).getValenceElectrons();
        int i = 0;
        try {
            for (Bond bond : atom.getBonds()) {
                i += 1 * (bond.getArity());
            }
        } catch (NullPointerException e) {
            i = 0;
        }
        if ((valenceElectrons - i) >= 2) {
            return true;
        } else {
            return false;
        }
    }

    //TODO parameter Structure structure
    public static List<Atom> nearAtoms(Structure structure, float x1, float y1, float z1) {
        List<Atom> nearAtoms = new LinkedList<>();
        //float constant = (float) 3.2;
        float x2;
        float y2;
        float z2;
        for (Atom atom : structure.getAtoms()) {
            int an = atom.getElement();
            if ((an == 7) || (an == 8) || (an == 9)) {
                x2 = atom.getFirstSnapshotPosition().x;
                y2 = atom.getFirstSnapshotPosition().y;
                z2 = atom.getFirstSnapshotPosition().z;
                if ((Math.sqrt(((x2 - x1) * (x2 - x1)) + ((y2 - y1) * (y2 - y1)) + ((z2 - z1) * (z2 - z1)))) <= CONSTANT) {
                    nearAtoms.add(atom);
                }
            }
        }
        return nearAtoms;
    }
}
