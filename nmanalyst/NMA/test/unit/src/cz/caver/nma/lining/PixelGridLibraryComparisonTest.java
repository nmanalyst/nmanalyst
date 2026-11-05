package cz.caver.nma.lining;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.core.vecmath.VecmathUtils;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import cz.caver.asymmetric.search.RingPixelMap;
import healpix.essentials.FastMath;
import healpix.essentials.HealpixBase;
import healpix.essentials.Pointing;
import healpix.essentials.RangeSet;
import healpix.essentials.Scheme;
import healpix.essentials.Vec3;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;

/**
 * RingPixelMap side by side with Java HEALPix, called through its public API, while the library is still in the
 * suite: the pixel centres against pix2vec, every disc query the lining-residue search makes on the case study's
 * structures (each atom's disc from each tunnel sphere, the cone around each pixel), and the sweep. A query whose
 * pixel sets differ is counted with each differing centre's distance from the disc's edge. With NMA_PIXELGRID_RECORD
 * set, the library's sweep answers are written to the record PixelGridRecordTest checks.
 *
 * @author Pierre Bedoucha
 */
public class PixelGridLibraryComparisonTest {

    private static HealpixBase base;

    @BeforeClass
    public static void theLibrarysGrid() throws Exception {
        MockServices.setServices(MacroGridController.class);
        base = new HealpixBase(RingPixelMap.NSIDE, Scheme.RING);
        assertEquals(RingPixelMap.NPIX, base.getNpix());
    }

    @Test
    public void theCentresAreTheLibrarysPix2vec() throws Exception {
        double largest = 0;
        for (int p = 0; p < RingPixelMap.NPIX; p++) {
            Vec3 v = base.pix2vec(p);
            double[] c = RingPixelMap.centre(p);
            largest = Math.max(largest, Math.max(Math.abs(v.x - c[0]), Math.max(Math.abs(v.y - c[1]), Math.abs(v.z - c[2]))));
        }
        System.out.println("PixelGridComparison: centres, largest difference from pix2vec over 3,072 pixels: " + largest);
        assertTrue("largest difference " + largest, largest < 1e-14);
    }

    @Test
    public void everyQueryOfTheSearchOnTheCaseStudyIsTheLibrarys() throws Exception {
        PixelGridFixture.requireFrozenData();
        List<Vector4f> spheres = PixelGridFixture.spheres();
        Tally atoms = new Tally();
        double smallest = Double.MAX_VALUE;
        double largest = 0;
        for (Map.Entry<String, File> e : PixelGridFixture.structureFiles().entrySet()) {
            Structure structure = PixelGridFixture.structure(e.getValue());
            Pointing ptg = new Pointing();
            Vector3f toAtom = new Vector3f();
            for (Vector4f sphere : spheres) {
                for (Atom atom : structure.getAtoms()) {
                    if (atom.getResidue().isSolvent()) {
                        continue;
                    }
                    Vector3f pos = atom.getPosition(0);
                    if (pos == null) {
                        continue;
                    }
                    // as LiningResidues.search builds the library's query
                    toAtom.set(pos.x - sphere.x, pos.y - sphere.y, pos.z - sphere.z);
                    ptg.theta = FastMath.atan2(Math.sqrt(toAtom.x * toAtom.x + toAtom.y * toAtom.y), toAtom.z);
                    ptg.phi = FastMath.atan2(toAtom.y, toAtom.x);
                    if (ptg.phi < 0.) {
                        ptg.phi += 2 * Math.PI;
                    }
                    if (ptg.phi >= 2 * Math.PI) {
                        ptg.phi -= 2 * Math.PI;
                    }
                    float distance = VecmathUtils.distance(pos, sphere);
                    float atomRadius = atom.getType().getVDWRadius();
                    double angle = Math.atan(atomRadius / distance);
                    smallest = Math.min(smallest, angle);
                    largest = Math.max(largest, angle);
                    double[] u = {toAtom.x, toAtom.y, toAtom.z};
                    atoms.add(sorted(base.queryDisc(ptg, angle)), RingPixelMap.queryDisc(u[0], u[1], u[2], angle), u, angle);
                }
            }
        }
        Tally cones = new Tally();
        for (int p = 0; p < RingPixelMap.NPIX; p++) {
            double[] c = RingPixelMap.centre(p);
            cones.add(sorted(base.queryDisc(new Pointing(base.pix2vec(p)), PixelGridFixture.CONE)),
                    RingPixelMap.queryDisc(c[0], c[1], c[2], PixelGridFixture.CONE), c, PixelGridFixture.CONE);
        }
        System.out.println("PixelGridComparison: per-atom discs on " + PixelGridFixture.structureFiles().size()
                + " structures x " + spheres.size() + " spheres: " + atoms + "; radii " + smallest + " to " + largest);
        System.out.println("PixelGridComparison: 60-degree cones around the 3,072 centres: " + cones);
        for (String d : atoms.details) {
            System.out.println("PixelGridComparison:   per-atom difference: " + d);
        }
        for (String d : cones.details) {
            System.out.println("PixelGridComparison:   cone difference: " + d);
        }
        assertEquals("RingPixelMap against the definition, per-atom discs: " + atoms, 0, atoms.oursWrong);
        assertEquals("RingPixelMap against the definition, cones: " + cones, 0, cones.oursWrong);
        assertEquals("per-atom discs differing away from the edge: " + atoms, 0,
                atoms.libraryOutside + atoms.libraryMissesInside);
    }

