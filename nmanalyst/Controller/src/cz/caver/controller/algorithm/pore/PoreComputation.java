package cz.caver.controller.algorithm.pore;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.caver2.math.Distance;
import cz.caver.caver2.math.VectorMath;
import cz.caver.controller.devel.DebugSphereManager;
import cz.caver.controller.selection.SelectionHelper;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.vecmath.Matrix3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PoreComputation {

    private static Random rnd = new Random();

    /**
     *
     * @param structure
     * @param tr
     * @param m
     */
    private void rotateStructure(Structure structure, Vector3f tr, Matrix3f m) {
        for (int snapId = 0; snapId < structure.getSnapshotCount(); snapId++) {
            for (Atom a : structure.getAllAtoms()) {
                Vector3f pos = a.getPosition(snapId);
                pos.sub(tr);
                m.transform(pos);
                pos.add(tr);
                a.setPosition(snapId, pos);
            }
        }
    }

    private Matrix3f getRotation(Vector3f s, Vector3f e) {
        Vector3f pos1 = s;
        Vector3f pos2 = e;

        Vector3f dir = new Vector3f(pos2);
        dir.sub(pos1);
        dir.normalize();

        Vector3f up = new Vector3f(0, 1, 0);

        Matrix3f m = VectorMath.makeMatrix(dir, up);

        return m;
    }

    private void rotateTunnelResult(TunnelResult tr, Vector3f translation, Matrix3f m) {
        for (Tunnel t : tr.getTunnels()) {
            for (TunnelSnapshot ts : t.getTunnelSnapshots()) {
                for (Vector4f sphere : ts.getSpheres()) {
                    Vector3f pos = new Vector3f(sphere.x, sphere.y, sphere.z);
                    pos.sub(translation);
                    m.transform(pos);
                    pos.add(translation);
                    sphere.x = pos.x;
                    sphere.y = pos.y;
                    sphere.z = pos.z;
                }
            }
        }
    }

    /**
     *
     * @param structure
     * @param params
     * @return
     */
    private Collection<Atom> filterAtoms(Structure structure, PoreComputationParams params) {
        Set<Atom> atoms = new HashSet<>();

        // filter according to all residues
        for (Residue r : structure.getResidues()) {
            if ((params.getExcludedResiduesExact() != null && params.getExcludedResiduesExact().contains(r.getChainSequenceIdef()))
                    || (params.getExcludedResiduesTypes() != null && r.getType() != null && params.getExcludedResiduesTypes().contains(r.getType().getName()))) {
                continue;
            }

            atoms.addAll(r.getAllAtoms());
        }

        // filter atoms
        Set<Atom> finalSet = new HashSet<>();
        for (Atom a : atoms) {
            if (params.getExcludedResiduesExact() == null || !params.getExcludedAtomsExact().contains(a.getId())) {
                finalSet.add(a);
            }
        }

        return finalSet;
    }

    /**
     *
     * @param structure
     * @param start
     * @param end
     * @param params
     * @return
     */
    public TunnelResult computePore(Structure structure, Vector3f start, Vector3f end, PoreComputationParams params) {
        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        SiteController siteController = Lookup.getDefault().lookup(SiteController.class);

        // rotates the structure
        Matrix3f m = getRotation(start, end);
        rotateStructure(structure, params.getTranslation(), m);

        // rotates the starting and ending points
        start.sub(params.getTranslation());
        m.transform(start);
        start.add(params.getTranslation());

        end.sub(params.getTranslation());
        m.transform(end);
        end.add(params.getTranslation());

        Collection<Atom> atoms = filterAtoms(structure, params);

        // start and end points optimization
        start.x = StructureHelper.getMin(atoms).x;
        end.x = StructureHelper.getMax(atoms).x;

        Site site = new Site(structure, SiteSource.CUSTOM);
        site.setPosition(start);
        TunnelResult tr = new TunnelResult(tunnelController.generateTunnelResultId(), site, new HashSet<String>());

        // selection of atoms test
        if (params.getTestGenerateAtomsSets()) {
            testSelectionOfAtoms(tr, structure, start, end, params);
        }

        Tunnel t = new Tunnel(0); //tunnelController.generateTunnelId());
        t.setPore(true);
        // FIXME use color controller and color profile
//        t.setColor(getRandomColor());
        tr.addTunnel(t);

        for (int i = 0; i < structure.getSnapshotCount(); i++) {
            tr.getFilenames().put(i, structure.getSourceFileName(i));

            TunnelSnapshot ts = computePoreAt1(atoms, start, end, i, params);

            t.addTunnelSnapshot(ts);
        }

        m.transpose();

        rotateTunnelResult(tr, params.getTranslation(), m);

        // transforms back startign and ending points
        start.sub(params.getTranslation());
        m.transform(start);
        start.add(params.getTranslation());

        end.sub(params.getTranslation());
        m.transform(end);
        end.add(params.getTranslation());

        // rotates back the structure
        rotateStructure(structure, params.getTranslation(), m);

        return tr;
    }

    /**
     *
     * @param structure
     * @param start
     * @param end
     * @param snapId
     * @param params
     * @return
     */
    private TunnelSnapshot computePoreAt(Structure structure, Vector3f start, Vector3f end, int snapId, PoreComputationParams params) {

        Vector3f norm = VectorMath.minus(end, start);
        norm.normalize();

        float dist = Distance.dist(start, end);

        float scale = 1f;
        Vector3f endShift = new Vector3f(norm.x * scale, norm.y * scale, norm.z * scale);
        Vector3f shift = new Vector3f(norm.x * params.getSampling(), norm.y * params.getSampling(), norm.z * params.getSampling());

        Vector3f newStart = new Vector3f(start);
        Vector3f newEnd = new Vector3f(start);
        newEnd.add(endShift);

        TunnelSnapshot ts = new TunnelSnapshot(0, snapId);
        for (float d = 0; d < dist; d += params.getSampling()) {

            Collection<Atom> atoms = selectAtomsIntersectingPlane(newStart, newEnd, structure.getAtoms(), 0);
            if (!atoms.isEmpty()) {
                float ad = distanceToClosestAtom(newStart, atoms, snapId);
                ts.addSphere(VectorMath.toVector4f(newStart, ad));
            }

            newStart.add(shift);
            newEnd = new Vector3f(newStart);
            newEnd.add(endShift);
        }

        return ts;
    }

    private TunnelSnapshot computePoreAt1(Collection<Atom> allAtoms, Vector3f start, Vector3f end, int snapId, PoreComputationParams params) {

        params.setSampling(0.5f);

        Vector3f norm = VectorMath.minus(end, start);
        norm.normalize();

        float dist = Distance.dist(start, end);

        float scale = 1f;
        Vector3f endShift = new Vector3f(norm.x * scale, norm.y * scale, norm.z * scale);
        Vector3f shift = new Vector3f(norm.x * params.getSampling(), norm.y * params.getSampling(), norm.z * params.getSampling());

        Vector3f newStart = new Vector3f(start);
        Vector3f newEnd = new Vector3f(start);
        newEnd.add(endShift);

        Vector3f vect;
        float z;
        float y;
        Atom atom;

        float ad = 1;
        float add = 0.01f;
        TunnelSnapshot ts = new TunnelSnapshot(0, snapId);
        ts.setContactAtoms(new ArrayList<Set<Atom>>());
        for (float d = 0; d < dist; d += params.getSampling()) {

            Collection<Atom> atoms = selectAtomsIntersectingPlane(newStart, newEnd, allAtoms, snapId);
            atom = closestAtom(newStart, atoms, snapId);

            if (atom == null) {
                continue;
            }

            ad = Distance.dist(atom.getPosition(snapId), newStart) - atom.getType().getVDWRadius();
            while (true) {
                vect = new Vector3f(atom.getPosition(snapId));
                vect = new Vector3f(vect.x * scale, vect.y * scale, vect.z * scale);
                if ((newStart.y - vect.y) < 0) {
                    y = -add;
                } else {
                    y = add;
                }
                if ((newStart.z - vect.z) < 0) {
                    z = -add;
                } else {
                    z = add;
                }

                newStart = new Vector3f(newStart.x * scale, (newStart.y + y) * scale, (newStart.z + z) * scale);

                float ad1 = Distance.dist(atom.getPosition(snapId), newStart) - atom.getType().getVDWRadius();
                if (ad1 > ad) {
                    ad = ad1;
                    //add = ad / 100;
                    atom = closestAtom(newStart, atoms, snapId);

                    if (atom == null) {
                        break;
                    }
                } else {
                    break;
                }
            }

            ts.addSphere(VectorMath.toVector4f(newStart, ad));

            ts.getContactAtoms().add(SelectionHelper.selectAtomsWithinDistance(atoms, newStart, ad + 3, snapId));

            newStart.add(shift);
            newEnd = new Vector3f(newStart);
            newEnd.add(endShift);
        }

        return ts;
    }

    private TunnelSnapshot computePoreAt2(Structure structure, Vector3f start, Vector3f end, int snapId, PoreComputationParams params) {

        Vector3f norm = VectorMath.minus(end, start);
        norm.normalize();

        float dist = Distance.dist(start, end);

        float scale = 1f;
        Vector3f endShift = new Vector3f(norm.x * scale, norm.y * scale, norm.z * scale);
        Vector3f shift = new Vector3f(norm.x * params.getSampling(), norm.y * params.getSampling(), norm.z * params.getSampling());

        Vector3f newStart = new Vector3f(start);
        Vector3f newEnd = new Vector3f(start);
        newEnd.add(endShift);

        Vector3f vect = null;
        Vector3f vect1;
        float x;
        float y;
        Atom atom;

        List<Vector3f> positions = new ArrayList<>();

        TunnelSnapshot ts = new TunnelSnapshot(0, snapId);
        float scale2 = 0.5f;
        for (float d = 0; d < dist; d += params.getSampling()) {

//            if (d < 60 || d > 60.5f) {
//                newStart.add(shift);
//                newEnd = new Vector3f(newStart);
//                newEnd.add(endShift);
//                continue;
//            }

            Collection<Atom> atoms = selectAtomsIntersectingPlane(newStart, newEnd, structure.getAtoms(), snapId);
            if (!atoms.isEmpty()) {

                atom = closestAtom(newStart, atoms, snapId);
                float ad = Distance.dist(atom.getPosition(snapId), newStart) - atom.getType().getVDWRadius();
                Vector3f updatedStart = new Vector3f(newStart);

                Vector3f bestAttempt = null;
                float bestWidth = 0;

                int attemptCount = 20;
                while (attemptCount-- > 0) {
                    vect = new Vector3f(atom.getPosition(snapId));
                    Vector3f atomVect = new Vector3f(vect);
                    atomVect.sub(updatedStart);
                    atomVect.normalize();

                    Vector3f moveVect = VectorMath.projectVectorToPlane(norm, atomVect);
                    moveVect.normalize();
                    moveVect.negate();

                    updatedStart = new Vector3f(updatedStart.x + moveVect.x * scale2, updatedStart.y + moveVect.y * scale2, updatedStart.z + moveVect.z * scale2);

                    positions.add(new Vector3f(updatedStart));
                    ad = Distance.dist(atom.getPosition(snapId), updatedStart) - atom.getType().getVDWRadius();

                    //if (ad1 > ad) {
                    //ad = ad1;
                    atom = closestAtom(updatedStart, atoms, snapId);

                    if (ad > bestWidth) {
                        bestWidth = ad;
                        bestAttempt = new Vector3f(updatedStart);
                    }
                    //} 
                }

                ts.addSphere(VectorMath.toVector4f(bestAttempt, bestWidth));
            }

            newStart.add(shift);
            newEnd = new Vector3f(newStart);
            newEnd.add(endShift);
        }

        DebugSphereManager dsm = Lookup.getDefault().lookup(DebugSphereManager.class);
        dsm.clearSpheres(structure);
        dsm.clearSphereColors(structure);
        for (int i = 0; i < positions.size(); i++) {
            dsm.addSphere(structure, VectorMath.toVector4f(positions.get(i), 0.2f));
            dsm.addSphereColor(structure, Color.interpolate(Color.RED, Color.GREEN, (float) i / positions.size()));
        }

        return ts;
    }

    private TunnelSnapshot computePoreAt3(Structure structure, Vector3f start, Vector3f end, int snapId, PoreComputationParams params) {

        Vector3f norm = VectorMath.minus(end, start);
        norm.normalize();

        float scale = 2f;
        Vector3f endShift = new Vector3f(norm.x * scale, norm.y * scale, norm.z * scale);
        Vector3f shift = new Vector3f(norm.x * params.getSampling(), norm.y * params.getSampling(), norm.z * params.getSampling());

        Vector3f newStart = new Vector3f(start);
        Vector3f newEnd = new Vector3f(start);
        newEnd.add(endShift);

        Atom atom;
        Vector3f vect;

        List<Vector3f> positions = new ArrayList<>();
        positions.add(new Vector3f(newStart));
        TunnelSnapshot ts = new TunnelSnapshot(0, snapId);
        float scale2 = 2f;
        int steps = 0;
        while (true) {

            Collection<Atom> atoms = selectAtomsIntersectingPlane(newStart, newEnd, structure.getAtoms(), snapId);
            if (!atoms.isEmpty()) {

                atom = closestAtom(newStart, atoms, snapId);
                float ad = Distance.dist(atom.getPosition(snapId), newStart) - atom.getType().getVDWRadius();

                while (true) {
                    vect = new Vector3f(atom.getPosition(snapId));
                    Vector3f atomVect = new Vector3f(vect);
                    atomVect.sub(newStart);
                    atomVect.normalize();

                    Vector3f moveVect = VectorMath.projectVectorToPlane(norm, atomVect);
                    moveVect.normalize();
                    moveVect.negate();

                    Vector3f tmpStart = new Vector3f(newStart.x + moveVect.x * scale2, newStart.y + moveVect.y * scale2, newStart.z + moveVect.z * scale2);

                    float ad1 = Distance.dist(atom.getPosition(snapId), tmpStart) - atom.getType().getVDWRadius();

                    if (ad1 > ad) {
                        ad = ad1;
                        newStart = tmpStart;
                        positions.add(new Vector3f(newStart));
                        atom = closestAtom(newStart, atoms, snapId);
                    } else {
                        break;
                    }

                }

                ts.addSphere(VectorMath.toVector4f(newStart, ad));
            }

            // all atoms are before plane

            if (++steps > 0) {
                break;
            }

            newStart.add(shift);
            newEnd = new Vector3f(newStart);
            newEnd.add(endShift);
        }

        DebugSphereManager dsm = Lookup.getDefault().lookup(DebugSphereManager.class);
        dsm.clearSpheres(structure);
        dsm.clearSphereColors(structure);
        for (int i = 0; i < positions.size(); i++) {
            dsm.addSphere(structure, VectorMath.toVector4f(positions.get(i), 0.2f));
            dsm.addSphereColor(structure, Color.interpolate(Color.RED, Color.GREEN, (float) i / positions.size()));
        }

        return ts;
    }

    /**
     *
     * @param pos
     * @param atoms
     * @param snapId
     * @return
     */
    private float distanceToClosestAtom(Vector3f pos, Collection<Atom> atoms, int snapId) {
        Atom closest = null;
        float scale = 1f;
        float dist = Float.MAX_VALUE;

        for (Atom a : atoms) {
            float tmpDist = Distance.dist(a.getPosition(snapId), pos);
            if (tmpDist < dist) {
                closest = a;
                dist = tmpDist;
            }
        }

        if (atoms.isEmpty() || closest == null) {
            return 0;
        }

        return dist - closest.getType().getVDWRadius();
    }

    /**
     *
     * @return
     */
    /**
     *
     * @param pos
     * @param atoms
     * @param snapId
     * @return
     */
    private Atom closestAtom(Vector3f pos, Collection<Atom> atoms, int snapId) {
        Atom closest = null;
        float scale = 1f;
        float dist = Float.MAX_VALUE;
        Vector3f vect;
        Vector3f vect1;
        float x = 0;
        float y = 0;

        for (Atom a : atoms) {
            float tmpDist = Distance.dist(a.getPosition(snapId), pos);
            if (tmpDist < dist) {
                closest = a;
                dist = tmpDist;
            }
        }

//        if (closest != null) {
//            vect = new Vector3f(closest.getPosition(snapId));
//            vect1 = new Vector3f(vect.x * scale, vect.y * scale, vect.z * scale);
//            if ((pos.y - vect1.y) < 0) {
//                y = -1;
//            } else {
//                y = 1;
//            }
//            if ((pos.x - vect1.x) < 0) {
//                x = -1;
//            } else {
//                x = 1;
//            }
//        }
//
//        vect = new Vector3f(pos.x + x, pos.y + y, pos.z);
//
//        dist = Float.MAX_VALUE;
//
//        for (Atom a : atoms) {
//            float tmpDist = Distance.dist(a.getPosition(snapId), vect);
//            if (tmpDist < dist) {
//                closest = a;
//                dist = tmpDist;
//            }
//        }

//        if (atoms.isEmpty() || closest == null) {
//            return null;
//        }

        return closest;
    }

    /**
     *
     * @return
     */
    private Color getRandomColor() {
        Color clr = new Color(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat());
        rnd.setSeed(rnd.nextLong());
        return clr;
    }

    /**
     *
     * @param start
     * @param end
     * @return
     */
    private Collection<Atom> selectAtomsIntersectingPlane(Vector3f start, Vector3f end, Collection<Atom> atoms, int snapId) {
        Vector3f norm = VectorMath.minus(end, start);

        Vector3f tmpStart = new Vector3f(start);
        Vector3f tmpEnd = new Vector3f(end);
        // vzdalenost bodu od roviny
        // bod P=[X, Y, Z]
        // rovina p = ax + by + cz + d
        // vzdalenost bodu od roviny |a*X + b*Y + c*Z + d| / sqrt(a*a + b*b + c*c)

        norm.normalize();

        float de = -(norm.x * tmpEnd.x + norm.y * tmpEnd.y + norm.z * tmpEnd.z);
        float se = -(norm.x * tmpStart.x + norm.y * tmpStart.y + norm.z * tmpStart.z);

        Set<Atom> selectedAtoms = new HashSet<>();

        for (Atom a : atoms) {
            Vector3f v = a.getPosition(snapId);

            float tmp = norm.x * v.x + norm.y * v.y + norm.z * v.z;

            if ((tmp + de) < 10 && (tmp + se) > -10) {
                selectedAtoms.add(a);
            }
        }

        return selectedAtoms;
    }

    /**
     *
     * @param tr
     * @param structure
     * @param start
     * @param end
     * @param params
     */
    private void testSelectionOfAtoms(TunnelResult tr, Structure structure, Vector3f start, Vector3f end, PoreComputationParams params) {
        Vector3f norm = VectorMath.minus(end, start);
        norm.normalize();

        float dist = Distance.dist(start, end);

        float scale = 1f;
        Vector3f endShift = new Vector3f(norm.x * scale, norm.y * scale, norm.z * scale);
        Vector3f shift = new Vector3f(norm.x * params.getSampling(), norm.y * params.getSampling(), norm.z * params.getSampling());

        Vector3f newStart = new Vector3f(start);
        Vector3f newEnd = new Vector3f(start);
        newEnd.add(endShift);

        int counter = 0;
        for (float d = 0; d < dist; d += params.getSampling()) {

            if (d < 60 || d > 60.5f) {
                newStart.add(shift);
                newEnd = new Vector3f(newStart);
                newEnd.add(endShift);
                continue;
            }

            Tunnel t = new Tunnel(counter++);
            // FIXME use color controller and color profile
//            t.setColor(getRandomColor());

            TunnelSnapshot ts = new TunnelSnapshot(0);
            t.addTunnelSnapshot(ts);

            Collection<Atom> atoms = selectAtomsIntersectingPlane(newStart, newEnd, structure.getAtoms(), 0);
            for (Atom a : atoms) {
                ts.addSphere(a.toVector4f());
            }

            tr.addTunnel(t);

            newStart.add(shift);
            newEnd = new Vector3f(newStart);
            newEnd.add(endShift);
        }
    }
}
