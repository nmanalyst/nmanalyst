package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.asymmetric.search.LiningResidues;
import cz.caver.nma.CorrelationsExport;
import cz.caver.nma.NMAController;
import cz.caver.nma.batch.AllAtomGateEstimator;
import cz.caver.nma.computation.CancellationToken;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.apache.commons.math3.linear.RealMatrix;

/**
 * The safety net's values of one structure, through the code the application runs: hashes of the bits where only bits
 * can tell (each byte laid out as the reference files lay it out, so the two can be compared), and small
 * slices of text a reader can check. Its main writes them into {@code NMA/test/unit/data/reference_net.properties}; it
 * is run deliberately, on each JDK, when a change is meant to move them.
 */
final class ReferenceNetData {

    /** The items that depend on the CPU's arithmetic until Route A: keyed by architecture. */
    static final Set<String> BY_ARCHITECTURE = new HashSet<>(Arrays.asList("force_constants", "hessian", "eigenvalues", "modes", "modes_abs",
            "fluct_7_33", "fluct_7_106", "corr_sorted", "frames_mode11", "frames_comb", "gate_rows"));
    private static final int[] COMB = {11, 33, 36, 61, 63, 69};
    private static final float[] COMB_SIGNS = {1, 1, 1, -1, 1, 1};

    private ReferenceNetData() {
    }

    interface Bytes {

        void write(DataOutputStream out) throws Exception;
    }

