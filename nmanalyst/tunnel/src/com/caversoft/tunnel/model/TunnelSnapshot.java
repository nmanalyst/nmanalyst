package com.caversoft.tunnel.model;

import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.caver2.math.Distance;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.vecmath.Vector4f;

/**
 * Representation of a tunnel in a single snapshot. Contains the geometry and
 * the tetrahedra.
 *
 * @author Petr Beneš <author17@nmanalyst.invalid>
 * @author Ondřej Strnad <author07@nmanalyst.invalid>
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Matúš Kotry <author16@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="author02@nmanalyst.invalid">Pierre Bedoucha</a>
 */
public class TunnelSnapshot implements Comparable<TunnelSnapshot> {

    /**
     * TODO Why do we have two ID? Snapshot id starting from 1.
     */
    private int id;
    /**
     * Snapshot number starting from 0.
     */
    private int snapshotId;
    /*
     * Spheres of the snapshot.
     */
    private List<Vector4f> spheres = new ArrayList<>();
    /**
     * Gates of the tunnel snapshot (neighbouring gates of the tetrahedra).
     */
    private List<Gate> gates = new ArrayList<>();
    /**
     * Tunnel snapshot bottleneck radius.
     */
    private float bottleneckRadius = Float.MAX_VALUE;
    /**
     * Atoms of the molecule that are in contact with the tunnel in the current
     * snapshot.
     */
    private List<Set<Atom>> contactAtoms = null;
    /**
     * Name of the tunnel.
     */
    public String name;
    /**
     * Filename representing the file in which the current tunnel was computed.
     */
    private String filename;

    public TunnelSnapshot(int id) {
        this(id, 0);
    }

    public TunnelSnapshot(int id, int snapshotId) {
        this.id = id;
        this.snapshotId = snapshotId;
    }

//    // Converts Caver2TunnelSnapshots to TunnelSnapshots
//    // !!! NOT TESTED
//     public TunnelSnapshot(Caver2TunnelSnapshot c2s) {
//        this.id = c2s.getId();
//        this.snapshotId = c2s.getSnapshotId();
//        for(Vector4f sph : c2s.getSpheres()){
//            addSphere(sph);
//        }
//    }
    public int getId() {
        return this.id;
    }

    public void removeSpheresAfter(int index) {
        for (int i = spheres.size() - 1; i >= 0; i--) {
            if (i > index) {
                spheres.remove(i);
            }
        }
    }

    public List<Set<Atom>> getContactAtoms() {
        return contactAtoms;
    }

    public List<Residue> getContactResidues() {
        if (contactAtoms == null) {
            return null;
        }

        Set<Residue> contactResidues = new TreeSet<>();

        for (Set<Atom> atoms : contactAtoms) {
            for (Atom a : atoms) {
                contactResidues.add(a.getResidue());
            }
        }

        return new ArrayList<>(contactResidues);
    }

    public void setContactAtoms(List<Set<Atom>> contactAtoms) {
        this.contactAtoms = contactAtoms;
    }

    public int getSnapshotId() {
        return snapshotId;
    }

