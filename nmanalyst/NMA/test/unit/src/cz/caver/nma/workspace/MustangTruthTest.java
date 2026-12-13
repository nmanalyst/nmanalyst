package cz.caver.nma.workspace;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The alignment with the real Mustang, against a known answer (slow tier, beside the other classes that run Mustang).
 * <p>
 * The case study's 4TPO model writes its atom names from column 13; the rewrite before Mustang once moved every field of
 * such a file one column right, and Mustang aligned wrong coordinates and reported success. Here the model is aligned
 * with a copy of itself the test writes in the format's columns: the same atoms turned by a known rotation and moved by a
 * known translation. Mustang must pair every residue and superpose them exactly, in either order. Then the model is
 * aligned with 1Z8O (the pair of a reported case, P450s both): most residues paired, a P450's RMSD.
 * <p>
 * From Mustang's own output: the pairs are the .afasta's columns where both structures have a residue; the RMSD is over
 * the pairs' C-alpha atoms in Mustang's superposed .pdb. Lines start with "TRUTH|".
 */
public class MustangTruthTest {

    private static final List<Structure> OPENED = new ArrayList<>();
    private static final List<String> AMINO_ACIDS = Arrays.asList("ALA", "ARG", "ASN", "ASP", "CYS", "GLN", "GLU", "GLY",
            "HIS", "ILE", "LEU", "LYS", "MET", "PHE", "PRO", "SER", "THR", "TRP", "TYR", "VAL");

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @After
    public void close() throws Exception {
        for (Structure s : OPENED) {
            NetworkFixture.close(s);
        }
        OPENED.clear();
        RoundTrip.clearSession();
    }

    private static Structure open(File f, String name) throws Exception {
        Structure s = NetworkFixture.open(f, name);
        RendererPlacementReopenTest.renderable(s);
        OPENED.add(s);
        return s;
    }

    /** The model's ATOM records written again in the format's columns, each atom turned by r and moved by t. */
    private static File movedCopy(File model, Matrix4f r, Vector3f t) throws Exception {
        List<String> out = new ArrayList<>();
        for (String l : Files.readAllLines(model.toPath(), StandardCharsets.ISO_8859_1)) {
            if (!l.startsWith("ATOM")) {
                continue;
            }
            Point3f p = new Point3f(Float.parseFloat(l.substring(30, 38).trim()), Float.parseFloat(l.substring(38, 46).trim()),
                    Float.parseFloat(l.substring(46, 54).trim()));
            r.transform(p);
            p.add(t);
            String name = l.substring(12, 16).trim();
            String field = name.length() < 4 ? " " + String.format(Locale.ROOT, "%-3s", name) : name;
            out.add(l.substring(0, 12) + field + l.substring(16, 30)
                    + String.format(Locale.ROOT, "%8.3f%8.3f%8.3f", p.x, p.y, p.z) + l.substring(54));
        }
        out.add("END");
        File f = new File(RoundTrip.folder("truth"), "moved_4tpo_model.pdb");
        Files.write(f.toPath(), out, StandardCharsets.ISO_8859_1);
        return f;
    }

