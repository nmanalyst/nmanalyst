package cz.caver.nma.lining;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.FastAtomPositions;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import cz.caver.asymmetric.search.LiningResidues;
import cz.caver.asymmetric.search.RingPixelMap;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.CRC32;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Assume;
import org.openide.util.Lookup;

/**
 * What the pixel-grid tests share: the case study's structures and tunnel from the frozen data, the sweep of disc
 * queries, and the answers recorded from Java HEALPix before it was removed (NMA/test/unit/data/pixel_grid).
 * <p>
 * The structures are the reference 4TPO structure the case study's tunnel was computed on and, from the batch corpus,
 * the last frame (the largest displacement) of each of its 32 combinations. The tunnel is CAVER cluster 25 of the run
 * out_20260815230618_outp, 56 spheres, the tunnel of the paper's gate scan. Without the frozen data the tests are
 * skipped (they fail instead under nma.batch.required).
 *
 * @author Pierre Bedoucha
 */
final class PixelGridFixture {

    static final File HOME = new File(System.getProperty("user.home"));
    static final File REFERENCE_PDB = new File(HOME, "nmanalyst/output(1)_4tpo-2-2.pdb");
    static final File PROFILES = new File(HOME, "nmanalyst/caver3/out_20260815230618_outp/analysis/tunnel_profiles.csv");
    static final File BATCH = new File(HOME, "nmanalyst/4tpo_sing-scan_batch");
    static final int CLUSTER = 25;
    static final String LAST_FRAME = "outp_0017.pdb";

    /** The cone filter's radius, 60 degrees. */
    static final double CONE = 60 * Math.PI / 180;
    /**
     * The sweep's radii: the cone's, and radii spread over the per-atom radii met on the case study's structures
     * (0.028 to 1.507 rad, measured 5 November 2026).
     */
    static final double[] SWEEP_RADII = {CONE, 0.03, 0.08, 0.15, 0.3, 0.5, 0.75, 1.0, 1.25, 1.5};
    static final int SWEEP_DIRECTIONS = 10_000;
    /** How far from the disc's edge the edge queries put a pixel centre, inside and outside. */
    static final double EDGE = 5e-10;

    static final String SWEEP_FILE = "disc_sweep.bin";
    static final String LINING_FILE = "lining_residues.tsv";
    static final String SWEEP_DIFFERENCES_FILE = "disc_sweep_differences.txt";
    static final int SWEEP_MAGIC = 0x50475331;

