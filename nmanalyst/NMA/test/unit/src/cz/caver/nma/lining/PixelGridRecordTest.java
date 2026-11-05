package cz.caver.nma.lining;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import cz.caver.asymmetric.search.RingPixelMap;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;

/**
 * RingPixelMap and the lining-residue search against the answers recorded from Java HEALPix before its removal
 * (NMA/test/unit/data/pixel_grid): every sweep query's pixel set (its size and hash), equal to the library's but for
 * the queries recorded as differing (where the library's queryDisc strays from its definition), and the lining residues the
 * search returns for the case study's tunnel on each of its structures. With NMA_PIXELGRID_RECORD set, the lining
 * residues are recorded instead of checked.
 *
 * @author Pierre Bedoucha
 */
public class PixelGridRecordTest {

    @BeforeClass
    public static void theSurfaceController() {
        MockServices.setServices(MacroGridController.class);
    }

    @Test
    public void everySweepQueryGivesTheRecordedPixels() throws Exception {
        List<double[]> queries = PixelGridFixture.sweepQueries();
        long[][] recorded = PixelGridFixture.readSweepRecord();
        assertEquals("sweep queries", recorded.length, queries.size());
        List<Integer> differing = new ArrayList<>();
        for (int i = 0; i < recorded.length; i++) {
            double[] q = queries.get(i);
            long[] ours = PixelGridFixture.record(RingPixelMap.queryDisc(q[0], q[1], q[2], q[3]));
            if (ours[0] != recorded[i][0] || ours[1] != recorded[i][1]) {
                differing.add(i);
            }
        }
        Set<Integer> expected = PixelGridFixture.readSweepDifferences();
        System.out.println("PixelGridRecord: " + recorded.length + " sweep queries, " + differing.size()
                + " differ from the library's record (" + expected.size() + " recorded as differing)");
        assertEquals("the queries that differ from the library's record", expected, new TreeSet<>(differing));
    }

    /** The cone filter's table, built once, is the direct 60-degree query around each of the 3,072 centres. */
    @Test
    public void theConeTableIsTheDirectQuery() {
        int differing = 0;
        for (int p = 0; p < RingPixelMap.NPIX; p++) {
            double[] c = RingPixelMap.centre(p);
            int[] direct = RingPixelMap.queryDisc(c[0], c[1], c[2], RingPixelMap.CONE_RADIUS);
            short[] table = RingPixelMap.cone(p);
            boolean same = direct.length == table.length;
            for (int i = 0; same && i < direct.length; i++) {
                same = direct[i] == table[i];
            }
            if (!same) {
                differing++;
            }
        }
        assertEquals("centres whose table entry differs from the direct query", 0, differing);
    }

    @Test
    public void theLiningResiduesAreTheRecordedOnes() throws Exception {
        PixelGridFixture.requireFrozenData();
        Tunnel tunnel = PixelGridFixture.tunnel();
        Map<String, String> found = new LinkedHashMap<>();
        long start = System.nanoTime();
        for (Map.Entry<String, File> e : PixelGridFixture.structureFiles().entrySet()) {
            found.put(e.getKey(), PixelGridFixture.liningResidues(PixelGridFixture.structure(e.getValue()), tunnel));
        }
        long millis = (System.nanoTime() - start) / 1_000_000;
        String reference = found.get("reference");
        System.out.println("PixelGridRecord: lining residues of the case study's tunnel on " + found.size()
                + " structures in " + millis + " ms; the reference's " + (reference.isEmpty() ? 0 : reference.split(",").length)
                + ": " + reference);
        if (System.getenv("NMA_PIXELGRID_RECORD") != null) {
            List<String> lines = new ArrayList<>();
            lines.add("# The lining residues of the case study's tunnel (CAVER cluster 25 of out_20260815230618_outp)"
                    + " as LiningResidues found them with Java HEALPix, by structure.");
            for (Map.Entry<String, String> e : found.entrySet()) {
                lines.add(e.getKey() + "\t" + e.getValue());
            }
            File folder = PixelGridFixture.dataFolder();
            assertTrue(folder.isDirectory() || folder.mkdirs());
            Files.write(new File(folder, PixelGridFixture.LINING_FILE).toPath(), lines, StandardCharsets.UTF_8);
            System.out.println("PixelGridRecord: recorded the lining residues of " + found.size() + " structures");
            return;
        }
        Map<String, String> recorded = PixelGridFixture.readLiningRecord();
        assertEquals("structures", recorded.keySet(), found.keySet());
        List<String> differing = new ArrayList<>();
        for (String name : recorded.keySet()) {
            if (!recorded.get(name).equals(found.get(name))) {
                differing.add(name + ": recorded " + recorded.get(name) + ", found " + found.get(name));
            }
        }
        System.out.println("PixelGridRecord: " + differing.size() + " of " + recorded.size()
                + " structures differ from the recorded lining residues");
        assertEquals("structures whose lining residues differ:\n" + String.join("\n", differing), 0, differing.size());
    }
}
