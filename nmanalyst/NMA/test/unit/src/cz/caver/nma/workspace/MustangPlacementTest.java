package cz.caver.nma.workspace;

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
import java.util.List;
import java.util.Locale;
import javax.vecmath.AxisAngle4f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The 3D view places an aligned structure where Mustang's own superposition puts it (slow tier, real Mustang). Truth:
 * Mustang's superposed .pdb; every paired C-alpha atom of every moving structure lies, in the view's placement (the
 * reference's own shift taken off), within 0.05 A of its position there. Mustang turns a structure about the centre of
 * its paired C-alpha atoms; a view that turns it about another centre is shifted by (I - R)(other - paired), which is
 * large when only a part of a structure is paired (case b). Lines start with "PLACE|".
 */
public class MustangPlacementTest {

    static final double TRUTH = 0.05;
    private static final List<Structure> OPENED = new ArrayList<>();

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

    /** The model's ATOM records of its first {@code residues} residues, turned and moved, in the format's columns. */
    static File movedCopy(File model, int residues, float degrees, Vector3f t, String name) throws Exception {
        Matrix4f r = new Matrix4f();
        r.set(new AxisAngle4f(1f, 2f, 3f, (float) Math.toRadians(degrees)));
        List<String> out = new ArrayList<>();
        String last = null;
        int count = 0;
        for (String l : Files.readAllLines(model.toPath(), StandardCharsets.ISO_8859_1)) {
            if (!l.startsWith("ATOM")) {
                continue;
            }
            if (!l.substring(17, 27).equals(last)) {
                last = l.substring(17, 27);
                count++;
            }
            if (count > residues) {
                break;
            }
            Point3f p = new Point3f(Float.parseFloat(l.substring(30, 38).trim()), Float.parseFloat(l.substring(38, 46).trim()),
                    Float.parseFloat(l.substring(46, 54).trim()));
            r.transform(p);
            p.add(t);
            String n = l.substring(12, 16).trim();
            out.add(l.substring(0, 12) + (n.length() < 4 ? " " + String.format(Locale.ROOT, "%-3s", n) : n) + l.substring(16, 30)
                    + String.format(Locale.ROOT, "%8.3f%8.3f%8.3f", p.x, p.y, p.z) + l.substring(54));
        }
        out.add("END");
        File f = new File(RoundTrip.folder("placement"), name + ".pdb");
        Files.write(f.toPath(), out, StandardCharsets.ISO_8859_1);
        return f;
    }

    /** A structure's amino acids' C-alpha atoms in order: the residues Mustang reads. */
    static List<Atom> cAlphas(Structure s) {
        List<Atom> out = new ArrayList<>();
        for (Chain c : s.getChains()) {
            for (Residue r : c.getResidues()) {
                if (r.isAminoAcid() && r.getAlphaCarbon() != null) {
                    out.add(r.getAlphaCarbon());
                }
            }
        }
        return out;
    }

    static Point3f placed(Matrix4f m, Atom a) {
        Vector3f p = a.getPosition(0);
        Point3f q = new Point3f(p.x, p.y, p.z);
        m.transform(q);
        return q;
    }

    /**
     * The structures (the first the reference) checked against Mustang's latest output folder after {@code log}: for each
     * moving structure, the largest distance of a paired C-alpha atom from its place in Mustang's superposed file.
     */
    static double largestOffTruth(String tag, int log, Structure... order) throws Exception {
        return largestOffTruth(tag, mustangFolder(log), order);
    }

    /** Mustang's output folder of the latest alignment after log line {@code log}. */
    static File mustangFolder(int log) {
        File dir = null;
        for (String l : new ArrayList<>(RoundTrip.log.lines).subList(log, RoundTrip.log.lines.size())) {
            int k = l.indexOf("Mustang alignment output directory: ");
            if (k >= 0) {
                dir = new File(l.substring(k + "Mustang alignment output directory: ".length()).trim());
            }
        }
        assertNotNull("Mustang's folder", dir);
        return dir;
    }

    static double largestOffTruth(String tag, File dir, Structure... order) throws Exception {
        List<String> seqs = new ArrayList<>();
        for (String l : Files.readAllLines(new File(dir, "testMustang.afasta").toPath(), StandardCharsets.ISO_8859_1)) {
            if (l.startsWith(">")) {
                seqs.add("");
            } else if (!seqs.isEmpty()) {
                seqs.set(seqs.size() - 1, seqs.get(seqs.size() - 1) + l.trim());
            }
        }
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
        cz.caver.renderer.RenderManager rm = org.openide.util.Lookup.getDefault().lookup(cz.caver.renderer.RenderManager.class);
        Matrix4f[] m = new Matrix4f[order.length];
        for (int i = 0; i < order.length; i++) {
            m[i] = new Matrix4f(rm.getRenderableStructure(order[i]).getTransformation());
            m[i].transpose();
        }
        // the reference is not turned: its view position less its model position is the scene's common shift
        List<Atom> ref = cAlphas(order[0]);
        Point3f shift = placed(m[0], ref.get(0));
        Vector3f p0 = ref.get(0).getPosition(0);
        shift.sub(new Point3f(p0.x, p0.y, p0.z));
        double worst = 0;
        for (int s = 1; s < order.length; s++) {
            List<Atom> ca = cAlphas(order[s]);
            int k0 = 0;
            int k = 0;
            double one = 0;
            int pairs = 0;
            for (int c = 0; c < Math.min(seqs.get(0).length(), seqs.get(s).length()); c++) {
                boolean a = seqs.get(0).charAt(c) != '-';
                boolean b = seqs.get(s).charAt(c) != '-';
                if (a && b) {
                    Point3f q = placed(m[s], ca.get(k));
                    q.sub(shift);
                    one = Math.max(one, q.distance(sup.get(s).get(k)));
                    pairs++;
                }
                k0 += a ? 1 : 0;
                k += b ? 1 : 0;
            }
            System.out.println(String.format(Locale.ROOT, "PLACE|%s|%s against %s|pairs %d|largest distance from Mustang's place %.3f A",
                    tag, order[s].getName(), order[0].getName(), pairs, one));
            worst = Math.max(worst, one);
        }
        return worst;
    }

    private static void check(String tag, Structure... order) throws Exception {
        int log = RoundTrip.log.lines.size();
        RendererPlacementReopenTest.align(order);
        double d = largestOffTruth(tag, log, order);
        assertTrue(tag + ": every paired C-alpha within " + TRUTH + " A of Mustang's place; largest " + d, d < TRUTH);
    }

    @Test
    public void a_jansPairInBothOrders() throws Exception {
        Structure model = open(NetworkFixture.outp(), "place_4tpo");
        Structure z8o = open(NetworkFixture.z8o(), "place_1z8o");
        check("a 4TPO first", model, z8o);
        check("a 1Z8O first", z8o, model);
    }

    @Test
    public void b_aLopsidedPairInBothOrders() throws Exception {
        Structure model = open(NetworkFixture.outp(), "place_model");
        Structure half = open(movedCopy(NetworkFixture.outp(), 200, 120f, new Vector3f(25f, -40f, 15f), "half_4tpo"), "place_half");
        check("b half first", half, model);
        check("b model first", model, half);
    }

    @Test
    public void c_threeStructuresAtOnce() throws Exception {
        Structure model = open(NetworkFixture.outp(), "three_model");
        Structure copy = open(movedCopy(NetworkFixture.outp(), 10000, 40f, new Vector3f(12.5f, -7.25f, 30f), "copy_4tpo"), "three_copy");
        Structure half = open(movedCopy(NetworkFixture.outp(), 200, 120f, new Vector3f(25f, -40f, 15f), "half3_4tpo"), "three_half");
        check("c three", model, copy, half);
    }
}