    /**
     * Access to all tunnel snapshot's gates.
     */
    public List<Gate> getGates() {
        return this.gates;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public String getFilename() {
        return this.filename;
    }

    public void setSnapshotId(int id, int snapshotId) {
        this.id = id;
        this.snapshotId = snapshotId;
    }

    /**
     * Add a sphere to the tunnel snapshot. Modifies the bottleneck radius if
     * the sphere being added has smaller radius than current bottleneck radius
     *
     * @param sphere to be added
     */
    public void addSphere(Vector4f sphere) {
        spheres.add(sphere);
        if (sphere.w < bottleneckRadius) {
            bottleneckRadius = sphere.w;
        }
    }

    /**
     * Returns the tunnel snapshot's curvature.
     *
     * @return
     */
    public float getCurvature() {
        float length = getLength();

        if (getSphereCount() == 0) {
            return 0;
        } else {
            float distance = Distance.dist(spheres.get(0), spheres.get(spheres.size() - 1));

            return length / distance;
        }
    }

    /**
     * Returns average width of all spheres forming the tunnel snapshot.
     *
     * @return average width of all spheres which form the tunnel snapshot
     */
    public float getAverageWidth() {
        float sum = 0;
        for (int i = 0; i < this.spheres.size(); i++) {
            sum += this.spheres.get(i).w;
        }

        return sum / this.spheres.size();
    }

    /**
     * Retrieves the bottleneck radius of this tunnel snapshot.
     *
     * @return bottleneck radius
     */
    public float getBottleneckRadius() {
        return bottleneckRadius;
    }

    public int getSphereCount() {
        return this.spheres.size();
    }

    public Vector4f getSphere(int index) {
        return spheres.get(index);
    }

    public String getString() {
        StringBuilder sb = new StringBuilder();
        for (Vector4f v : spheres) {
            sb.append("").append(v.x).append(" ").append(v.y).append(" ").append(v.z).append(" ").append(v.w).append("\n");
        }
        return sb.toString();
    }

    public List<Vector4f> getSpheres() {
        return spheres;
    }

    /**
     * Returns list of spheres with radius limit (for visualization purposes).
     * After sphere with radius greater than limit is encountered, no other
     * spheres are returned.
     *
     * @param radiusLimit
     *
     * @return
     */
//    public List<Vector4f> getSpheres(float radiusLimit) {
//        List<Vector4f> limitedSpheres = new ArrayList<Vector4f>();
//        for (Vector4f v : spheres) {
//            if (v.w <= radiusLimit) {
//                limitedSpheres.add(v);
//            } else {
//                break;
//            }
//        }
//        return limitedSpheres;
//    }
    /**
     * Returns spheres filling the whole computed chanel, when a sphere of
     * bigger radius than radiusLimit is detected, it is cut away along with the
     * following spheres leading outside the molecule.
     *
     * @param radiusLimit limit value for cutting spheres
     *
     * @return list of spheres
     */
    public List<Vector4f> getSpheres(float radiusLimit) {
        List<Vector4f> allSpheres = new ArrayList<>();
        Vector4f firstSphere, secondSphere;
        for (int i = 0; i < spheres.size() - 1; i++) {
            firstSphere = spheres.get(i);
            secondSphere = spheres.get(i + 1);
            allSpheres.add(firstSphere);
            if (!checkSphereDistance(firstSphere, secondSphere)) {
                allSpheres.add(addFillingSphere(firstSphere, secondSphere));
            }
        }
        if (spheres.size() > 0) {
            allSpheres.add(spheres.get(spheres.size() - 1));
        }

        radiusLimit = Math.max(getAverageRadius() * 2, radiusLimit);

        List<Vector4f> cuttedSpheres = checkSpheresRadii(allSpheres, radiusLimit);

        // OS: WTF!!! - removing all spheres from the tunnel???
        //spheres.clear();
        //spheres.addAll(cuttedSpheres);
        return cuttedSpheres;
    }

    private float getAverageRadius() {
        float avg = 0f;
        for (int i = 0; i < spheres.size() - 1; i++) {
            avg += spheres.get(i).w;
        }

        return avg /= spheres.size();
    }

    public void addGate(Gate g) {
        gates.add(g);
    }

    public Gate getGate(int index) {
        return gates.get(index);
    }

    public int getGateSize() {
        return gates.size();
    }

    public void setGates(List<Gate> gates) {
        this.gates = gates;
    }

    // savePyMol removed from the public copy

    /**
     * Returns true if spheres are overlapping or touching, false otherwise.
     *
     * @param firstSphere
     * @param secondSphere
     *
     * @return true if firstSphere and secondSphere are overlapping or touching,
     * false otherwise
     */
    private boolean checkSphereDistance(Vector4f firstSphere, Vector4f secondSphere) {
        double dist = (((secondSphere.x - firstSphere.x) * (secondSphere.x - firstSphere.x))
                + ((secondSphere.y - firstSphere.y) * (secondSphere.y - firstSphere.y))
                + ((secondSphere.z - firstSphere.z) * (secondSphere.z - firstSphere.z)));
        double distanceOfCenters = Math.sqrt(dist);
        double sumRadii = firstSphere.w + secondSphere.w;

        if (sumRadii > distanceOfCenters) {
            return true;
        }

        return false;
    }

    /**
     * Adds filling sphere when two adjacent spheres are not overlapping or
     * touching. Center and radius of such sphere are computed as an average
     * values taken from firstSphere and secondSphere.
     *
     * @param firstSphere
     * @param secondSphere
     *
     * @return vector representing the filling sphere
     */
    private Vector4f addFillingSphere(Vector4f firstSphere, Vector4f secondSphere) {
        Vector4f newSphere = new Vector4f();
        newSphere.x = (firstSphere.x + secondSphere.x) / 2;
        newSphere.y = (firstSphere.y + secondSphere.y) / 2;
        newSphere.z = (firstSphere.z + secondSphere.z) / 2;
        newSphere.w = (firstSphere.w + secondSphere.w) / 2;
        return newSphere;
    }

    /**
     * Filtering of spheres - spheres are traversed from the active site towards
     * the outer environment and their radius is compared with the radiusLimit
     * parameter. When some sphere of bigger radius than the radiusLimit is
     * detected, it is cut away along with the rest of the spheres heading to
     * the outside environment.
     *
     * @param allSpheres
     * @param radiusLimit
     *
     * @return list of spheres without too large ones
     */
    private List<Vector4f> checkSpheresRadii(List<Vector4f> allSpheres, float radiusLimit) {
        List<Vector4f> cuttedSpheres = new ArrayList<>();
        for (int i = 0; i < allSpheres.size(); i++) {
            if (allSpheres.get(i).w <= radiusLimit) {
                cuttedSpheres.add(allSpheres.get(i));
            } else {
                break;
            }
        }
        return cuttedSpheres;
    }

    /**
     * Computes the length of the tunnel.
     *
     * @return
     */
    public float getLength() {
        float length = 0;

        for (int i = 1; i < spheres.size(); i++) {
            length += Distance.dist(spheres.get(i - 1), spheres.get(i));
        }

        return length;
    }

    private float cost = 0f;

    // FIXME cost is probably not implemented
    public float getCost() {
        return cost;
    }

    public float getThroughput() {
        return (float) Math.pow(Math.E, -cost);
    }

    @Override
    public int compareTo(TunnelSnapshot o) {
        return Comparator.comparing(TunnelSnapshot::getSnapshotId).compare(this, o);
    }
}