    static String sha(Bytes content) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(1 << 22);
        try (DataOutputStream out = new DataOutputStream(buffer)) {
            content.write(out);
        }
        byte[] d = digest.digest(buffer.toByteArray());
        StringBuilder sb = new StringBuilder();
        for (byte b : d) {
            sb.append(String.format(Locale.ROOT, "%02x", b));
        }
        return sb.toString();
    }

    static String sha(double[][] m) throws Exception {
        return sha(out -> {
            for (double[] row : m) {
                for (double v : row) {
                    out.writeDouble(v);
                }
            }
        });
    }

    static String sha(float[][] m) throws Exception {
        return sha(out -> {
            for (float[] row : m) {
                for (float v : row) {
                    out.writeFloat(v);
                }
            }
        });
    }

    static List<Vector3f> nanometres(Structure s, List<Atom> nodes) {
        List<Vector3f> vec = new ArrayList<>();
        for (Atom a : nodes) {
            Vector3f v = new Vector3f(a.getPosition(NetworkFixture.nma.getActiveInitialStructureSnapshotIdByStruct(s)));
            v.scale(1.0f / 10.0f);
            vec.add(v);
        }
        return vec;
    }

    static float[][] modesOf(NMAResult result) {
        List<NMA> modes = new ArrayList<>(result.getNMAs().getNMAList());
        int atoms = modes.get(0).getModeArrayList().size();
        float[][] v = new float[modes.size()][atoms * 3];
        for (int m = 0; m < modes.size(); m++) {
            List<Vector3f> list = modes.get(m).getModeArrayList();
            for (int a = 0; a < atoms; a++) {
                v[m][a * 3] = list.get(a).x;
                v[m][a * 3 + 1] = list.get(a).y;
                v[m][a * 3 + 2] = list.get(a).z;
            }
        }
        return v;
    }

    private static String f6(double v) {
        return String.format(Locale.ROOT, "%.6f", v);
    }

    private static String join(List<String> l) {
        return String.join(",", l);
    }

    @SuppressWarnings("unchecked")
    private static Map<Residue, Double> normalised(Structure s, NMAResult result, int from, int to) throws Exception {
        Set<NMA> set = new HashSet<>();
        Set<Integer> keySet = new HashSet<>();
        for (NMA m : result.getNMAs().getNMAList()) {
            int number = m.getNumber() + 1;
            if (number >= from && number <= to) {
                set.add(m);
                keySet.add(m.getNumber());
            }
        }
        Method get = NMAController.class.getDeclaredMethod("getNormalizedFluctuations", Structure.class, Set.class, Map.class, Set.class);
        get.setAccessible(true);
        return (Map<Residue, Double>) get.invoke(NetworkFixture.nma, s, set, NetworkFixture.nma.getFluctMapRawByMode(s), keySet);
    }

    /** Every value of the structure. Its chains are the ones chosen. */
    static Map<String, String> compute(Structure s, boolean outpItems) throws Exception {
        NMAController nma = NetworkFixture.nma;
        Map<String, String> v = new LinkedHashMap<>();
        List<Atom> nodes = NetworkFixture.nodes(s);
        List<String> chains = NetworkFixture.chosenChains(s);
        v.put("nodes_count", "" + nodes.size());
        v.put("nodes_list", NetworkFixture.sha256(nodes.stream().map(a -> a.getChain().getIdentifier() + ":" + a.getResidue().getSequenceNumber() + a.getResidue().getIdentifier() + "/" + a.getId()).collect(Collectors.joining("\n"))));
        Map<Residue, Double> masses = nma.getMassesDataByStruct(s);
        v.put("masses", NetworkFixture.sha256(nodes.stream().map(a -> Long.toHexString(Double.doubleToLongBits(masses.get(a.getResidue())))).collect(Collectors.joining(","))));
        List<Vector3f> vec = nanometres(s, nodes);
        double[][] diss = nma.cdist(vec);
        double[][] ks = nma.konradForceCons(diss);
        v.put("distances", sha(diss));
        v.put("force_constants", sha(ks));
        RealMatrix h = nma.buildH(s, nodes, vec, ks, diss);
        v.put("hessian", sha(h.getData()));

        NMAResult result = NetworkFixture.modes(s);
        List<Double> eigen = result.getNMAs().getEigenvalues();
        double[] e = new double[eigen.size()];
        for (int i = 0; i < e.length; i++) {
            e[i] = eigen.get(i);
        }
        v.put("eigenvalues", sha(new double[][]{e}));
        v.put("eigenvalues_first20", join(Arrays.stream(e).limit(20).mapToObj(ReferenceNetData::f6).collect(Collectors.toList())));
        float[][] modes = modesOf(result);
        v.put("modes", sha(modes));
        float[][] abs = new float[modes.length][];
        for (int m = 0; m < modes.length; m++) {
            abs[m] = modes[m].clone();
            for (int i = 0; i < abs[m].length; i++) {
                abs[m][i] = Math.abs(abs[m][i]);
            }
        }
        v.put("modes_abs", sha(abs));
        List<String> slice = new ArrayList<>();
        for (int m : new int[]{6, 7, 8, 20}) {
            for (int i : new int[]{0, 1, 2, 30, 31}) {
                slice.add(f6(abs[m][i]));
            }
        }
        v.put("modes_abs_slice", join(slice));

        nma.computeFluctuationsSequentially(s, result);
        for (int[] range : new int[][]{{7, 33}, {7, 106}}) {
            Map<Residue, Double> n = normalised(s, result, range[0], range[1]);
            List<Residue> sorted = new ArrayList<>(n.keySet());
            Collections.sort(sorted);
            String name = "fluct_" + range[0] + "_" + range[1];
            // 8 decimals, not bits: the sums follow hash sets of modes and residues, so their last bits depend on the session's history
            v.put(name, NetworkFixture.sha256(sorted.stream().map(r -> NetworkFixture.id(r) + " " + String.format(Locale.ROOT, "%.8f", n.get(r))).collect(Collectors.joining("\n"))));
            List<String> part = new ArrayList<>();
            for (int i = 0; i < sorted.size(); i += Math.max(1, sorted.size() / 8)) {
                part.add(f6(n.get(sorted.get(i))));
            }
            v.put(name + "_slice", join(part));
        }

        CorrelationDataset dataset = NetworkFixture.correlations(result, chains);
        nma.processComputationResult(dataset, s, chains);
        File file = new File(RoundTrip.folder("referencenet"), s.getName() + "_corr.dat");
        CorrelationsExport.saveCorrelationData(s, file.getPath(), dataset, nma);
        List<String> lines = Files.readAllLines(file.toPath()).stream().filter(l -> !l.startsWith("#")).sorted().collect(Collectors.toList());
        v.put("corr_sorted", NetworkFixture.sha256(String.join("\n", lines)));
        v.put("corr_count", "" + lines.size());
        List<String> part = new ArrayList<>();
        for (int i = 7; i < lines.size(); i += Math.max(1, lines.size() / 12)) {
            String[] t = lines.get(i).split(" ");
            part.add(t[0] + ":" + t[1] + ":" + String.format(Locale.ROOT, "%.5f", Double.parseDouble(t[2])));
        }
        v.put("corr_slice", join(part));

        float pos = nma.getCorrelationThresholdPos(s);
        float neg = nma.getCorrelationThresholdNeg(s);
        v.put("stick_thresholds", f6(pos) + "," + f6(neg));
        int count = 0;
        List<Residue> residues = NetworkFixture.nodeResidues(s);
        List<String> pairs = new ArrayList<>();
        for (int i = 0; i < residues.size(); i++) {
            for (int j = i + 1; j < residues.size(); j++) {
                Residue r1 = residues.get(i);
                Residue r2 = residues.get(j);
                float c = (float) nma.getCorrelation(s, r1, r2);
                if (com.caversoft.core.vecmath.VecmathUtils.distance(r1.getAlphaCarbon().getPosition(0), r2.getAlphaCarbon().getPosition(0)) > 8
                        && ((c > pos && c <= 1.0) || (c < neg && c >= -1.0))) {
                    if (count++ % 400 == 0) {
                        pairs.add(r1.getChain().getIdentifier() + r1.getSequenceNumber() + "-" + r2.getChain().getIdentifier() + r2.getSequenceNumber());
                    }
                }
            }
        }
        v.put("sticks_count", "" + count);
        v.put("sticks_some", join(pairs));

        if (outpItems) {
            s.getCAlphaAtoms();
            Tunnel tunnel = caseStudyTunnel(s);
            List<Chain> chainObjects = s.getChains().stream().filter(c -> chains.contains(c.getIdentifier())).collect(Collectors.toList());
            nma.getInitialPositionMapByStruct(s, 0);
            ModeTrajectory traj = new ModeTrajectory.Builder(s, tunnel).chains(chainObjects).amplitude(5f).build();
            List<Atom> ca = nma.getStructureCAlphaAtomsByChain(s, chainObjects, nma.getStructureAllAtoms(s));
            Map<Integer, Double> coeffs = AllAtomGateEstimator.coefficientsByFrameIndex(25.0, 8);
            v.put("frames_mode11", sha(frames(traj, ca, result, new int[]{11}, new float[]{1f}, coeffs)));
            v.put("frames_comb", sha(frames(traj, ca, result, COMB, COMB_SIGNS, coeffs)));
            v.put("gate_rows", gateRow(s, tunnel, traj, ca, result, coeffs, COMB_SIGNS) + "," + gateRow(s, tunnel, traj, ca, result, coeffs, new float[]{1, -1, 1, -1, 1, 1}));
            ranked(s, tunnel, traj, result, chains, v);
        }
        return v;
    }

    static Tunnel caseStudyTunnel(Structure s) throws Exception {
        File profiles = new File(NetworkFixture.suite(), "NMA/test/txte_case_study/data/frozen/out_20260815230618_outp/analysis/tunnel_profiles.csv");
        Method readProfile = cz.caver.nma.batch.AllAtomGateEstimatorOracleTest.class.getDeclaredMethod("readProfile", File.class, int.class);
        readProfile.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<Vector4f> spheres = (List<Vector4f>) readProfile.invoke(null, profiles, 25);
        return NetworkFixture.tunnel(s, "tun_cl_025_1", spheres);
    }

    private static Map<Atom, Vector3f> rebuilt(ModeTrajectory traj, List<Atom> ca, NMAResult result, int[] numbers, float[] signs, double coeff) throws Exception {
        List<NMA> ordered = new ArrayList<>();
        List<Float> c = new ArrayList<>();
        for (int k = 0; k < numbers.length; k++) {
            ordered.add(NetworkFixture.mode(result, numbers[k]));
            c.add((float) (coeff * signs[k]));
        }
        return traj.rebuildSCKabsch(traj.computeSnapshot(ca, ordered, c), ca, ModeTrajectory.getTrajectoryNeighborSpan());
    }

    private static float[][] frames(ModeTrajectory traj, List<Atom> ca, NMAResult result, int[] numbers, float[] signs, Map<Integer, Double> coeffs) throws Exception {
        List<float[]> rows = new ArrayList<>();
        for (Map.Entry<Integer, Double> c : coeffs.entrySet()) {
            Map<Atom, Vector3f> map = rebuilt(traj, ca, result, numbers, signs, c.getValue());
            List<Map.Entry<Atom, Vector3f>> sorted = map.entrySet().stream().sorted(Comparator.comparing(Map.Entry::getKey)).collect(Collectors.toList());
            float[] row = new float[sorted.size() * 3];
            for (int i = 0; i < sorted.size(); i++) {
                Vector3f p = sorted.get(i).getValue();
                row[i * 3] = p.x;
                row[i * 3 + 1] = p.y;
                row[i * 3 + 2] = p.z;
            }
            rows.add(row);
        }
        return rows.toArray(new float[0][]);
    }

    private static String gateRow(Structure s, Tunnel tunnel, ModeTrajectory traj, List<Atom> ca, NMAResult result, Map<Integer, Double> coeffs, float[] signs) throws Exception {
        NMAController nma = NetworkFixture.nma;
        Map<Atom, Vector3f> reference = AllAtomGateEstimator.buildAllAtomReference(s, 0, nma);
        ArrayList<Vector4f> atRest = nma.compSphereVecLocal(tunnel, reference, reference, true, false);
        int gate = 0;
        double base = atRest.get(0).getW();
        for (int i = 1; i < atRest.size(); i++) {
            if (atRest.get(i).getW() < base) {
                base = atRest.get(i).getW();
                gate = i;
            }
        }
        Set<Residue> lining = new LiningResidues().getResidues(s, tunnel, 0);
        Map<Integer, Map<Atom, Vector3f>> byIndex = new LinkedHashMap<>();
        for (Map.Entry<Integer, Double> c : coeffs.entrySet()) {
            byIndex.put(c.getKey(), rebuilt(traj, ca, result, COMB, signs, c.getValue()));
        }
        AllAtomGateEstimator.Result r = AllAtomGateEstimator.estimate(nma, tunnel, reference, byIndex, coeffs, gate, base, lining, null);
        return r.peakCoeff + ":" + (r.gateRadius == null ? "null" : Long.toHexString(Double.doubleToLongBits(r.gateRadius))) + ":" + r.constraintAtom;
    }

    /** The Suggest ranking, all modes, amplitude 5, the top 20 as the application would list them. */
    static void ranked(Structure s, Tunnel tunnel, ModeTrajectory traj, NMAResult result, List<String> chains, Map<String, String> v) throws Exception {
        NMAController nma = NetworkFixture.nma;
        Map<Atom, Vector3f> wall = new HashMap<>();
        for (Residue res : new LiningResidues().getResidues(s, tunnel, 0)) {
            if (res.isAminoAcid() && !res.isSolvent()) {
                for (Atom at : res.getAtoms()) {
                    if (nma.getAtomIsAlternateLocationMatching(at)) {
                        wall.put(at, at.getPosition(0));
                    }
                }
            }
        }
        List<Atom> wallList = new ArrayList<>(wall.keySet());
        List<Atom> caWall = nma.getStructureCAlphaAtomsByChainString(chains, wallList);
        Method build = NMAController.class.getDeclaredMethod("buildSphereAtomMapWithSpatialGrid", List.class, List.class, int.class, CancellationToken.class);
        build.setAccessible(true);
        List<Vector4f> spheres = tunnel.getTunnelSnapshotById(0).getSpheres();
        @SuppressWarnings("unchecked")
        Map<Vector4f, ArrayList<Atom>> grid = (Map<Vector4f, ArrayList<Atom>>) build.invoke(nma, wallList, spheres, 0, null);
        Field held = NMAController.class.getDeclaredField("sphereAtomMap");
        held.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Vector4f, List<Atom>> sphereAtomMap = (Map<Vector4f, List<Atom>>) held.get(nma);
        sphereAtomMap.clear();
        sphereAtomMap.putAll(grid);
        List<NMA> nonTrivial = result.getNMAs().getNMAList().stream().skip(6).collect(Collectors.toList());
        for (NMA m : nonTrivial) {
            if (Boolean.FALSE.equals(m.getIsVibrational()) || !m.isModeVibrationalMapCompForChain()) {
                m.rawModeToVibrational();
            }
        }
        LinkedHashMap<NMA, Double> ranking = nma.computeSuggestOverlapTunnel(nonTrivial, caWall, new ArrayList<>(Collections.singletonList(5f)), traj, tunnel, null);
        List<Map.Entry<NMA, Double>> entries = new ArrayList<>(ranking.entrySet());
        Collections.reverse(entries);
        List<String> top = new ArrayList<>();
        for (Map.Entry<NMA, Double> e : entries.subList(0, 20)) {
            top.add((e.getKey().getNumber() + 1) + ":" + f6(Math.abs(e.getValue())));
        }
        v.put("ranking_top20", join(top));
    }

    static File dataFile() {
        return new File(NetworkFixture.suite(), "NMA/test/unit/data/reference_net.properties");
    }

    static String architecture() {
        String arch = System.getProperty("os.arch");
        return "amd64".equals(arch) ? "x86_64" : arch;
    }

    /**
     * Writes this JVM's values, one ".any" key per item (after Route A every architecture computes the same bits), the
     * item's per-architecture and plain keys dropped; other items' keys kept. Argument: the output file (default the
     * data file).
     */
    public static void main(String[] args) throws Exception {
        Class.forName(cz.caver.nma.SuiteBootstrapTest.class.getName());
        NetworkFixture.install();
        File out = args.length > 0 ? new File(args[0]) : dataFile();
        String arch = architecture();
        Map<String, String> all = new TreeMap<>();
        if (out.isFile()) {
            Properties old = new Properties();
            try (FileInputStream in = new FileInputStream(out)) {
                old.load(in);
            }
            for (String k : old.stringPropertyNames()) {
                all.put(k, old.getProperty(k));
            }
        }
        Object[][] structures = {{"outp", NetworkFixture.outp(), true}, {"1Z8O", NetworkFixture.z8o(), false}, {"1cqw", NetworkFixture.cqw(), false}, {"1t3r", NetworkFixture.t3r(), false}};
        for (Object[] st : structures) {
            Structure s = NetworkFixture.open((File) st[1], (String) st[0]);
            for (Map.Entry<String, String> e : compute(s, (Boolean) st[2]).entrySet()) {
                String key = st[0] + "." + e.getKey();
                all.keySet().removeIf(k -> k.equals(key) || k.equals(key + ".any") || k.equals(key + "." + arch)
                        || k.equals(key + ".x86_64") || k.equals(key + ".aarch64"));
                all.put(key + ".any", e.getValue());
            }
            NetworkFixture.close(s);
        }
        try (java.io.PrintWriter w = new java.io.PrintWriter(out, "UTF-8")) {
            w.println("# The safety net's values, written by ReferenceNetData on each JDK: hashes per architecture until Route A, slices for a reader.");
            for (Map.Entry<String, String> e : all.entrySet()) {
                w.println(e.getKey() + "=" + e.getValue());
            }
        }
        System.exit(0);
    }
}