    /** One alignment, as the Align button runs it, and its numbers read back from Mustang's own files. */
    private static double[] align(String tag, Structure... order) throws Exception {
        int log = RoundTrip.log.lines.size();
        RendererPlacementReopenTest.align(order);
        File dir = null;
        List<String> lines = new ArrayList<>(RoundTrip.log.lines);
        for (int i = log; i < lines.size(); i++) {
            int k = lines.get(i).indexOf("Mustang alignment output directory: ");
            if (k >= 0) {
                dir = new File(lines.get(i).substring(k + "Mustang alignment output directory: ".length()).trim());
            }
        }
        assertNotNull(tag + ": Mustang's folder", dir);
        // the pairs: columns of the .afasta where both sequences have a residue
        List<String> seqs = new ArrayList<>();
        for (String l : Files.readAllLines(new File(dir, "testMustang.afasta").toPath(), StandardCharsets.ISO_8859_1)) {
            if (l.startsWith(">")) {
                seqs.add("");
            } else if (!seqs.isEmpty()) {
                seqs.set(seqs.size() - 1, seqs.get(seqs.size() - 1) + l.trim());
            }
        }
        assertEquals(tag + ": sequences", 2, seqs.size());
        List<int[]> pairs = new ArrayList<>();
        int k0 = 0;
        int k1 = 0;
        for (int c = 0; c < Math.min(seqs.get(0).length(), seqs.get(1).length()); c++) {
            boolean a = seqs.get(0).charAt(c) != '-';
            boolean b = seqs.get(1).charAt(c) != '-';
            if (a && b) {
                pairs.add(new int[] {k0, k1});
            }
            k0 += a ? 1 : 0;
            k1 += b ? 1 : 0;
        }
        // Mustang's superposition: its .pdb, one chain per structure in the order given
        List<List<Point3f>> sup = new ArrayList<>();
        char chain = 0;
        for (String l : Files.readAllLines(new File(dir, "testMustang.pdb").toPath(), StandardCharsets.ISO_8859_1)) {
            if (l.startsWith("ATOM") && l.substring(12, 16).trim().equals("CA")) {
                if (l.charAt(21) != chain) {
                    chain = l.charAt(21);
                    sup.add(new ArrayList<>());
                }
                sup.get(sup.size() - 1).add(new Point3f(Float.parseFloat(l.substring(30, 38).trim()),
                        Float.parseFloat(l.substring(38, 46).trim()), Float.parseFloat(l.substring(46, 54).trim())));
            }
        }
        // the 3D view's placement: each C-alpha's model position under its renderable's transformation
        List<List<Point3f>> view = new ArrayList<>();
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        for (Structure s : order) {
            Matrix4f m = new Matrix4f(rm.getRenderableStructure(s).getTransformation());
            m.transpose();
            List<Point3f> ca = new ArrayList<>();
            for (Chain c : s.getChains()) {
                for (Residue r : c.getResidues()) {
                    Atom a = r.getAlphaCarbon();
                    // Mustang reads the amino acids' C-alpha atoms; a ligand may hold an atom named CA (1Z8O's)
                    if (a != null && AMINO_ACIDS.contains(r.getIdentifier())) {
                        Vector3f p = a.getPosition(0);
                        Point3f q = new Point3f(p.x, p.y, p.z);
                        m.transform(q);
                        ca.add(q);
                    }
                }
            }
            view.add(ca);
        }
        assertEquals(tag + ": Mustang's residues of the first structure", view.get(0).size(), k0);
        assertEquals(tag + ": Mustang's residues of the second structure", view.get(1).size(), k1);
        double mustang = rmsd(sup, pairs);
        double placed = rmsd(view, pairs);
        String rmsRot = "";
        for (String l : Files.readAllLines(new File(dir, "testMustang.rms_rot").toPath(), StandardCharsets.ISO_8859_1)) {
            if (l.trim().startsWith("1|")) {
                rmsRot = l.trim().split("\\s+")[2];
            }
        }
        System.out.println(String.format(Locale.ROOT, "TRUTH|%s|order %s|pairs %d of %d and %d|Mustang's superposition RMSD %.4f"
                + "|its printed RMSD %s|3D view's placement RMSD %.4f", tag, Arrays.toString(Arrays.stream(order)
                        .map(Structure::getName).toArray()), pairs.size(), k0, k1, mustang, rmsRot, placed));
        return new double[] {pairs.size(), mustang, Double.parseDouble(rmsRot), placed, k0, k1};
    }

    private static double rmsd(List<List<Point3f>> xyz, List<int[]> pairs) {
        double sum = 0;
        for (int[] p : pairs) {
            sum += xyz.get(0).get(p[0]).distanceSquared(xyz.get(1).get(p[1]));
        }
        return Math.sqrt(sum / Math.max(1, pairs.size()));
    }