    @Test
    public void theSweepIsTheLibrarys() throws Exception {
        List<double[]> queries = PixelGridFixture.sweepQueries();
        Tally sweep = new Tally();
        Tally edges = new Tally();
        int plain = PixelGridFixture.SWEEP_DIRECTIONS * PixelGridFixture.SWEEP_RADII.length;
        List<long[]> records = new ArrayList<>();
        for (int i = 0; i < queries.size(); i++) {
            double[] q = queries.get(i);
            int[] library = sorted(base.queryDisc(new Pointing(new Vec3(q[0], q[1], q[2])), q[3]));
            int[] ours = RingPixelMap.queryDisc(q[0], q[1], q[2], q[3]);
            (i < plain ? sweep : edges).add(library, ours, q, q[3]);
            records.add(PixelGridFixture.record(library));
        }
        System.out.println("PixelGridComparison: sweep, " + PixelGridFixture.SWEEP_DIRECTIONS + " directions x "
                + PixelGridFixture.SWEEP_RADII.length + " radii: " + sweep + "; edge queries (a centre "
                + PixelGridFixture.EDGE + " rad inside or outside): " + edges);
        if (System.getenv("NMA_PIXELGRID_RECORD") != null) {
            File folder = PixelGridFixture.dataFolder();
            assertTrue(folder.isDirectory() || folder.mkdirs());
            try (DataOutputStream out = new DataOutputStream(new FileOutputStream(new File(folder, PixelGridFixture.SWEEP_FILE)))) {
                out.writeInt(PixelGridFixture.SWEEP_MAGIC);
                out.writeInt(records.size());
                for (long[] r : records) {
                    out.writeShort((int) r[0]);
                    out.writeInt((int) r[1]);
                }
            }
            List<String> lines = new ArrayList<>();
            lines.add("# The sweep queries (by index) whose pixels Java HEALPix's queryDisc gave differently from the"
                    + " definition RingPixelMap follows; every other query's answer is the library's.");
            for (int i : sweep.differingQueries) {
                lines.add(String.valueOf(i));
            }
            for (int i : edges.differingQueries) {
                lines.add(String.valueOf(plain + i));
            }
            java.nio.file.Files.write(new File(folder, PixelGridFixture.SWEEP_DIFFERENCES_FILE).toPath(), lines,
                    java.nio.charset.StandardCharsets.UTF_8);
            System.out.println("PixelGridComparison: recorded the library's " + records.size() + " sweep answers, "
                    + (lines.size() - 1) + " of them differing from RingPixelMap's");
        } else {
            long[][] recorded = PixelGridFixture.readSweepRecord();
            assertEquals(records.size(), recorded.length);
            for (int i = 0; i < recorded.length; i++) {
                assertTrue("query " + i + " differs from the record", Arrays.equals(records.get(i), recorded[i]));
            }
        }
        for (String d : sweep.details) {
            System.out.println("PixelGridComparison:   sweep difference: " + d);
        }
        for (String d : edges.details) {
            System.out.println("PixelGridComparison:   edge difference: " + d);
        }
        assertEquals("RingPixelMap against the definition, sweep: " + sweep, 0, sweep.oursWrong);
        assertEquals("RingPixelMap against the definition, edge queries: " + edges, 0, edges.oursWrong);
    }

