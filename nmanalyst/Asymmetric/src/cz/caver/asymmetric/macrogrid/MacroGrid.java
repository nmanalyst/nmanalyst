package cz.caver.asymmetric.macrogrid;

import com.caversoft.core.vecmath.Capsule3f;
import com.caversoft.core.vecmath.Capsule3i;
import com.caversoft.core.vecmath.Sphere3f;
import com.caversoft.core.vecmath.Sphere3i;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.core.vecmath.Vector3i;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.asymmetric.labeling.Labeling;
import cz.caver.asymmetric.search.LiningResidues;
import cz.caver.asymmetric.search.SearchResult;
import com.caversoft.core.utilities.Tools;
import cz.caver.controller.algorithm.lsms.BitMatrix3D;
import cz.caver.controller.algorithm.lsms.LevelSetSurface;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.selection.SelectionController;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Point3f;
import javax.vecmath.Point3i;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MacroGrid {
    // low level grid settings

    private float probe;
    private float cellSize;
    private float extrude;
    // involved atoms, tunnel spheres and border points
    private Set<Atom> atoms;
    // the global cords: min (lower-left) & max (upper-right)
    private Point3f min;
    private Point3f max;
    // the size of the low level voxel grid
    private Vector3i leafSize;
    private Vector3i nodeSize;
    private int levels;
    // the number of voxels in the grid;
    private Vector3i voxelsCount;
    // the number of low level block
    private Vector3i blockCount;
    // the descriptors array
    private MacroGridNode root;
    public List<Point3f> points;
    public float LSMScellsize;

    public MacroGrid(float extrude, float cubeSize, float probe) {
        this.probe = probe;
        this.cellSize = cubeSize;
        this.extrude = extrude;
        this.max = new Point3f();
        this.min = new Point3f();
        this.leafSize = new Vector3i(8, 8, 8);
        this.nodeSize = new Vector3i(2, 2, 2);
        this.voxelsCount = new Vector3i();
        this.blockCount = new Vector3i();

    }

    public void computeUsingResidues(Tunnel tunnel, LevelSetSurface surface, boolean useLabeling, int keyframe, boolean showROI) {
        // create list of spheres
        List<Sphere3f> spheres = getList(tunnel, keyframe);
        // define atom search object
        LiningResidues liningResidues = new LiningResidues();
        //find all atoms near tunnel
        List<SearchResult> liningAtoms = liningResidues.getAtomSearchResults(tunnel.getStructure(), tunnel, keyframe);
        surface = null;

        min.set(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE);
        max.set(Float.MIN_VALUE, Float.MIN_VALUE, Float.MIN_VALUE);

        points = liningResidues.points;
        LSMScellsize = liningResidues.cellsize;

        for (SearchResult sr : liningAtoms) {
            min.x = Math.min(min.x, sr.getAtom().getPosition().x - sr.getAtom().getType().getVDWRadius() - probe);
            max.x = Math.max(max.x, sr.getAtom().getPosition().x + sr.getAtom().getType().getVDWRadius() + probe);
            min.y = Math.min(min.y, sr.getAtom().getPosition().y - sr.getAtom().getType().getVDWRadius() - probe);
            max.y = Math.max(max.y, sr.getAtom().getPosition().y + sr.getAtom().getType().getVDWRadius() + probe);
            min.z = Math.min(min.z, sr.getAtom().getPosition().z - sr.getAtom().getType().getVDWRadius() - probe);
            max.z = Math.max(max.z, sr.getAtom().getPosition().z + sr.getAtom().getType().getVDWRadius() + probe);
        }

        for (Sphere3f sphere : spheres) {
            min.x = Math.min(min.x, sphere.center.x - sphere.r - extrude - probe);
            max.x = Math.max(max.x, sphere.center.x + sphere.r + extrude + probe);
            min.y = Math.min(min.y, sphere.center.y - sphere.r - extrude - probe);
            max.y = Math.max(max.y, sphere.center.y + sphere.r + extrude + probe);
            min.z = Math.min(min.z, sphere.center.z - sphere.r - extrude - probe);
            max.z = Math.max(max.z, sphere.center.z + sphere.r + extrude + probe);
        }

        // move the boundaries with respect to low level grid size to ensure that we can place grids over each other
        // min
        min.scale(1.0f / cellSize);
        min.set((float) Math.floor(min.x / leafSize.x) * leafSize.x, (float) Math.floor(min.y / leafSize.y) * leafSize.y, (float) Math.floor(min.z / leafSize.z) * leafSize.z);
        //max
        max.scale(1.0f / cellSize);
        max.set((float) Math.ceil(max.x / leafSize.x) * leafSize.x, (float) Math.ceil(max.y / leafSize.y) * leafSize.y, (float) Math.ceil(max.z / leafSize.z) * leafSize.z);

        // create more space for marching cubes algorithm
        min.set(min.x - leafSize.x, min.y - leafSize.y, min.z - leafSize.z);
        max.set(max.x + leafSize.x, max.y + leafSize.y, max.z + leafSize.z);

        // reset scaling of the min and max
        min.scale(cellSize);
        max.scale(cellSize);

        // compute all atoms in the AABB
        atoms = computeAtoms(tunnel.getStructure(), keyframe);
        // voxels count
        computeCounts();
        // levels & root
        createRoot();

        // compute ROI
        for (SearchResult ar : liningAtoms) {
            Atom atom = ar.getAtom();
            Sphere3f sph = spheres.get(ar.getSphereIndex());
            Vector3f position = atom.getPosition(keyframe);

            float dist = VecmathUtils.distance(sph.center, position) / 2;
            Vector3f vec = Tools.vector(sph.center, position);
            vec.normalize();

            Sphere3f roi = new Sphere3f(sph.center.x + (dist * vec.x), sph.center.y + (dist * vec.y), sph.center.z + (dist * vec.z), dist);
            Sphere3i tSphere = getTransformedSphere(roi);
            renderSphere(tSphere, 0, surface, true);
        }

        // render the tunnel spheres to lower the error caused by uniform grid
        for (Sphere3f sphere : spheres) {
            Sphere3i tSphere = getTransformedSphere(sphere);
            renderSphere(tSphere, 0, surface, true);
        }

        if (!showROI) {
            // render atoms + probe
            int tProbe = (int) Math.ceil(probe / cellSize);
            for (Atom atom : atoms) {
                Sphere3i tAtom = getTransformedAtom(atom, keyframe);
                renderSphere(tAtom, tProbe, null, false);
            }

            // use labeling to remove small not-connected parts
            if (useLabeling && getVolume() > 0) {
                Labeling labeling = new Labeling();
                labeling.compute(this);
                if (labeling.getLabelCount() > 1) {
                    for (int x = 0; x < getVoxelsCount().x; x++) {
                        for (int y = 0; y < getVoxelsCount().y; y++) {
                            for (int z = 0; z < getVoxelsCount().z; z++) {
                                if (getVoxel(x, y, z) && labeling.getLabel(x, y, z) != null) {
                                    if (labeling.getLabel(x, y, z).getId() != 1) {
                                        setVoxel(x, y, z, false);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // render probes
            // TODO improve rendering only for not ALL blocks?
            // TODO probe cache?
            if (probe > cellSize) {
                Set<Point3i> boundary = root.getBoundaryPoints();

                Sphere3i probeSphere = new Sphere3i();
                probeSphere.r = tProbe;
                for (Point3i b : boundary) {
                    probeSphere.center.set(b.x, b.y, b.z);
                    renderSphere(probeSphere, 0, null, true);
                }
            }
            // render the tunnel spheres again to lower the error caused by uniform grid
            for (Sphere3f sphere : spheres) {
                Sphere3i tSphere = getTransformedSphere(sphere);
                renderSphere(tSphere, 0, surface, true);
            }
        }
    }

    public void computeUsingLSMS(Tunnel tunnel, int keyframe) {
        LiningResidues liningResidues = new LiningResidues();
        List<SearchResult> liningAtoms = liningResidues.getAtomSearchResults(tunnel.getStructure(), tunnel, keyframe);
        SelectionController sc = Lookup.getDefault().lookup(SelectionController.class);
        List<Vector4f> allAtoms = new ArrayList<>();
        //for (Atom atom : tunnel.getStructure().getAtoms()) {
        for (SearchResult ar : liningAtoms) {
            sc.select(ar.getAtom());
            Atom atom = ar.getAtom();
            Vector3f position = atom.getPosition(keyframe);
            allAtoms.add(new Vector4f(position.x, position.y, position.z, atom.getType().getVDWRadius()));
        }

        // ROI using LSMS
        LevelSetSurface surface = new LevelSetSurface(180, probe, allAtoms, LevelSetSurfaceMode.TUNNEL, tunnel.getTunnelSnapshotById(keyframe).getSpheres());

        min.set(surface.getMinXYZ());
        max.set(surface.getMaxXYZ());
        cellSize = surface.getCellSize();

        // compute all atoms in the AABB
        atoms = computeAtoms(tunnel.getStructure(), keyframe);

        // voxels count
        computeCounts();
        // levels & root
        createRoot();

        // ROI
        for (int i = 0; i < voxelsCount.x; i++) {
            for (int j = 0; j < voxelsCount.y; j++) {
                for (int k = 0; k < voxelsCount.z; k++) {
//                    int x = (int) Math.floor((i * cellSize + min.x - surface.getMinXYZ().x) / surface.getCellSize());
//                    int y = (int) Math.floor((j * cellSize + min.y - surface.getMinXYZ().y) / surface.getCellSize());
//                    int z = (int) Math.floor((k * cellSize + min.z - surface.getMinXYZ().z) / surface.getCellSize());
//                    if (x > 0 && x < surface.getSubdivision() && y > 0 && y < surface.getSubdivision() && z > 0 && z < surface.getSubdivision()) {
//                        root.setVoxel(i, j, k, surface.getResult().get(x, y, z));
//                    }
                    root.setVoxel(i, j, k, surface.getResult().get(i, j, k));
                }
            }
        }

//        // find grids for each atom + probe
//        int tProbe = (int) Math.ceil(probe / cellSize);
//        for (Atom atom : atoms) {
//            Sphere3i tAtom = getTransformedAtom(atom);
//            renderSphere(tAtom, tProbe, null, false);
//        }
//
//        // render probes
//        // TODO improve rendering only for not ALL blocks?
//        // TODO probe cache?
//        if (probe > cellSize) {
//            Set<Point3i> boundary = root.getBoundaryPoints();
//
//            Sphere3i probeSphere = new Sphere3i();
//            probeSphere.r = tProbe;
//            for (Point3i b : boundary) {
//                probeSphere.center.set(b.x, b.y, b.z);
//                renderSphere(probeSphere, 0, null, true);
//            }
//        }
//
//        // render the tunnel spheres again to lower the error caused by uniform grid
//        for (Sphere3f sphere : getList(tunnel, keyframe)) {
//            Sphere3i tSphere = getTransformedSphere(sphere);
//            renderSphere(tSphere, 0, surface, true);
//        }
    }

    public void compute(Tunnel tun, LevelSetSurface surface, int keyframe) {
        List<Sphere3f> tunnel = getList(tun, keyframe);
        if (tunnel.size() > 0) {
            // find the AABB using spheres
            min.x = tunnel.get(0).center.x;
            max.x = tunnel.get(0).center.x;
            min.y = tunnel.get(0).center.y;
            max.y = tunnel.get(0).center.y;
            min.z = tunnel.get(0).center.z;
            max.z = tunnel.get(0).center.z;
            // the probe is need for cases where the ROI is touching the bounding box
            for (int i = 0; i < tunnel.size(); i++) {
                Sphere3f sphere = tunnel.get(i);
                min.x = Math.min(min.x, sphere.center.x - sphere.r - extrude - probe);
                max.x = Math.max(max.x, sphere.center.x + sphere.r + extrude + probe);
                min.y = Math.min(min.y, sphere.center.y - sphere.r - extrude - probe);
                max.y = Math.max(max.y, sphere.center.y + sphere.r + extrude + probe);
                min.z = Math.min(min.z, sphere.center.z - sphere.r - extrude - probe);
                max.z = Math.max(max.z, sphere.center.z + sphere.r + extrude + probe);
            }

            // move the boundaries with respect to low level grid size to ensure that we can place grids over each other
            // min
            min.scale(1.0f / cellSize);
            min.set((float) Math.floor(min.x / leafSize.x) * leafSize.x, (float) Math.floor(min.y / leafSize.y) * leafSize.y, (float) Math.floor(min.z / leafSize.z) * leafSize.z);
            //max
            max.scale(1.0f / cellSize);
            max.set((float) Math.ceil(max.x / leafSize.x) * leafSize.x, (float) Math.ceil(max.y / leafSize.y) * leafSize.y, (float) Math.ceil(max.z / leafSize.z) * leafSize.z);

            // create more space for marching cubes algorithm
            min.set(min.x - leafSize.x, min.y - leafSize.y, min.z - leafSize.z);
            max.set(max.x + leafSize.x, max.y + leafSize.y, max.z + leafSize.z);

            // reset scaling of the min and max
            min.scale(cellSize);
            max.scale(cellSize);

            // compute all atoms in the AABB
            atoms = computeAtoms(tun.getStructure(), keyframe);

            // voxels count
            computeCounts();
            // levels & root
            createRoot();

            // find the region of interest = tunnel spheres + extrude 
            int tExtrude = (int) Math.ceil((extrude - probe) / cellSize);
            for (Sphere3f sphere : tunnel) {
                Sphere3i tSphere = getTransformedSphere(sphere);
                renderSphere(tSphere, tExtrude, surface, true);
            }

            // find grids for each atom + probe
            int tProbe = (int) Math.ceil(probe / cellSize);
            for (Atom atom : atoms) {
                Sphere3i tAtom = getTransformedAtom(atom, keyframe);
                renderSphere(tAtom, tProbe, null, false);
            }

            // render probes
            // TODO improve rendering only for not ALL blocks?
            // TODO probe cache?
            if (probe > cellSize) {
                Set<Point3i> boundary = root.getBoundaryPoints();

                Sphere3i probeSphere = new Sphere3i();
                probeSphere.r = tProbe;
                for (Point3i b : boundary) {
                    probeSphere.center.set(b.x, b.y, b.z);
                    renderSphere(probeSphere, 0, null, true);
                }
            }

            // render the tunnel spheres again to lower the error coused by uniform grid
            for (Sphere3f sphere : tunnel) {
                Sphere3i tSphere = getTransformedSphere(sphere);
                renderSphere(tSphere, 0, surface, true);
            }
            points = null;
            applyHitAndMiss();
        }
    }

    /**
     * Computes the intersection of a set of grids.
     *
     * @param grids
     * @return
     */
    public static MacroGrid intersection(List<MacroGrid> grids) {
        if (grids.isEmpty()) {
            return null;
        }
        // find the min and max coordinates 
        MacroGrid intersection = new MacroGrid(grids.get(0).probe, grids.get(0).cellSize, grids.get(0).extrude);
        intersection.max = new Point3f(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        intersection.min = new Point3f(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE);
        for (MacroGrid grid : grids) {
            intersection.min = Tools.max(intersection.min, grid.min);
            intersection.max = Tools.min(intersection.max, grid.max);
        }

        // set voxel and block count
        intersection.computeCounts();
        intersection.createRoot();

        // go through all voxels of intersection and calculate values
        // TODO use multilevel grid properties to intersect whole blocks
        boolean first;
        int gx, gy, gz;
        for (int x = 0; x < intersection.voxelsCount.x; x++) {
            for (int y = 0; y < intersection.voxelsCount.y; y++) {
                for (int z = 0; z < intersection.voxelsCount.z; z++) {
                    first = true;
                    for (MacroGrid grid : grids) {
                        gx = Math.round(x + ((intersection.min.x - grid.min.x) / grid.cellSize));
                        gy = Math.round(y + ((intersection.min.y - grid.min.y) / grid.cellSize));
                        gz = Math.round(z + ((intersection.min.z - grid.min.z) / grid.cellSize));
                        if (first) {
                            first = false;
                            intersection.setVoxel(x, y, z, grid.getVoxel(gx, gy, gz));
                        } else {
                            intersection.setVoxel(x, y, z, intersection.getVoxel(x, y, z) && grid.getVoxel(gx, gy, gz));
                        }
                    }
                }
            }
        }
        return intersection;
    }

    /*
     * Computes the union of the given grids
     */
    public static MacroGrid union(Set<MacroGrid> grids) {
        if (grids.isEmpty()) {
            return null;
        }
        // find the min and max coordinates 
        MacroGrid union = new MacroGrid(grids.iterator().next().getProbe(), grids.iterator().next().getCellSize(), grids.iterator().next().getExtrude());
        union.max = new Point3f(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE);
        union.min = new Point3f(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        for (MacroGrid grid : grids) {
            union.min = Tools.min(union.min, grid.min);
            union.max = Tools.max(union.max, grid.max);
        }

        // set voxel and block count
        union.computeCounts();
        union.createRoot();

        // go through all voxels of union and calculate values
        // TODO use multilevel grid properties to intersect whole blocks
        int gx, gy, gz;
        for (int x = 0; x < union.voxelsCount.x; x++) {
            for (int y = 0; y < union.voxelsCount.y; y++) {
                for (int z = 0; z < union.voxelsCount.z; z++) {
                    for (MacroGrid grid : grids) {
                        gx = Math.round(x + ((union.min.x - grid.min.x) / grid.cellSize));
                        gy = Math.round(y + ((union.min.y - grid.min.y) / grid.cellSize));
                        gz = Math.round(z + ((union.min.z - grid.min.z) / grid.cellSize));
                        union.setVoxel(x, y, z, union.getVoxel(x, y, z) || grid.getVoxel(gx, gy, gz));
                    }
                }
            }
        }
        return union;
    }

    /*
     * Computes the union of the given grids
     */
    public static int[][][] probability(List<MacroGrid> grids) {
        if (grids.isEmpty()) {
            return null;
        }
        // find the min and max coordinates
        Point3f max = new Point3f(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE);
        Point3f min = new Point3f(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        for (MacroGrid grid : grids) {
            if (grid != null) {
                min = Tools.min(min, grid.min);
                max = Tools.max(max, grid.max);
            }
        }

        // compute the size of the union macro grid
        float scale = grids.get(0).getScale();
        Vector3f size = new Vector3f(max);
        size.sub(min);
        size.scale(scale);
        Tools.round(size);

        // the array size is supposed to be dividable by boolSize - the alignment is done in the compute method
        int probability[][][] = new int[(int) size.x][(int) size.y][(int) size.z];

        Point3i index = new Point3i();
        Vector3f offset = new Vector3f();
        // go through all voxels of union and calculate values
        for (int x = 0; x < size.x; x++) {
            for (int y = 0; y < size.y; y++) {
                for (int z = 0; z < size.z; z++) {
                    for (MacroGrid grid : grids) {
                        offset.sub(min, grid.min);
                        offset.scale(scale);
                        Tools.round(offset);
                        index.set(x + (int) offset.x, y + (int) offset.y, z + (int) offset.z);
                        if (index.x >= 0 && index.x < grid.getVoxelsCount().x && index.y >= 0 && index.y < grid.getVoxelsCount().y && index.z >= 0 && index.z < grid.getVoxelsCount().z) {
                            if (grid.getVoxel(index.x, index.y, index.z)) {
                                probability[x][y][z]++;
                            }
                        }
                    }
                }
            }
        }

        return probability;
    }

    /**
     * Transforms the given tunnel to list of Sphere3f
     *
     * @param tunnel
     * @return List<Sphere3f>
     */
    private List<Sphere3f> getList(Tunnel tunnel, int keyframe) {
        ArrayList<Sphere3f> result = new ArrayList<>();
        TunnelSnapshot ts = tunnel.getTunnelSnapshotById(keyframe);
        if (ts != null) {
            int i = 0;
            for (Vector4f vector : ts.getSpheres()) {
                //if (++i < 3) {
                result.add(new Sphere3f(vector));
                //}
            }
        }
        return result;
    }

    private void renderSphere(Sphere3i sphere, int extrude, LevelSetSurface surface, boolean value) {
        for (int i = Math.max((sphere.center.x - sphere.r - extrude), 0); i <= Math.min((sphere.center.x + sphere.r + extrude), voxelsCount.x - 1); i++) {
            for (int j = Math.max((sphere.center.y - sphere.r - extrude), 0); j <= Math.min((sphere.center.y + sphere.r + extrude), voxelsCount.y - 1); j++) {
                for (int k = Math.max((sphere.center.z - sphere.r - extrude), 0); k <= Math.min((sphere.center.z + sphere.r + extrude), voxelsCount.z - 1); k++) {
                    sphere.r += extrude;
                    if (sphere.contains(i, j, k)) {
                        if (value && surface != null) {
                            //(min of the whole grid + transformed position of voxel + shift to center of a cell) 
                            // - surface min = distance in global grid / surface.getCellSize() = index in global grid
                            int x = (int) Math.floor(((min.x + i * cellSize + cellSize / 2) - surface.getMinXYZ().x) / surface.getCellSize());
                            int y = (int) Math.floor(((min.y + j * cellSize + cellSize / 2) - surface.getMinXYZ().y) / surface.getCellSize());
                            int z = (int) Math.floor(((min.z + k * cellSize + cellSize / 2) - surface.getMinXYZ().z) / surface.getCellSize());

                            if (surface.getResult().get(x, y, z)) {
                                setVoxel(i, j, k, value);
                            }
                        } else {
                            setVoxel(i, j, k, value);
                        }
                    }
                    sphere.r -= extrude;
                }
            }
        }
    }

    private void renderCapsule(Capsule3i capsule, int extrude, LevelSetSurface surface, boolean value) {
        Point3i p = new Point3i();
        // calculate bounding box of capsule
        int minX = Math.min(capsule.axis.p.x, capsule.axis.p.x + capsule.axis.v.x);
        int minY = Math.min(capsule.axis.p.y, capsule.axis.p.y + capsule.axis.v.y);
        int minZ = Math.min(capsule.axis.p.z, capsule.axis.p.z + capsule.axis.v.z);
        int maxX = Math.max(capsule.axis.p.x, capsule.axis.p.x + capsule.axis.v.x);
        int maxY = Math.max(capsule.axis.p.y, capsule.axis.p.y + capsule.axis.v.y);
        int maxZ = Math.max(capsule.axis.p.z, capsule.axis.p.z + capsule.axis.v.z);
        for (int i = Math.max((minX - capsule.r - extrude), 0); i <= Math.min((maxX + capsule.r + extrude), voxelsCount.x - 1); i++) {
            for (int j = Math.max((minY - capsule.r - extrude), 0); j <= Math.min((maxY + capsule.r + extrude), voxelsCount.y - 1); j++) {
                for (int k = Math.max((minZ - capsule.r - extrude), 0); k <= Math.min((maxZ + capsule.r + extrude), voxelsCount.z - 1); k++) {
                    capsule.r += extrude;
                    p.set(i, j, k);
                    if (capsule.contains(p)) {
                        if (value && surface != null) {
                            //(min of the whole grid + transformed position of voxel + shift to center of a cell) 
                            // - surface min = distance in global grid / surface.getCellSize() = index in global grid
                            int x = (int) Math.floor(((min.x + i * cellSize + cellSize / 2) - surface.getMinXYZ().x) / surface.getCellSize());
                            int y = (int) Math.floor(((min.y + j * cellSize + cellSize / 2) - surface.getMinXYZ().y) / surface.getCellSize());
                            int z = (int) Math.floor(((min.z + k * cellSize + cellSize / 2) - surface.getMinXYZ().z) / surface.getCellSize());

                            if (surface.getResult().get(x, y, z)) {
                                setVoxel(i, j, k, value);
                            }
                        } else {
                            setVoxel(i, j, k, value);
                        }
                    }
                    capsule.r -= extrude;
                }
            }
        }
    }

    /**
     * Returns the given sphere transformed into the voxel level space
     *
     * @param sphere
     * @return
     */
    private Sphere3i getTransformedSphere(Sphere3f sphere) {
        Sphere3i transformed = new Sphere3i();
        transformed.center.set(
                (int) Math.floor((sphere.center.x - min.x) / cellSize),
                (int) Math.floor((sphere.center.y - min.y) / cellSize),
                (int) Math.floor((sphere.center.z - min.z) / cellSize));
        transformed.r = (int) Math.ceil((sphere.r / cellSize));
        return transformed;
    }

    /**
     * Returns the given capsule transformed into the voxel level space
     *
     * @param capsule
     * @return
     */
    private Capsule3i getTransformedCapsule(Capsule3f capsule) {
        Capsule3i transformed = new Capsule3i();
        Point3f p0 = capsule.axis.getP0(null);
        Point3f p1 = capsule.axis.getP1(null);
        transformed.axis.p.set(
                (int) Math.floor((p0.x - min.x) / cellSize),
                (int) Math.floor((p0.y - min.y) / cellSize),
                (int) Math.floor((p0.z - min.z) / cellSize));
        transformed.axis.v.set(
                (int) Math.floor((p1.x - p0.x) / cellSize),
                (int) Math.floor((p1.y - p0.y) / cellSize),
                (int) Math.floor((p1.z - p0.z) / cellSize));
        transformed.r = (int) Math.ceil((capsule.r / cellSize));
        return transformed;
    }

    /**
     * Returns the given Atom as a sphere transformed into the voxel level space
     *
     * @param atom
     * @return
     */
    private Sphere3i getTransformedAtom(Atom atom, int keyframe) {
        Sphere3i transformed = new Sphere3i();
        Vector3f position = atom.getPosition(keyframe);

        transformed.center.set(
                (int) Math.floor((position.x - min.x) / cellSize),
                (int) Math.floor((position.y - min.y) / cellSize),
                (int) Math.floor((position.z - min.z) / cellSize));
        transformed.r = (int) Math.ceil(Chemistry.getElementVDWRadius(atom) / cellSize);
        return transformed;
    }

    /**
     * Computes the involved atoms.
     *
     * @param structure
     * @return
     */
    private Set<Atom> computeAtoms(Structure structure, int keyframe) {
        Set<Atom> result = new HashSet<>();
        for (Atom atom : structure.getAtoms()) {
            // the signs must be in reverse order
            Vector3f position = atom.getPosition(keyframe);
            Point3f atomMin = new Point3f(
                    position.x + Chemistry.getElementVDWRadius(atom),
                    position.y + Chemistry.getElementVDWRadius(atom),
                    position.z + Chemistry.getElementVDWRadius(atom));
            Point3f atomMax = new Point3f(
                    position.x - Chemistry.getElementVDWRadius(atom),
                    position.y - Chemistry.getElementVDWRadius(atom),
                    position.z - Chemistry.getElementVDWRadius(atom));
            if (atomMin.x >= min.x && atomMin.y >= min.y && atomMin.z >= min.z && atomMax.x <= max.x && atomMax.y <= max.y && atomMax.z <= max.z) {
                result.add(atom);
            }
        }
        return result;
    }

    /**
     * Computes the involved atoms.
     *
     * @param structure
     * @return
     */
    private List<Vector4f> computeAtomsList(Structure structure, int keyframe) {
        List<Vector4f> result = new ArrayList<>();
        for (Atom atom : structure.getAtoms()) {
            Vector3f position = atom.getPosition(keyframe);
            // the signs must be in reverse order
            Point3f atomMin = new Point3f(
                    position.x + Chemistry.getElementVDWRadius(atom),
                    position.y + Chemistry.getElementVDWRadius(atom),
                    position.z + Chemistry.getElementVDWRadius(atom));
            Point3f atomMax = new Point3f(
                    position.x - Chemistry.getElementVDWRadius(atom),
                    position.y - Chemistry.getElementVDWRadius(atom),
                    position.z - Chemistry.getElementVDWRadius(atom));
            if (atomMin.x >= min.x && atomMin.y >= min.y && atomMin.z >= min.z && atomMax.x <= max.x && atomMax.y <= max.y && atomMax.z <= max.z) {
                result.add(new Vector4f(position.x, position.y, position.z, Chemistry.getElementVDWRadius(atom)));
            }
        }
        return result;
    }

    private void createRoot() {
        double countX = blockCount.x, countY = blockCount.y, countZ = blockCount.z;
        this.levels = 1;
        while (countX > nodeSize.x || countY > nodeSize.y || countZ > nodeSize.z) {
            this.levels++;
            countX = Math.ceil(countX / nodeSize.x);
            countY = Math.ceil(countY / nodeSize.y);
            countZ = Math.ceil(countZ / nodeSize.z);
        }
        // create the root node
        this.root = new MacroGridNode(this.levels, new Point3i(0, 0, 0), null, this);
    }

    private void computeCounts() {
        voxelsCount.set(Math.round((max.x - min.x) / cellSize), Math.round((max.y - min.y) / cellSize), Math.round((max.z - min.z) / cellSize));
        blockCount.set(voxelsCount.x / leafSize.x, voxelsCount.y / leafSize.y, voxelsCount.z / leafSize.z);
    }

    public void applyHitAndMiss() {
        points = null;
        boolean[][][] kernel = new boolean[3][3][3];
        for (int i = 0; i < kernel.length; i++) {
            for (int j = 0; j < kernel[0].length; j++) {
                for (int k = 0; k < kernel[0][0].length; k++) {
                    kernel[i][j][k] = true;
                }
            }
        }

        int kernelShift = 1;

        BitMatrix3D shadowCopy = getBitMatrix();

        for (int x = kernelShift; x < getVoxelsCount().x - kernelShift; x++) {
            for (int y = kernelShift; y < getVoxelsCount().y - kernelShift; y++) {
                for (int z = kernelShift; z < getVoxelsCount().z - kernelShift; z++) {
                    for (int i = -kernelShift; i < kernelShift; i++) {
                        for (int j = -kernelShift; j < kernelShift; j++) {
                            for (int k = -kernelShift; k < kernelShift; k++) {
                                if (shadowCopy.get(x - kernelShift, y - kernelShift, z - kernelShift) == kernel[i + kernelShift][j + kernelShift][k + kernelShift]) {
                                } else {
                                    setVoxel(x, y, z, false);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Returns the gird as the BitMatrix
     */
    public BitMatrix3D getBitMatrix() {
        BitMatrix3D matrix = new BitMatrix3D(voxelsCount);
        for (int x = 0; x < voxelsCount.x; x++) {
            for (int y = 0; y < voxelsCount.y; y++) {
                for (int z = 0; z < voxelsCount.z; z++) {
                    matrix.set(x, y, z, getVoxel(x, y, z));
                }
            }
        }

        return matrix;
    }

    /**
     * Returns the whole low level grid
     */
    public MacroGridNode[][][] getGrid() {
        MacroGridNode[][][] grid = new MacroGridNode[blockCount.x][blockCount.y][blockCount.z];

        for (int x = 0; x < blockCount.x; x++) {
            for (int y = 0; y < blockCount.y; y++) {
                for (int z = 0; z < blockCount.z; z++) {
                    grid[x][y][z] = root.getLowLevel(x, y, z);
                }
            }
        }

        return grid;
    }

    /**
     * Returns the list of low level block (only the not null nodes are
     * returned).
     *
     * @return
     */
    public List<MacroGridNode> getLowLevel() {
        List<MacroGridNode> result = new ArrayList<>();
        MacroGridNode node;
        for (int i = 0; i < blockCount.x; i++) {
            for (int j = 0; j < blockCount.y; j++) {
                for (int k = 0; k < blockCount.z; k++) {
                    node = root.getLowLevel(i, j, k);
                    if (node != null) {
                        result.add(node);
                    }
                }
            }
        }
        return result;
    }

    public Point3f getMax() {
        return max;
    }

    public Point3f getMin() {
        return min;
    }

    public Vector3i getLeafSize() {
        return leafSize;
    }

    public Vector3i getNodeSize() {
        return nodeSize;
    }

    public Vector3i getBlockCount() {
        return blockCount;
    }

    public Vector3i getVoxelsCount() {
        return voxelsCount;
    }

    public float getCellSize() {
        return cellSize;
    }

    public float getExtrude() {
        return extrude;
    }

    public float getProbe() {
        return probe;
    }

    public float getScale() {
        return 1.0f / cellSize;
    }

    // API for root object
    public boolean getVoxel(int x, int y, int z) {
        return root.getVoxel(x, y, z);
    }

    public void setVoxel(int x, int y, int z, boolean value) {
        root.setVoxel(x, y, z, value);
    }

    public int getVolume() {
        if (root == null) {
            return 0;
        }
        return root.getVolume();
    }

    public float getRealVolume() {
        return getVolume() * (float) Math.pow(getCellSize(), 3);
    }
}