    /**
     * The ids of the structures read here: a structure's id is its identity (Structure.equals), and the surface
     * controller keeps a structure's surface by it, so each structure gets its own, apart from other tests' ids.
     */
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1_100_000);

    private PixelGridFixture() {
    }

    /** Skips without the frozen data, or fails under nma.batch.required. */
    static void requireFrozenData() {
        boolean present = REFERENCE_PDB.isFile() && PROFILES.isFile() && BATCH.isDirectory();
        String message = "the frozen structure, tunnel profiles or batch corpus is missing under " + HOME;
        if (Boolean.getBoolean("nma.batch.required")) {
            assertTrue(message, present);
        } else {
            Assume.assumeTrue(message, present);
        }
    }

    /** The folder of the recorded answers in the source tree. */
    static File dataFolder() {
        for (File dir = new File(System.getProperty("user.dir")).getAbsoluteFile(); dir != null; dir = dir.getParentFile()) {
            if (new File(dir, "NMA/test/unit/data").isDirectory()) {
                return new File(dir, "NMA/test/unit/data/pixel_grid");
            }
        }
        throw new AssertionError("no NMA/test/unit/data at or above " + System.getProperty("user.dir"));
    }

    /** The structures by name: the reference, then the last frame of each combination, in name order. */
    static Map<String, File> structureFiles() {
        Map<String, File> files = new LinkedHashMap<>();
        files.put("reference", REFERENCE_PDB);
        File[] combinations = BATCH.listFiles(f -> f.isDirectory() && f.getName().startsWith("comb_"));
        assertNotNull(combinations);
        Arrays.sort(combinations);
        for (File c : combinations) {
            File frame = new File(c, LAST_FRAME);
            if (frame.isFile()) {
                files.put(c.getName() + "/" + LAST_FRAME, frame);
            }
        }
        return files;
    }

    /** A structure read from a PDB file: every non-solvent ATOM and HETATM record (altloc blank or A), one frame. */
    static Structure structure(File pdb) throws IOException {
        Structure structure = new Structure();
        structure.setId(NEXT_ID.getAndIncrement());
        Map<String, Chain> chains = new HashMap<>();
        Map<String, Residue> residues = new HashMap<>();
        List<Atom> atoms = new ArrayList<>();
        List<Vector3f> positions = new ArrayList<>();
        for (String line : Files.readAllLines(pdb.toPath(), StandardCharsets.US_ASCII)) {
            if (!(line.startsWith("ATOM  ") || line.startsWith("HETATM")) || line.length() < 54) {
                continue;
            }
            String resName = line.substring(17, 20).trim().toUpperCase();
            if (SOLVENT.contains(resName)) {
                continue;
            }
            char altloc = line.charAt(16);
            if (altloc != ' ' && altloc != 'A') {
                continue;
            }
            String atomName = line.substring(12, 16).trim();
            String symbol = line.length() >= 78 ? line.substring(76, 78).trim().toUpperCase() : "";
            if (symbol.isEmpty()) {
                symbol = atomName.replaceAll("[^A-Za-z]", "").substring(0, 1).toUpperCase();
            }
            Byte z = Z_BY_SYMBOL.get(symbol);
            if (z == null) {
                continue;
            }
            String chainId = line.substring(21, 22);
            Chain chain = chains.get(chainId);
            if (chain == null) {
                chain = new Chain();
                chain.setIdentifier(chainId.trim().isEmpty() ? "A" : chainId);
                chain.setStructure(structure);
                structure.addChain(chain);
                chains.put(chainId, chain);
            }
            String key = chainId + line.substring(22, 27) + resName;
            Residue residue = residues.get(key);
            if (residue == null) {
                residue = new Residue();
                residue.setSequenceNumber(Integer.parseInt(line.substring(22, 26).trim()));
                residue.setIdentifier(resName);
                residue.setChain(chain);
                chain.addResidue(residue);
                structure.addResidue(residue);
                residues.put(key, residue);
            }
            Atom atom = new Atom();
            atom.setName(atomName);
            atom.setElement(z);
            if ("CA".equals(atomName) && line.startsWith("ATOM")) {
                atom.setAlphaCarbon(true);
            }
            residue.addAtom(atom);
            atoms.add(atom);
            positions.add(new Vector3f(Float.parseFloat(line.substring(30, 38).trim()),
                    Float.parseFloat(line.substring(38, 46).trim()), Float.parseFloat(line.substring(46, 54).trim())));
        }
        int maxId = 0;
        for (Atom a : atoms) {
            maxId = Math.max(maxId, a.getId());
        }
        Vector3f[] frame = new Vector3f[maxId + 1];
        for (int i = 0; i < atoms.size(); i++) {
            frame[atoms.get(i).getId()] = positions.get(i);
        }
        FastAtomPositions store = new FastAtomPositions();
        store.addSnapshot(new ArrayList<>(Arrays.asList(frame)));
        structure.setAtomPositions(store);
        structure.setLastFrame(0);
        structure.setAnimationStep(1);
        return structure;
    }

    /** The case study's tunnel: CAVER cluster 25's profile spheres, one snapshot. */
    static Tunnel tunnel() throws IOException {
        TunnelSnapshot ts = new TunnelSnapshot(1, 0);
        for (Vector4f s : spheres()) {
            ts.addSphere(s);
        }
        Tunnel tunnel = new Tunnel(1);
        tunnel.setName("tun_cl_025_1");
        tunnel.addTunnelSnapshot(ts);
        return tunnel;
    }

    /** CAVER's tunnel_profiles.csv: the X, Y, Z and R rows of the cluster. */
    static List<Vector4f> spheres() throws IOException {
        Map<String, double[]> rows = new HashMap<>();
        for (String line : Files.readAllLines(PROFILES.toPath(), StandardCharsets.UTF_8)) {
            String[] parts = line.split(",");
            if (parts.length < 14 || !parts[1].trim().equals(String.valueOf(CLUSTER))) {
                continue;
            }
            String axis = parts[12].trim();
            if (!axis.equals("X") && !axis.equals("Y") && !axis.equals("Z") && !axis.equals("R")) {
                continue;
            }
            List<Double> values = new ArrayList<>();
            for (int i = 13; i < parts.length; i++) {
                String v = parts[i].trim();
                if (!v.isEmpty() && !v.equals("-")) {
                    values.add(Double.parseDouble(v));
                }
            }
            double[] array = new double[values.size()];
            for (int i = 0; i < array.length; i++) {
                array[i] = values.get(i);
            }
            rows.put(axis, array);
        }
        double[] x = rows.get("X");
        double[] y = rows.get("Y");
        double[] z = rows.get("Z");
        double[] r = rows.get("R");
        assertNotNull("profile rows of cluster " + CLUSTER, x);
        List<Vector4f> out = new ArrayList<>();
        for (int i = 0; i < x.length; i++) {
            out.add(new Vector4f((float) x[i], (float) y[i], (float) z[i], (float) r[i]));
        }
        return out;
    }

    /**
     * The lining residues the search returns, as "chain:name number", sorted. The structure's surface, which the search
     * has the surface controller compute and keep, is then dropped as the structure's removal drops it, so it neither
     * stays in memory nor reaches another test.
     */
    static String liningResidues(Structure structure, Tunnel tunnel) {
        Set<String> names = new TreeSet<>();
        for (Residue r : new LiningResidues().getResidues(structure, tunnel, 0)) {
            names.add(r.getChain().getIdentifier() + ":" + r.getIdentifier() + " " + r.getSequenceNumber());
        }
        MacroGridController surfaces = Lookup.getDefault().lookup(MacroGridController.class);
        if (surfaces != null) {
            cz.caver.nma.OnScreen.run(() -> surfaces.structureRemoved(new StructureEvent(PixelGridFixture.class, structure)));
        }
        return String.join(",", names);
    }

    // ---------------------------------------------------------------- the sweep

    /** 10,000 directions spread evenly over the sphere (a Fibonacci lattice), as unit vectors. */
    static double[][] sweepDirections() {
        double golden = Math.PI * (3 - Math.sqrt(5));
        double[][] d = new double[SWEEP_DIRECTIONS][];
        for (int k = 0; k < SWEEP_DIRECTIONS; k++) {
            double z = 1 - (2.0 * k + 1) / SWEEP_DIRECTIONS;
            double r = Math.sqrt((1 - z) * (1 + z));
            double phi = k * golden;
            d[k] = new double[]{r * Math.cos(phi), r * Math.sin(phi), z};
        }
        return d;
    }

    /**
     * The sweep's queries in their fixed order, as {x, y, z, radius}: every direction at every radius, then for every
     * pixel two directions that put its centre EDGE inside and EDGE outside a disc of one of the radii.
     */
    static List<double[]> sweepQueries() {
        List<double[]> queries = new ArrayList<>();
        for (double[] d : sweepDirections()) {
            for (double radius : SWEEP_RADII) {
                queries.add(new double[]{d[0], d[1], d[2], radius});
            }
        }
        for (int p = 0; p < RingPixelMap.NPIX; p++) {
            double radius = SWEEP_RADII[p % SWEEP_RADII.length];
            double[] c = RingPixelMap.centre(p);
            double[] w = perpendicular(c);
            for (double angle : new double[]{radius - EDGE, radius + EDGE}) {
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                queries.add(new double[]{c[0] * cos + w[0] * sin, c[1] * cos + w[1] * sin, c[2] * cos + w[2] * sin,
                    radius});
            }
        }
        return queries;
    }

    /** A unit vector perpendicular to the unit vector c. */
    static double[] perpendicular(double[] c) {
        double[] e = Math.abs(c[2]) < 0.9 ? new double[]{0, 0, 1} : new double[]{1, 0, 0};
        double[] w = {c[1] * e[2] - c[2] * e[1], c[2] * e[0] - c[0] * e[2], c[0] * e[1] - c[1] * e[0]};
        double n = Math.sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2]);
        return new double[]{w[0] / n, w[1] / n, w[2] / n};
    }

    /** The angle in radians between two vectors. */
    static double angle(double[] a, double[] b) {
        double cx = a[1] * b[2] - a[2] * b[1];
        double cy = a[2] * b[0] - a[0] * b[2];
        double cz = a[0] * b[1] - a[1] * b[0];
        return Math.atan2(Math.sqrt(cx * cx + cy * cy + cz * cz), a[0] * b[0] + a[1] * b[1] + a[2] * b[2]);
    }

    /** A pixel set's record: its size and the CRC32 of its pixel numbers, ascending, as 4-byte integers. */
    static long[] record(int[] sortedPixels) {
        CRC32 crc = new CRC32();
        for (int p : sortedPixels) {
            crc.update(p >>> 24);
            crc.update(p >>> 16);
            crc.update(p >>> 8);
            crc.update(p);
        }
        return new long[]{sortedPixels.length, (int) crc.getValue()};
    }

    /** The recorded sweep: per query, its size and hash. */
    static long[][] readSweepRecord() throws IOException {
        try (DataInputStream in = new DataInputStream(new FileInputStream(new File(dataFolder(), SWEEP_FILE)))) {
            if (in.readInt() != SWEEP_MAGIC) {
                throw new IOException("not a sweep record");
            }
            int n = in.readInt();
            long[][] out = new long[n][];
            for (int i = 0; i < n; i++) {
                out[i] = new long[]{in.readShort() & 0xffff, in.readInt()};
            }
            return out;
        }
    }

    /** The sweep queries whose recorded library answer differs from RingPixelMap's, by index. */
    static Set<Integer> readSweepDifferences() throws IOException {
        Set<Integer> out = new TreeSet<>();
        for (String line : Files.readAllLines(new File(dataFolder(), SWEEP_DIFFERENCES_FILE).toPath(),
                StandardCharsets.UTF_8)) {
            if (!line.startsWith("#") && !line.isEmpty()) {
                out.add(Integer.parseInt(line.trim()));
            }
        }
        return out;
    }

    /** The recorded lining residues, by structure name. */
    static Map<String, String> readLiningRecord() throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        for (String line : Files.readAllLines(new File(dataFolder(), LINING_FILE).toPath(), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\t", -1);
            out.put(parts[0], parts[1]);
        }
        return out;
    }

    private static final Set<String> SOLVENT = new HashSet<>(Arrays.asList("HOH", "WAT", "DOD", "H2O", "SOL"));
    private static final Map<String, Byte> Z_BY_SYMBOL = new HashMap<>();

    static {
        String[] symbol = {"H", "C", "N", "O", "F", "NA", "MG", "P", "S", "CL", "K", "CA", "MN", "FE", "CO", "NI", "CU",
            "ZN", "SE", "BR", "I"};
        byte[] number = {1, 6, 7, 8, 9, 11, 12, 15, 16, 17, 19, 20, 25, 26, 27, 28, 29, 30, 34, 35, 53};
        for (int i = 0; i < symbol.length; i++) {
            Z_BY_SYMBOL.put(symbol[i], number[i]);
        }
    }
}
