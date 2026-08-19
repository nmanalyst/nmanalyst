package cz.caver.asymmetric.search;

import com.caversoft.core.vecmath.Segment3f;
import com.caversoft.core.vecmath.Sphere3f;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import com.caversoft.core.utilities.Tools;
import cz.caver.controller.algorithm.lsms.LevelSetSurface;
import cz.visitlab.core.math.geometry.Intersection;
import cz.visitlab.core.math.geometry.Plane3f;
import healpix.essentials.FastMath;
import healpix.essentials.HealpixMapFloat;
import healpix.essentials.Pointing;
import healpix.essentials.RangeSet;
import healpix.essentials.Scheme;
import healpix.essentials.Vec3;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Point3f;
import javax.vecmath.Point3i;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

/**
 *
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class LiningResidues {

    protected HealpixMapFloat[] healpixes;
    private Set<Atom> mask;
    public List<Point3f> points;
    public float cellsize;
    public static float PT_NOTHING_VISIBLE = Float.MAX_VALUE;
    public static float PT_INSIDE = -100;
    public static float PT_RESIDUE = -1;
    public static float PT_FILTER_CONE = -10;
    public static float PT_FILTER_SURFACE = -20;
    public static float PT_FILTER_NOT_MOLE = -30;

    private static class SearchEntry {

        private int sphereIndex;
        private int area;
        private float depth;

        public SearchEntry(int sphereIndex, float depth) {
            this.sphereIndex = sphereIndex;
            this.depth = depth;
            this.area = 1;
        }

        public int getSphereIndex() {
            return sphereIndex;
        }

        public int getArea() {
            return area;
        }

        public float getDepth() {
            return depth;
        }

        public void incrementArea() {
            area++;
        }

        public void minDistance(float distance) {
            this.depth = Math.min(this.depth, distance);
        }
    }
    private int resolution;

    public LiningResidues() {
        this(16);
    }

    public LiningResidues(int resolution) {
        this.resolution = resolution;
        this.points = new ArrayList<>();
    }

    public void setMask(Set<Atom> mask) {
        this.mask = mask;
    }

    /**
     * Clamps a requested snapshot index into the range the structure actually
     * stores.
     *
     * <p>The position store is index-addressed —
     * {@code FastAtomPositions.getPosition} is
     * {@code positions.get(snapshotId).get(atomId)} — so an out-of-range index
     * throws rather than degrading. While the lining read took no snapshot
     * argument it followed the display frame and could not go out of range; now
     * that it reads by index it can, and a STATIC structure carrying a tunnel
     * whose reference snapshot id is greater than zero would crash the selection.
     * That combination has already appeared in the logs.</p>
     *
     * <p>For a static structure the clamp is exact rather than a compromise: there
     * is one conformation and every index denotes it. For a dynamic structure an
     * out-of-range index means the tunnel and the structure disagree about how
     * many frames exist, which is a real inconsistency.</p>
     *
     * <p>It clamps SILENTLY, deliberately. This module has no logger, and adding
     * {@code java.util.logging} here throws inside the suite's own
     * {@code com.caversoft.log} handler under the standalone test runner. The
     * condition is instead made visible where a working logger already exists: the
     * {@code _SELECTION} provenance line prints {@code readSnapshot} alongside
     * {@code structureSnapshots}, so a clamped read shows as a read index at or
     * beyond the snapshot count.</p>
     */
    private static int snapshotInRange(Structure structure, int keyframe) {
        int count = structure == null ? 0 : structure.getSnapshotCount();
        if (count <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(keyframe, count - 1));
    }

    public Set<Residue> getResidues(Structure structure, Tunnel tunnel, int keyframe) {
        Set<Residue> residues = new HashSet<>();
        for (SearchResult sr : getAtomSearchResults(structure, tunnel, keyframe)) {
            residues.add(sr.getAtom().getResidue());
        }
        return residues;
    }

    public Set<Atom> getAtoms(Structure structure, Tunnel tunnel, int keyframe) {
        Set<Atom> atoms = new HashSet<>();
        for (SearchResult sr : getAtomSearchResults(structure, tunnel, keyframe)) {
            atoms.add(sr.getAtom());
        }
        return atoms;
    }

    public List<SearchResult> getAtomSearchResults(Structure structure, Tunnel tunnel, int keyframe) {
        TunnelSnapshot ts = tunnel.getTunnelSnapshotById(keyframe);
        healpixes = new HealpixMapFloat[ts.getSphereCount()];

        Map<Atom, SearchResult> result = new HashMap<>();
        List<SearchResult> oneSphereResults = new ArrayList<>();
        // EVERY sphere, the last one included. This used to read
        // "index < ts.getSphereCount() - 1", which silently skipped the final
        // sphere: the array above is allocated at getSphereCount() and was filled
        // one short, leaving a hole that writeHelpixesPoints still null-guards.
        //
        // It was an off-by-one, not a boundary rule. It searched sphere 0's
        // outward cap but never the last sphere's, so the tunnel's two ends were
        // treated differently, and no comment anywhere justified the asymmetry.
        // On the 4TPO tunnel it dropped GLN71, whose OE1 lies 3.342 A from the
        // last sphere's centre — inside that sphere's 4.194 A candidate shell, so
        // a genuine wall atom the radius estimator then never saw. The subclass
        // NMAController.RobustLiningResidues always covered all of them, so this
        // also means one tunnel gave two different linings depending on whether
        // the CNMV chart asked (this loop) or the SNMV asked (the subclass).
        //
        // LiningCoverageParityTest pins both halves: that every sphere is
        // searched, and that the two implementations agree.
        for (int index = 0; index < ts.getSphereCount(); index++) {
            // find elements for one sphere
            oneSphereResults.addAll(search(structure, index, ts.getSphere(index), ts.getSpheres(), keyframe));
        }

        // add found residues
        for (SearchResult sr : oneSphereResults) {
            //filter out to distant results
            //if (sr.distance < average + 2) {
            SearchResult oldResult = result.get(sr.getAtom());
            if (oldResult == null) {
                result.put(sr.getAtom(), sr);
            } else if (sr.getDepth() < oldResult.getDepth()) {
                //insert the search result with minimal distance 
                result.put(sr.getAtom(), sr);
            }
            //}
        }
        return new ArrayList<>(result.values());
    }

    /**
     * Finds the atoms visible from one tunnel sphere, at ONE stated conformation.
     *
     * <p>{@code keyframe} names the snapshot every coordinate in this search is
     * read at: the tunnel spheres in the caller, the atom positions here, and the
     * level-set surface used by the constraint below. Before it was threaded
     * through, the caller selected spheres by keyframe and then dropped it, so the
     * atom coordinates came from {@code Atom.getPosition()} — the structure's
     * current DISPLAY frame — and the surface came from a hardcoded snapshot 0. A
     * single call mixed three conformations, and with animation interpolation
     * enabled the atom read returned a Hermite blend of four keyframes, i.e. a
     * conformation that was never generated. The lining that came back was not the
     * lining of anything.</p>
     *
     * <p>Observed on 4TPO {@code tun_cl_025_1}: the same tunnel at the same
     * reference snapshot returned 33/274, 36/303, 38/313, 38/324 and 52/423
     * residues/atoms across one afternoon, tracking nothing in the arguments. One
     * of those selections omitted His176, which supplies five of the twelve atoms
     * in the gate sphere's contact shell.</p>
     *
     * <p>Note that {@code Atom.getPosition(int)} routes to
     * {@code Structure.getAtomPosition(Atom, int)}, which is a direct indexed
     * lookup with no interpolation branch. Passing the keyframe therefore forces a
     * single-frame read regardless of the animation state; no separate
     * interpolation guard is needed.</p>
     *
     * @param keyframe the snapshot every coordinate in this search is read at
     */
    protected List<SearchResult> search(Structure structure, int sphereIndex, Vector4f sphere, List<Vector4f> others, int keyframe) {
        // Never let an out-of-range snapshot id reach the index-addressed position
        // store: it throws rather than degrading. See snapshotInRange.
        keyframe = snapshotInRange(structure, keyframe);
        // create list of spheres) {
        List<SearchResult> result = new ArrayList<>();
        HealpixMapFloat searchDepths;
        try {
            searchDepths = new HealpixMapFloat(resolution, Scheme.RING);
        } catch (Exception e) {
            Exceptions.printStackTrace(e);
            return Collections.emptyList();
        }

        searchDepths.fill(PT_NOTHING_VISIBLE);
        Atom atoms[] = new Atom[(int) searchDepths.getNpix()];

        Map<Atom, SearchEntry> searchEntries = new HashMap<>();

        // remove intersection points
        for (int pixel = 0; pixel < searchDepths.getNpix(); pixel++) {
            try {
                Vec3 vec = searchDepths.pix2vec(pixel);
                vec.normalize();
                vec.scale(sphere.w);

                Point3f point = new Point3f(sphere.x + (float) vec.x, sphere.y + (float) vec.y, sphere.z + (float) vec.z);
                for (int index = 0; index < others.size(); index++) {
                    if (sphereIndex != index && Sphere3f.contains(others.get(index), point)) {
                        searchDepths.setPixel(pixel, PT_INSIDE);
                        break;
                    }
                }
            } catch (Exception ex) {
            }
        }

        // determine visible atoms
        Pointing ptg = new Pointing();
        Vector3f toAtom = new Vector3f();
        for (Atom atom : structure.getAtoms()) {
            if (!atom.getResidue().isSolvent()) {
                Vector3f pos = atom.getPosition(keyframe);
                if (pos == null) {
                    // The two position stores disagree on a missing entry:
                    // FastAtomPositions throws IndexOutOfBounds, while
                    // BufferedAtomPositions RETURNS NULL (its own line reads
                    // "TODO throw invalid argument exception") for an atom id past
                    // the snapshot with no extraPositions. snapshotInRange covers
                    // the range case; this covers the null one. Skipping is right:
                    // an atom with no coordinate at this snapshot cannot occlude
                    // anything, and it never enters searchEntries, so the surface
                    // constraint below never sees it either.
                    continue;
                }
                toAtom.set(pos.x - sphere.x, pos.y - sphere.y, pos.z - sphere.z);

                // code from HEALPix Pointing constructor
                ptg.theta = FastMath.atan2(Math.sqrt(toAtom.x * toAtom.x + toAtom.y * toAtom.y), toAtom.z);
                ptg.phi = FastMath.atan2(toAtom.y, toAtom.x);
                if (ptg.phi < 0.) {
                    ptg.phi += 2 * Math.PI;
                }
                if (ptg.phi >= 2 * Math.PI) {
                    ptg.phi -= 2 * Math.PI;
                }

                float distance = VecmathUtils.distance(pos, sphere);
                float atomRadius = atom.getType().getVDWRadius()/* + controller.getProbe()*/;
                // Set min depth to 0 due to numerical or approximative errors
                float depth = Math.max(0.0f, distance - atomRadius - sphere.w);
                double angle = Math.atan(atomRadius / distance);

                RangeSet pixels;
                try {
                    pixels = searchDepths.queryDisc(ptg, angle);
                } catch (Exception e) {
                    Exceptions.printStackTrace(e);
                    continue;
                }

                RangeSet.ValueIterator itPixels = pixels.valueIterator();
                while (itPixels.hasNext()) {
                    long pixel = itPixels.next();
                    float currentDepth = searchDepths.getPixel(pixel);
                    if (depth < currentDepth) {
                        searchDepths.setPixel(pixel, depth);
                        atoms[(int) pixel] = atom;
                    }
                }
            }
        }

        // filter pixels  
        if (mask == null) {
            try {
                float[] modifiedData = searchDepths.getData().clone();
                for (int pixel = 0; pixel < searchDepths.getNpix(); pixel++) {
                    if (searchDepths.getPixel(pixel) > 0 && searchDepths.getPixel(pixel) != PT_NOTHING_VISIBLE) {
                        ptg = new Pointing(searchDepths.pix2vec(pixel));
                        RangeSet pixels = searchDepths.queryDisc(ptg, 60 * Math.PI / 180);

                        float maxdepth = Float.MIN_VALUE, mindepth = Float.MAX_VALUE;
                        RangeSet.ValueIterator itPixels = pixels.valueIterator();
                        while (itPixels.hasNext()) {
                            long pix = itPixels.next();
                            float value = searchDepths.getPixel(pix);
                            if (value > maxdepth && value != PT_NOTHING_VISIBLE) {
                                maxdepth = value;
                            }
                            if (value < mindepth && value > 0) {
                                mindepth = value;
                            }
                        }
                        if (searchDepths.getPixel(pixel) /* maxdist*/ >= mindepth + 2.f) {
                            modifiedData[pixel] = PT_FILTER_CONE;
                        }
                    }
                }
                searchDepths.setDataAndScheme(modifiedData, Scheme.RING);
            } catch (Exception ex) {
                Exceptions.printStackTrace(ex);
            }
        } else {
            //filter pixels corresponds to atoms that are not in the mask set
            try {
                float[] modifiedData = searchDepths.getData().clone();
                for (int pixel = 0; pixel < searchDepths.getNpix(); pixel++) {
                    if (searchDepths.getPixel(pixel) > 0 && searchDepths.getPixel(pixel) != PT_NOTHING_VISIBLE) {
                        if (!mask.contains(atoms[pixel])) {
                            modifiedData[pixel] = PT_FILTER_NOT_MOLE;

                        }
                    }
                }
                searchDepths.setDataAndScheme(modifiedData, Scheme.RING);
            } catch (Exception ex) {
                Exceptions.printStackTrace(ex);
            }
        }

        // create search entries
        Map<Atom, List<Integer>> pixels = new HashMap<>();
        for (int pixel = 0; pixel < searchDepths.getNpix(); pixel++) {
            if (searchDepths.getPixel(pixel) >= 0) {
                Atom element = atoms[pixel];
                if (element == null) {
                    continue; // this solves distance == NOTHING_VISIBLE;
                }

                if (!pixels.containsKey(element)) {
                    pixels.put(element, new ArrayList<Integer>());
                }
                pixels.get(element).add(pixel);

                SearchEntry entry = searchEntries.get(element);
                float depth = searchDepths.getPixel(pixel);
                if (entry != null) {
                    entry.incrementArea();
                    entry.minDistance(depth);
                } else {
                    searchEntries.put(element, new SearchEntry(sphereIndex, depth));
                }
            }
        }

        // create search result
        for (Map.Entry<Atom, SearchEntry> se : searchEntries.entrySet()) {
            SearchEntry entry = se.getValue();
            Atom atom = se.getKey();

            boolean surfaceConstraintFailed = false;
            if (mask == null) {
                // filter atoms using surface constraint
                MacroGridController controller = Lookup.getDefault().lookup(MacroGridController.class);
                LevelSetSurface surface = controller.getSurface(structure, keyframe);
                if (surface == null) {
                    // compute surface with probe size equals to last sphere + 0.5f or minimum 1.4
                    float gate = Math.max(others.get(0).w, others.get(others.size() - 1).w); // if it is pore
                    surface = controller.computeSurface(structure, keyframe, Math.max(1.4f, gate + 0.5f));
                }

                Point3i min = new Point3i(
                        (int) Math.floor((Math.min(atom.getPosition(keyframe).x, sphere.x) - surface.getMinXYZ().x) / surface.getCellSize()),
                        (int) Math.floor((Math.min(atom.getPosition(keyframe).y, sphere.y) - surface.getMinXYZ().y) / surface.getCellSize()),
                        (int) Math.floor((Math.min(atom.getPosition(keyframe).z, sphere.z) - surface.getMinXYZ().z) / surface.getCellSize()));

                Point3i max = new Point3i(
                        (int) Math.ceil((Math.max(atom.getPosition(keyframe).x, sphere.x) - surface.getMinXYZ().x) / surface.getCellSize()),
                        (int) Math.ceil((Math.max(atom.getPosition(keyframe).y, sphere.y) - surface.getMinXYZ().y) / surface.getCellSize()),
                        (int) Math.ceil((Math.max(atom.getPosition(keyframe).z, sphere.z) - surface.getMinXYZ().z) / surface.getCellSize()));

                Segment3f line = new Segment3f(Tools.toPoint3f(sphere), Tools.toPoint3f(atom.getPosition(keyframe)));


                cellsize = surface.getCellSize();
                Point3f corner = new Point3f();
                Vector3f vec_X = new Vector3f(1, 0, 0);
                Vector3f vec_Y = new Vector3f(0, 1, 0);
                Vector3f vec_Z = new Vector3f(0, 0, 1);

                for (int i = min.x; i < max.x; i++) {
                    for (int j = min.y; j < max.y; j++) {
                        for (int k = min.z; k < max.z; k++) {
                            corner.set(i, j, k);
                            corner.scale(cellsize);
                            corner.add(surface.getMinXYZ());
                            //points.add(new Point3f(corner));

                            if (testIntersectionMin(line, corner, vec_X)
                                    || testIntersectionMin(line, corner, vec_Y)
                                    || testIntersectionMin(line, corner, vec_Z)) {
                                if (surface.getResult().get(i, j, k) == false) {
                                    surfaceConstraintFailed = true;
                                }
                            }

                            corner.x += cellsize;
                            corner.y += cellsize;
                            corner.z += cellsize;

                            if (testIntersectionMax(line, corner, vec_X)
                                    || testIntersectionMax(line, corner, vec_Y)
                                    || testIntersectionMax(line, corner, vec_Z)) {
                                points.add(new Point3f(corner));
                                if (surface.getResult().get(i, j, k) == false) {
                                    surfaceConstraintFailed = true;
                                }
                            }
                        }
                    }

                }
            }

            if (!surfaceConstraintFailed) {
                result.add(new SearchResult(atom, entry.getSphereIndex(), entry.getArea(), entry.getDepth()));
            } else {
                for (int pix : pixels.get(atom)) {
                    searchDepths.setPixel(pix, PT_FILTER_SURFACE);
                }
            }
        }

        for (SearchResult sr : result) {
            for (Atom a : sr.getAtom().getResidue().getAtoms()) {
                if (pixels.get(a) != null) {
                    for (int pix : pixels.get(a)) {
                        if (searchDepths.getPixel(pix) == PT_FILTER_CONE || searchDepths.getPixel(pix) == PT_FILTER_SURFACE) {
                            searchDepths.setPixel(pix, PT_RESIDUE);
                        }
                    }
                }
            }
        }

        healpixes[sphereIndex] = searchDepths;
        return result;
    }

    private boolean testIntersectionMin(Segment3f line, Point3f corner, Vector3f vector) {
        Plane3f plane = new Plane3f();
        Point3f intersection = new Point3f();

        plane.set(vector, corner);
        Intersection inter = plane.intersection(line, intersection);
        if (inter == Intersection.POINT) {
            if (intersection.x >= corner.x
                    && intersection.x <= corner.x + cellsize
                    && intersection.y >= corner.y
                    && intersection.y <= corner.y + cellsize
                    && intersection.z >= corner.z
                    && intersection.z <= corner.z + cellsize) {
                return true;
            }
        }
        return false;
    }

    private boolean testIntersectionMax(Segment3f line, Point3f corner, Vector3f vector) {
        Plane3f plane = new Plane3f();
        Point3f intersection = new Point3f();

        plane.set(vector, corner);
        Intersection inter = plane.intersection(line, intersection);
        if (inter == Intersection.POINT) {
            if (intersection.x <= corner.x
                    && intersection.x >= corner.x - cellsize
                    && intersection.y <= corner.y
                    && intersection.y >= corner.y - cellsize
                    && intersection.z <= corner.z
                    && intersection.z >= corner.z - cellsize) {
                return true;
            }
        }
        return false;
    }

    public HealpixMapFloat[] getHealpixes() {
        return healpixes;
    }

    public void writeHelpixesPoints(Structure structure, String string) {
        int nothing_visible = 0, filter_cone = 0, filter_surface = 0, residues = 0, lining = 0, not_mole = 0;

        for (HealpixMapFloat map : healpixes) {
            if (map != null) {
                for (int pixel = 0; pixel < map.getNpix(); pixel++) {
                    if (map.getPixel(pixel) == PT_NOTHING_VISIBLE) {
                        nothing_visible++;
                    } else if (map.getPixel(pixel) == PT_RESIDUE) {
                        residues++;
                    } else if (map.getPixel(pixel) == PT_FILTER_CONE) {
                        filter_cone++;
                    } else if (map.getPixel(pixel) == PT_FILTER_SURFACE) {
                        filter_surface++;
                    } else if (map.getPixel(pixel) == PT_FILTER_NOT_MOLE) {
                        not_mole++;
                    } else if (map.getPixel(pixel) >= 0) {
                        lining++;
                    }
                }
            }
        }

        float total = filter_cone + filter_surface + residues + lining + not_mole;
        float covered = 100.f * (lining + residues) / total;
        float filtered = 100.f * (filter_cone + filter_surface) / total;
        float filtered_cone = 100.f * (filter_cone) / total;
        float filtered_surface = 100.f * (filter_surface) / total;
        float filtered_not_mole = 100.f * (not_mole) / total;

        try {
            FileWriter writer = new FileWriter(new File("results - points.csv"), true);
            writer.write(
                    string + ";" + structure.getName() + ";"
                    + nothing_visible + ";" + filter_cone + ";" + filter_surface + ";"
                    + residues + ";" + lining + ";" + not_mole + ";" + total + ";"
                    + covered + ";" + filtered + ";" + filtered_cone + ";" + filtered_surface + ";" + filtered_not_mole + "\n");
            writer.close();
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }

    }
}