    private static int[] sorted(RangeSet set) {
        List<Integer> pixels = new ArrayList<>();
        RangeSet.ValueIterator it = set.valueIterator();
        while (it.hasNext()) {
            pixels.add((int) it.next());
        }
        int[] out = new int[pixels.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = pixels.get(i);
        }
        Arrays.sort(out);
        return out;
    }

    /**
     * Queries counted and those whose pixel sets differ. Each differing pixel is classed by its centre's angle from
     * the direction against the radius: within 1e-7 rad of the edge; returned by the library though outside the
     * disc; inside the disc but left out by the library. A pixel RingPixelMap gets wrong against the definition (kept
     * though more than 1e-12 rad outside, or left out though more than 1e-12 rad inside) is counted apart.
     */
    static final class Tally {
        long queries;
        long differing;
        long pixels;
        long edge;
        long libraryOutside;
        long libraryMissesInside;
        long oursWrong;
        long queriesWithLibraryOutside;
        double nearestEdge = Double.MAX_VALUE;
        double farthestEdge;
        double farthestOutside;
        final List<Integer> differingQueries = new ArrayList<>();
        final List<String> details = new ArrayList<>();

        void add(int[] library, int[] ours, double[] direction, double radius) {
            int index = (int) queries++;
            if (Arrays.equals(library, ours)) {
                return;
            }
            differing++;
            differingQueries.add(index);
            double n = Math.sqrt(direction[0] * direction[0] + direction[1] * direction[1] + direction[2] * direction[2]);
            double[] u = {direction[0] / n, direction[1] / n, direction[2] / n};
            boolean outside = false;
            for (int p : symmetricDifference(library, ours)) {
                pixels++;
                boolean inOurs = Arrays.binarySearch(ours, p) >= 0;
                double angle = PixelGridFixture.angle(RingPixelMap.centre(p), u);
                double margin = angle - radius;
                if (Math.abs(margin) <= 1e-7) {
                    edge++;
                    nearestEdge = Math.min(nearestEdge, Math.abs(margin));
                    farthestEdge = Math.max(farthestEdge, Math.abs(margin));
                } else if (!inOurs && margin > 0) {
                    libraryOutside++;
                    outside = true;
                    farthestOutside = Math.max(farthestOutside, margin);
                } else if (inOurs && margin < 0) {
                    libraryMissesInside++;
                }
                if ((inOurs && margin > 1e-12) || (!inOurs && margin < -1e-12)) {
                    oursWrong++;
                }
                if (details.size() < 6) {
                    details.add("pixel " + p + (inOurs ? " ours only" : " library only") + ", " + margin
                            + " rad from the edge, radius " + radius + ", sizes " + library.length + "/" + ours.length);
                }
            }
            if (outside) {
                queriesWithLibraryOutside++;
            }
        }

        private static List<Integer> symmetricDifference(int[] a, int[] b) {
            List<Integer> out = new ArrayList<>();
            for (int p : a) {
                if (Arrays.binarySearch(b, p) < 0) {
                    out.add(p);
                }
            }
            for (int p : b) {
                if (Arrays.binarySearch(a, p) < 0) {
                    out.add(p);
                }
            }
            return out;
        }

        @Override
        public String toString() {
            return queries + " queries, " + differing + " differ" + (differing == 0 ? "" : " (" + pixels + " pixels: "
                    + edge + " within 1e-7 rad of the edge" + (edge == 0 ? "" : ", " + nearestEdge + " to " + farthestEdge)
                    + "; " + libraryOutside + " returned by the library outside the disc, in " + queriesWithLibraryOutside
                    + " queries"
                    + (libraryOutside == 0 ? "" : ", up to " + farthestOutside + " rad beyond it")
                    + "; " + libraryMissesInside + " inside it left out by the library)")
                    + "; RingPixelMap wrong against the definition: " + oursWrong;
        }
    }
}