    @Test
    public void theModelAndAMovedCopyOfItAreSuperposedExactlyInEitherOrder() throws Exception {
        File model = NetworkFixture.outp();
        Matrix4f r = new Matrix4f();
        r.setIdentity();
        javax.vecmath.AxisAngle4f turn = new javax.vecmath.AxisAngle4f(1f, 2f, 3f, (float) Math.toRadians(40));
        r.set(turn);
        File copy = movedCopy(model, r, new Vector3f(12.5f, -7.25f, 30f));
        Structure a = open(model, "truth_model");
        Structure b = open(copy, "truth_moved");
        double[] ab = align("model first", a, b);
        double[] ba = align("copy first", b, a);
        for (double[] x : Arrays.asList(ab, ba)) {
            assertEquals("every residue paired", 407, (int) x[0]);
            assertTrue("Mustang's superposition RMSD below 0.05 A: " + x[1], x[1] < 0.05);
            assertTrue("Mustang's printed RMSD at most 0.05 A: " + x[2], x[2] <= 0.05);
            // the 3D view places the pair as Mustang superposes it: here the centre it turns about and Mustang's core
            // centre are nearly one point (on the reported pair they are not: about 1.6 A apart after the turn)
            assertTrue("the 3D view's placement RMSD below 0.05 A: " + x[3], x[3] < 0.05);
        }
        assertEquals("both orders: the same superposition RMSD", ab[1], ba[1], 0.01);
    }

    @Test
    public void the4tpoModelAnd1z8oArePairedAsTwoP450s() throws Exception {
        Structure model = open(NetworkFixture.outp(), "jan_4tpo_model");
        Structure z8o = open(NetworkFixture.z8o(), "jan_1z8o");
        double[] x = align("the reported pair", model, z8o);
        assertTrue("at least 350 residue pairs: " + (int) x[0], x[0] >= 350);
        assertTrue("Mustang's superposition RMSD below 3.5 A: " + x[1], x[1] < 3.5);
    }

    /** A copy of a structure file: every line cut to the length, or (length -1) its records' columns 77 to 78 blanked. */
    private static File edited(File from, String name, int length) throws Exception {
        List<String> out = new ArrayList<>();
        for (String l : Files.readAllLines(from.toPath(), StandardCharsets.ISO_8859_1)) {
            if (length < 0) {
                out.add((l.startsWith("ATOM") || l.startsWith("HETATM")) && l.length() >= 78 ? l.substring(0, 76) + "  " + l.substring(78) : l);
            } else {
                out.add(l.length() > length ? l.substring(0, length) : l);
            }
        }
        File f = new File(RoundTrip.folder("truth"), name + ".pdb");
        Files.write(f.toPath(), out, StandardCharsets.ISO_8859_1);
        return f;
    }

    @Test
    public void aStructureWithShortLinesAlignsAsItsUncutFile() throws Exception {
        Structure model = open(NetworkFixture.outp(), "short_4tpo_model");
        Structure z8o = open(NetworkFixture.z8o(), "short_1z8o");
        double[] whole = align("1Z8O uncut", model, z8o);
        for (int length : new int[] {66, 54}) {
            Structure cut = open(edited(NetworkFixture.z8o(), "1z8o_cut" + length, length), "short_1z8o_cut" + length);
            double[] x = align("1Z8O cut to " + length, model, cut);
            assertEquals("cut to " + length + ": the uncut file's residue pairs", (int) whole[0], (int) x[0]);
            assertEquals("cut to " + length + ": the uncut file's printed RMSD", whole[2], x[2], 0.0);
            assertEquals("cut to " + length + ": the uncut file's superposition RMSD", whole[1], x[1], 0.001);
        }
    }

    @Test
    public void theColumn13ModelWithoutElementsPairsEveryResidue() throws Exception {
        File model = NetworkFixture.outp();
        Matrix4f r = new Matrix4f();
        r.set(new javax.vecmath.AxisAngle4f(1f, 2f, 3f, (float) Math.toRadians(40)));
        Structure moved = open(movedCopy(model, r, new Vector3f(12.5f, -7.25f, 30f)), "noelement_moved");
        for (int length : new int[] {-1, 66}) {
            String what = length < 0 ? "columns 77 to 78 blank" : "every line cut to 66";
            Structure s = open(edited(model, "4tpo_model_" + (length < 0 ? "no_element" : "cut66"), length), "noelement_" + (length < 0 ? "blank" : "cut66"));
            double[] x = align("the model, " + what, s, moved);
            assertEquals(what + ": every residue paired", 407, (int) x[0]);
        }
    }
}
