package cz.caver.nma.batch;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The in-app all-atom estimator against the offline oracle, value for value.
 *
 * <p>THIS IS THE ACCEPTANCE GATE for the in-app port. The offline instrument
 * {@code NMA/test/validation/signscan_allatom.py} produced
 * {@code gate_scan_table.json} from the 32 exported conformer folders, and the
 * seven-run re-derivation and the published figures rest on those numbers. This
 * test runs {@link AllAtomGateEstimator} -- through the real, unmodified
 * {@code NMAController.compSphereVecLocal} -- on the SAME frames and requires it
 * to reproduce them.</p>
 *
 * <h2>IT READS PDBs, WHILE PRODUCTION READS MEMORY. THAT IS DELIBERATE.</h2>
 *
 * The batch estimates from {@code getCurrSnapMapBySnapId()}, which holds the
 * frames at full float precision. This test instead reads back the exported
 * {@code .pdb} files, because that is what the oracle read, and
 * {@code PDBStructureExporter} writes {@code %8.3f} -- three decimals, so
 * +/-0.0005 A per component. Comparing memory-derived values against
 * PDB-derived ones would fold that quantisation into every difference and make
 * the tolerance meaningless.
 *
 * <p>So the two input sources are different BY DESIGN and must not be
 * conflated: this test isolates the ARITHMETIC ROUTE (Java through
 * compSphereVecLocal versus Python through refit) by holding the coordinates
 * identical. It does not, and cannot, prove anything about the memory path's
 * numbers -- those are better by construction, being unrounded.</p>
 *
 * <h2>WHY THE TOLERANCE IS NOT ZERO</h2>
 *
 * Even on identical coordinates the two cannot agree bit-for-bit.
 * {@code compSphereVecLocal} reconstructs the winning radius geometrically --
 * normalise a vector, step out by the van der Waals radius, take the length --
 * in {@code float}, while the Python subtracts {@code dist - vdw} once in
 * double. Same quantity, different route. {@code QUANTIZATION_FLOOR} (0.0015 A)
 * is the project's existing floor for exactly this class of difference and is
 * what is required here.
 *
 * <p>The whole fixture is skipped, not failed, when the 4TPO data is not on this
 * machine, so a fresh checkout still runs the suite. That skip is ANNOUNCED --
 * see {@link #requireBatchFixture} for why a silent one is worse here than
 * anywhere else in the suite -- and {@code -Dnma.batch.required=true} turns it
 * into a failure for a release gate. The announcement is asserted by
 * {@link AllAtomGateEstimatorOracleGateTest}, which has no gate of its own and so
 * still runs on the machines this class skips on.</p>
 *
 * @author pierreb
 */
public class AllAtomGateEstimatorOracleTest {

    /** The project's coordinate-quantisation floor, {@code rederive.QUANTIZATION_FLOOR}. */
    private static final double QUANTIZATION_FLOOR = 0.0015;

    private static final File BATCH_ROOT
            = new File(System.getProperty("user.home"), "nmanalyst/4tpo_sing-scan_batch");
    private static final File ORACLE = new File(BATCH_ROOT, "gate_scan_table.json");
    private static final File REFERENCE_PDB
            = new File(System.getProperty("user.home"), "nmanalyst/output(1)_4tpo-2-2.pdb");
    private static final File PROFILES = new File(System.getProperty("user.home"),
            "nmanalyst/caver3/out_20260815230618_outp/analysis/tunnel_profiles.csv");

    /** The CAVER cluster the tunnel comes from, and the sweep the batch ran at. */
    private static final int CLUSTER = 25;
    private static final double AMPLITUDE = 25.0;
    private static final int TRAJ_RANGE_NEG_POS = 8;      // 9 forward frames

    /**
     * The tunnel's lining residues, by sequence number, as the application
     * computed them for this run. From the batch log's
     * {@code [JUMP_DIAG9_SELECTION] ... lining=[...]} line, 38 residues.
     *
     * <p>Used only for the direction-rule test, which needs a strict subset of
     * the all-atom pool. Hardcoded rather than recomputed because
     * {@code LiningResidues} is a visibility search over a real structure and
     * this fixture has no such structure -- and because the point of the test is
     * the superset RELATION, which any subset demonstrates.</p>
     */
    private static final int[] LINING_RESIDUES = {
        60, 63, 64, 67, 68, 69, 71, 79, 82, 87, 88, 89, 172, 173, 174, 175, 176,
        177, 181, 184, 189, 241, 242, 244, 245, 248, 250, 293, 295, 297, 349,
        350, 357, 358, 359, 363, 394, 395};

    private static NMAController controller;
    private static Structure structure;
    private static Chain chain;
    private static Tunnel tunnel;
    private static int gateIndex;
    private static double refBaseR;

    /** label ("PHE68:CD1", chainless) to the Atom object built for it. */
    private static Map<String, Atom> atomsByLabel;
    private static Map<Atom, Vector3f> referenceAllAtom;
    private static Set<Residue> liningResidues;
    private static Map<String, OracleRow> oracle;

    /**
     * Opt-in strictness: with {@code -Dnma.batch.required=true} absent batch data
     * FAILS instead of skipping. Both gates below answer to it, so a strict run
     * cannot keep one silent skip.
     *
     * <p>Why opt-in rather than the default, exactly as for
     * {@code nma.candidate.required}: {@code MODULE=NMA bash build-nma.sh test} is
     * the routine compile-and-test command, run many times a day on machines that
     * legitimately have no 32-folder conformer corpus. A permanently red suite is
     * one nobody reads. So the default run is green but LOUD, and this flag is what
     * a release gate sets to make the absence fatal.</p>
     *
     * <p>Since round BZ apply 105 build-nma.sh, the only runner of these tests, always sets it: a slow tier
     * must never pass without its data. The default here stays a skip for AllAtomGateEstimatorOracleGateTest.</p>
     */
    private static final String BATCH_REQUIRED_PROPERTY = "nma.batch.required";

    // ---------------------------------------------------------- data gates

    /** The three inputs {@link #buildFixture} reads, in the order the banner lists them. */
    static List<File> requiredFixtureFiles() {
        return Arrays.asList(ORACLE, REFERENCE_PDB, PROFILES);
    }

    /** Which of {@link #requiredFixtureFiles()} are not on this machine. */
    static List<File> missingFixtureFiles() {
        List<File> missing = new ArrayList<>();
        for (File f : requiredFixtureFiles()) {
            if (!f.isFile()) {
                missing.add(f);
            }
        }
        return missing;
    }

    /**
     * How many {@code @Test} methods this class declares, counted by reflection so
     * the banner's figure cannot drift when a test is added. A stale figure would be
     * worse than none: it makes the shortfall in the executed count look explained
     * when it is not.
     */
    private static int declaredTestCount() {
        int n = 0;
        for (Method m : AllAtomGateEstimatorOracleTest.class.getDeclaredMethods()) {
            if (m.getAnnotation(Test.class) != null) {
                n++;
            }
        }
        return n;
    }

    /**
     * The single decision point for "the 4TPO batch data is not here". Takes the
     * already-computed missing list so the decision can be exercised by
     * {@link AllAtomGateEstimatorOracleGateTest} without the real data having to be
     * moved out of the way; the same shape as
     * {@code NMAChartGoldenRegressionTest.requireGolden}.
     *
     * <p>SKIPS by default, and rightly: unlike the golden {@code .dat}, the batch
     * corpus is NOT committed, so its absence is the environmental condition an
     * {@code Assume} exists for rather than a repository defect.</p>
     *
     * <p>WHY IT MUST STILL ANNOUNCE ITSELF, and why this gate is the worst one in
     * the suite to leave silent. It runs in {@code @BeforeClass}, so JUnit4 skips
     * the CLASS: no test method begins, the skipped tests are NOT counted inside
     * {@code OK (N tests)}, and nothing at all is printed -- no banner, no skip
     * notice, not even an ignored count. A method-level {@code Assume} at least
     * starts its test and keeps the count steady. Here the only visible trace is
     * that the executed total is lower than the declared {@code @Test} total, which
     * a reader sees only if they reconcile the two by hand. Reconciled, it is an
     * unexplained shortfall; unreconciled, it is a green suite that compared the
     * estimator against nothing. This banner is what closes both readings.</p>
     */
    static void requireBatchFixture(List<File> missing) {
        if (missing.isEmpty()) {
            return;
        }
        StringBuilder banner = new StringBuilder("\n")
                .append("################################################################################\n")
                .append("#  4TPO BATCH ORACLE DATA IS NOT ON THIS MACHINE                               #\n")
                .append("#                                                                              #\n")
                .append("#  The in-app all-atom estimator was NOT compared against the offline oracle.  #\n")
                .append(String.format("#  %-76s#%n",
                        "All " + declaredTestCount() + " @Test methods in this class DID NOT START."))
                .append("#                                                                              #\n")
                .append("#  This gate is in @BeforeClass, so JUnit skips the CLASS: the tests never     #\n")
                .append("#  begin, they are NOT counted inside 'OK (N tests)', and nothing is printed.  #\n")
                .append("#  The only trace is that the executed total is lower than the declared        #\n")
                .append("#  @Test total -- which is visible only to a reader who reconciles the two.    #\n")
                .append("#                                                                              #\n")
                .append("#  build-nma.sh always sets -Dnma.batch.required=true, so this FAILS:          #\n")
                .append("#  a slow tier never passes without its data (round BZ apply 105).             #\n")
                .append("################################################################################\n")
                .append("  missing:\n");
        for (File f : missing) {
            banner.append("    ").append(f.getAbsolutePath()).append('\n');
        }
        banner.append("  batch root: ").append(BATCH_ROOT.getAbsolutePath()).append('\n');
        System.err.println(banner.toString());

        failOrSkip("4TPO batch data not present on this machine: " + missing.size()
                + " of " + requiredFixtureFiles().size() + " required inputs are absent, so all "
                + declaredTestCount() + " tests in this class did not run");
    }

    /**
     * The second gate, on the one combination folder {@link
     * #allAtomNeverExceedsTheLiningPool} reads. Method-level, so the test DOES start
     * and JUnit counts it inside {@code OK (N tests)} either way -- which makes this
     * skip quieter still than the one above, since not even the executed count
     * moves. Hence the same banner, and the same strictness flag.
     */
    static void requireCombinationFolder(File folder) {
        if (folder.isDirectory()) {
            return;
        }
        String banner
                = "\n"
                + "################################################################################\n"
                + "#  4TPO COMBINATION FOLDER IS NOT ON THIS MACHINE                              #\n"
                + "#                                                                              #\n"
                + "#  The all-atom <= lining direction rule was NOT checked on any frame.         #\n"
                + "#                                                                              #\n"
                + "#  This is a method-level skip, so the test STARTS and JUnit still counts it   #\n"
                + "#  inside 'OK (N tests)'. The executed total does not move, and without this   #\n"
                + "#  banner nothing whatsoever would mark the absence.                           #\n"
                + "#                                                                              #\n"
                + "#  a slow tier never passes without its data (round BZ apply 105).             #\n"
                + "################################################################################\n"
                + "  looked for: " + folder.getAbsolutePath() + "\n";
        System.err.println(banner);

        failOrSkip("combination folder not present on this machine: "
                + folder.getAbsolutePath() + ", so the direction rule was not checked");
    }

    /**
     * The shared tail of both gates: fail when {@link #BATCH_REQUIRED_PROPERTY} is
     * set, otherwise skip. Never returns.
     */
    private static void failOrSkip(String reason) {
        if (Boolean.parseBoolean(System.getProperty(BATCH_REQUIRED_PROPERTY))) {
            throw new AssertionError("-D" + BATCH_REQUIRED_PROPERTY + " is set, but the 4TPO batch"
                    + " data is not on this machine, so the oracle comparison could not run."
                    + "\n  " + reason
                    + "\nSupply the batch corpus, or drop the requirement to go back to skipping.");
        }
        Assume.assumeTrue(reason + " (set -D" + BATCH_REQUIRED_PROPERTY
                + "=true to make this fatal)", false);
    }

    // ------------------------------------------------------------- fixture

    @BeforeClass
    public static void buildFixture() throws IOException {
        requireBatchFixture(missingFixtureFiles());

        // Same reasoning as SphereRadiusClearanceTest: real controllers, no
        // module system, CAVER_HOME_DIR redirected so no log lands in the real one.
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-gatescan-oracle").toString());
        controller = new NMAController();

        structure = new Structure();
        chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);

        atomsByLabel = new LinkedHashMap<>();
        referenceAllAtom = new LinkedHashMap<>();
        readPdbInto(REFERENCE_PDB, true, referenceAllAtom);

        // 3173 atoms over 407 residues, measured. If this fixture ever drifts the
        // comparison below is against a different pool and would be meaningless.
        assertEquals("all-atom reference pool", 3173, referenceAllAtom.size());

        List<Vector4f> spheres = readProfile(PROFILES, CLUSTER);
        assertEquals("CAVER profile sphere count", 56, spheres.size());
        TunnelSnapshot ts = new TunnelSnapshot(1, 0);
        for (Vector4f s : spheres) {
            ts.addSphere(s);
        }
        tunnel = new Tunnel(1);
        tunnel.setName("tun_cl_025_1");
        tunnel.addTunnelSnapshot(ts);

        // The gate, the application's own way: argmin of the estimator at zero
        // displacement. Passing the reference map as BOTH arguments makes every
        // displacement exactly zero, which is what buildTrajFrameGate does.
        ArrayList<Vector4f> atRest = controller.compSphereVecLocal(
                tunnel, referenceAllAtom, referenceAllAtom, true, false);
        gateIndex = 0;
        refBaseR = atRest.get(0).getW();
        for (int i = 1; i < atRest.size(); i++) {
            if (atRest.get(i).getW() < refBaseR) {
                refBaseR = atRest.get(i).getW();
                gateIndex = i;
            }
        }

        liningResidues = new HashSet<>();
        Set<Integer> liningNumbers = new HashSet<>();
        for (int n : LINING_RESIDUES) {
            liningNumbers.add(n);
        }
        for (Residue r : structure.getResidues()) {
            if (liningNumbers.contains(r.getSequenceNumber())) {
                liningResidues.add(r);
            }
        }

        oracle = readOracle(ORACLE);
        assertEquals("oracle rows", 32, oracle.size());
    }

    // --------------------------------------------------------------- tests

    /** The application must find the same gate sphere the oracle measured at. */
    @Test
    public void theGateAgreesWithTheOracle() {
        OracleRow any = oracle.values().iterator().next();
        assertEquals("gate sphere index", any.gateSphereIndex, gateIndex);
        assertEquals("refBaseR", any.refBaseR, refBaseR, QUANTIZATION_FLOOR);
    }

    /**
     * The load-bearing one: every combination's peak radius, peak coefficient,
     * constraining atom and opening, against the oracle.
     */
    @Test
    public void allThirtyTwoCombinationsReproduceTheOracle() {
        List<String> failures = new ArrayList<>();
        int checked = 0;
        int nulls = 0;

        for (Map.Entry<String, OracleRow> e : oracle.entrySet()) {
            String key = e.getKey();
            OracleRow want = e.getValue();
            File folder = new File(BATCH_ROOT, key);
            if (!folder.isDirectory()) {
                failures.add(key + ": folder missing");
                continue;
            }

            AllAtomGateEstimator.Result got;
            try {
                got = estimateFromPdbs(folder, null);
            } catch (IOException ex) {
                failures.add(key + ": " + ex);
                continue;
            }
            checked++;

            if (!want.cleanInWindow) {
                nulls++;
                if (got.cleanInWindow) {
                    failures.add(key + ": oracle has no clean in-window peak, estimator found one at "
                            + got.peakCoeff);
                    continue;
                }
                // All six travel together.
                if (got.peakCoeff != null || got.gateRadius != null || got.openingPct != null
                        || got.constraintAtom != null || got.inLining != null
                        || got.windowEdge != null) {
                    failures.add(key + ": no-peak row must be null in all six fields");
                }
                continue;
            }

            if (!got.cleanInWindow) {
                failures.add(key + ": estimator found no clean in-window peak; oracle has "
                        + want.gateRadius + " at " + want.peakCoeff);
                continue;
            }
            if (Math.abs(got.gateRadius - want.gateRadius) > QUANTIZATION_FLOOR) {
                failures.add(String.format("%s: gate radius %.6f vs oracle %.4f (delta %.6f > %.4f)",
                        key, got.gateRadius, want.gateRadius,
                        Math.abs(got.gateRadius - want.gateRadius), QUANTIZATION_FLOOR));
            }
            if (Math.abs(got.peakCoeff - want.peakCoeff) > 1e-6) {
                failures.add(String.format("%s: peak coefficient %+.4f vs oracle %+.2f",
                        key, got.peakCoeff, want.peakCoeff));
            }
            if (!want.constraintAtom.equals(got.constraintAtom)) {
                failures.add(key + ": constraining atom '" + got.constraintAtom
                        + "' vs oracle '" + want.constraintAtom + "'");
            }
            // The opening is 100*(r-b)/b, so the radius tolerance implies
            // 100*tol/refBaseR on the percentage. On 4TPO that is ~0.27%.
            double openingTol = 100.0 * QUANTIZATION_FLOOR / refBaseR;
            if (Math.abs(got.openingPct - want.openingPct) > openingTol + 0.05) {
                failures.add(String.format("%s: opening %+.2f%% vs oracle %+.1f%% (tol %.2f)",
                        key, got.openingPct, want.openingPct, openingTol));
            }
        }

        assertEquals("all 32 combinations measured", 32, checked);
        assertEquals("the two no-clean-in-window combinations", 2, nulls);
        assertTrue("oracle disagreements:\n  " + String.join("\n  ", failures),
                failures.isEmpty());
    }

    /**
     * The direction rule, which is a consequence of the superset relation and
     * therefore holds unconditionally: the radius is a MINIMUM over the pool, so
     * widening the pool can only lower it.
     *
     * <pre>    all-atom &lt;= lining, on every frame, always.</pre>
     *
     * A violation means the pool is not actually a superset or the argmin is
     * wrong. Checked here on one combination's every forward frame across every
     * sphere, which is 504 comparisons -- enough to catch a systematic error
     * without running the whole set twice.
     */
    @Test
    public void allAtomNeverExceedsTheLiningPool() throws IOException {
        File folder = new File(BATCH_ROOT, "comb_p11_m33_m36_m61_p63_p69");   // Run 2, the GLN186 case
        requireCombinationFolder(folder);

        Map<Atom, Vector3f> liningReference = new LinkedHashMap<>();
        for (Map.Entry<Atom, Vector3f> e : referenceAllAtom.entrySet()) {
            if (liningResidues.contains(e.getKey().getResidue())) {
                liningReference.put(e.getKey(), e.getValue());
            }
        }
        assertTrue("lining pool is a strict subset",
                liningReference.size() > 0 && liningReference.size() < referenceAllAtom.size());

        int compared = 0;
        int strictlyLower = 0;
        List<String> violations = new ArrayList<>();
        for (int index = 1; index <= 9; index++) {
            File pdb = new File(folder, String.format("outp_%04d.pdb", index));
            if (!pdb.isFile()) {
                continue;
            }
            Map<Atom, Vector3f> frame = new LinkedHashMap<>();
            readPdbInto(pdb, false, frame);

            ArrayList<Vector4f> all = controller.compSphereVecLocal(
                    tunnel, referenceAllAtom, frame, true, false);
            ArrayList<Vector4f> lin = controller.compSphereVecLocal(
                    tunnel, liningReference, frame, true, false);
            assertEquals("one sphere out per sphere in", all.size(), lin.size());

            for (int s = 0; s < all.size(); s++) {
                compared++;
                double a = all.get(s).getW();
                double l = lin.get(s).getW();
                if (a > l + QUANTIZATION_FLOOR) {
                    violations.add(String.format("frame %d sphere %d: all-atom %.4f > lining %.4f",
                            index, s, a, l));
                }
                if (a < l - QUANTIZATION_FLOOR) {
                    strictlyLower++;
                }
            }
        }
        assertTrue("direction rule violated:\n  " + String.join("\n  ", violations),
                violations.isEmpty());
        assertTrue("at least one sphere should be strictly lower all-atom, or the pools "
                + "are not actually different here", strictlyLower > 0);
        assertTrue("comparisons made", compared >= 56);
    }

    /** The coefficient grid must be the one the offline COEFF_BY_INDEX used. */
    @Test
    public void theCoefficientGridMatchesTheOfflineMap() {
        Map<Integer, Double> grid
                = AllAtomGateEstimator.coefficientsByFrameIndex(AMPLITUDE, TRAJ_RANGE_NEG_POS);
        assertEquals(9, grid.size());
        double[] expected = {-25.0, -18.75, -12.5, -6.25, 0.0, 6.25, 12.5, 18.75, 25.0};
        for (int i = 1; i <= 9; i++) {
            assertEquals("frame " + i, expected[i - 1], grid.get(i), 1e-12);
        }
    }

    /**
     * The extracted peak selector reproduces {@code estimate}'s own answer, on
     * real frames, for every combination the corpus holds.
     *
     * <p>WHY THIS IS THE TEST THAT MATTERS FOR THE EXTRACTION. {@code selectPeak}
     * was pulled out of {@code estimate} so a sensitivity re-read at another
     * window could not drift from the published path. That is only true while the
     * two agree at the production window, and "agree" has to mean the same peak,
     * the same edge flag and the same opening percent — not merely a similar
     * ranking. Anything less and the 1.50 A sensitivity line would be a second
     * opinion rather than a restatement.</p>
     *
     * <p>Exact equality on the peak coefficient and the radius, because both come
     * from the same {@code FrameValue} object rather than being recomputed; the
     * opening percent is the same expression over the same doubles, so it is
     * exact too. Nothing here is within a tolerance.</p>
     */
    @Test
    public void selectPeakAtTheProductionWindowReproducesEstimate() {
        List<String> failures = new ArrayList<>();
        int checked = 0;

        for (String key : oracle.keySet()) {
            File folder = new File(BATCH_ROOT, key);
            if (!folder.isDirectory()) {
                continue;
            }
            List<AllAtomGateEstimator.FrameValue> frames = new ArrayList<>();
            AllAtomGateEstimator.Result viaEstimate;
            try {
                viaEstimate = estimateFromPdbs(folder, frames);
            } catch (IOException ex) {
                failures.add(key + ": " + ex);
                continue;
            }
            checked++;

            AllAtomGateEstimator.PeakSelection viaSelect
                    = AllAtomGateEstimator.selectPeak(frames, AllAtomGateEstimator.RMSD_WINDOW, refBaseR);

            if (viaEstimate.cleanInWindow != viaSelect.cleanInWindow) {
                failures.add(key + ": cleanInWindow " + viaEstimate.cleanInWindow
                        + " vs " + viaSelect.cleanInWindow);
                continue;
            }
            if (!viaEstimate.cleanInWindow) {
                continue;
            }
            if (viaEstimate.peakCoeff != viaSelect.peak.coeff) {
                failures.add(key + ": peakCoeff " + viaEstimate.peakCoeff
                        + " vs " + viaSelect.peak.coeff);
            }
            if (viaEstimate.gateRadius != viaSelect.peak.gateRadius) {
                failures.add(key + ": gateRadius " + viaEstimate.gateRadius
                        + " vs " + viaSelect.peak.gateRadius);
            }
            if (viaEstimate.openingPct != viaSelect.openingPct) {
                failures.add(key + ": openingPct " + viaEstimate.openingPct
                        + " vs " + viaSelect.openingPct);
            }
            if (viaEstimate.windowEdge != viaSelect.windowEdge) {
                failures.add(key + ": windowEdge " + viaEstimate.windowEdge
                        + " vs " + viaSelect.windowEdge);
            }
        }

        assertTrue("no combination folders were readable", checked > 0);
        assertTrue(checked + " combinations checked, disagreements:\n"
                + String.join("\n", failures), failures.isEmpty());
    }

    // ------------------------------------------------------------- helpers

    /** Runs the estimator over one folder's nine forward frames, read from disk. */
    private static AllAtomGateEstimator.Result estimateFromPdbs(File folder,
            List<AllAtomGateEstimator.FrameValue> perFrameOut) throws IOException {
        Map<Integer, Map<Atom, Vector3f>> frames = new LinkedHashMap<>();
        for (int index = 1; index <= 9; index++) {
            File pdb = new File(folder, String.format("outp_%04d.pdb", index));
            if (!pdb.isFile()) {
                continue;
            }
            Map<Atom, Vector3f> frame = new LinkedHashMap<>();
            readPdbInto(pdb, false, frame);
            frames.put(index, frame);
        }
        return AllAtomGateEstimator.estimate(controller, tunnel, referenceAllAtom, frames,
                AllAtomGateEstimator.coefficientsByFrameIndex(AMPLITUDE, TRAJ_RANGE_NEG_POS),
                gateIndex, refBaseR, liningResidues, perFrameOut);
    }

    /**
     * Reads one PDB with the offline instrument's filters: ATOM only (HETATM is
     * not part of the protein wall), no solvent, altloc blank or A, element
     * resolvable. On the first call the Atom objects are created; afterwards the
     * SAME objects are reused, so every frame map is keyed by the same atoms as
     * the reference map and the two align.
     */
    private static void readPdbInto(File pdb, boolean creating, Map<Atom, Vector3f> out)
            throws IOException {
        for (String line : Files.readAllLines(pdb.toPath(), StandardCharsets.UTF_8)) {
            if (!line.startsWith("ATOM") || line.length() < 78) {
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
            String element = line.substring(76, 78).trim().toUpperCase();
            Byte z = Z_BY_SYMBOL.get(element);
            if (z == null) {
                continue;
            }
            String atomName = line.substring(12, 16).trim();
            int resSeq = Integer.parseInt(line.substring(22, 26).trim());
            String label = resName + resSeq + ":" + atomName;

            Atom atom = atomsByLabel.get(label);
            if (atom == null) {
                if (!creating) {
                    continue;           // not in the reference; the app skips it too
                }
                Residue residue = residueFor(resName, resSeq);
                atom = new Atom();
                atom.setName(atomName);
                atom.setElement(z);
                // isAlphaCarbon() reads a FIELD the real PDB loader sets; it is
                // not derived from the name. Without this every Calpha reads as
                // an ordinary atom, rmsdCA has nothing to average and comes back
                // NaN, and every frame silently falls outside the harmonic
                // window -- which presents as "no clean in-window peak" on all
                // thirty rows and looks like an estimator fault rather than a
                // fixture one. Found exactly that way.
                // Only ever called with true: setAlphaCarbon throws on a
                // non-carbon, so passing the boolean straight through blows up on
                // the first nitrogen.
                if ("CA".equals(atomName)) {
                    atom.setAlphaCarbon(true);
                }
                residue.addAtom(atom);
                atomsByLabel.put(label, atom);
            }
            out.put(atom, new Vector3f(
                    Float.parseFloat(line.substring(30, 38).trim()),
                    Float.parseFloat(line.substring(38, 46).trim()),
                    Float.parseFloat(line.substring(46, 54).trim())));
        }
    }

    private static final Map<Integer, Residue> RESIDUES_BY_SEQ = new HashMap<>();

    private static Residue residueFor(String resName, int resSeq) {
        Residue r = RESIDUES_BY_SEQ.get(resSeq);
        if (r == null) {
            r = new Residue();
            r.setSequenceNumber(resSeq);
            r.setIdentifier(resName);
            r.setChain(chain);
            chain.addResidue(r);
            structure.addResidue(r);
            RESIDUES_BY_SEQ.put(resSeq, r);
        }
        return r;
    }

    private static final Set<String> SOLVENT
            = new HashSet<>(Arrays.asList("HOH", "WAT", "DOD", "H2O", "SOL"));

    private static final Map<String, Byte> Z_BY_SYMBOL = new HashMap<>();

    static {
        String[] sym = {"H", "HE", "LI", "BE", "B", "C", "N", "O", "F", "NE", "NA",
            "MG", "AL", "SI", "P", "S", "CL", "AR", "K", "CA", "SC", "TI", "V",
            "CR", "MN", "FE", "CO", "NI", "CU", "ZN", "SE", "BR", "I"};
        byte[] num = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17,
            18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 34, 35, 53};
        for (int i = 0; i < sym.length; i++) {
            Z_BY_SYMBOL.put(sym[i], num[i]);
        }
    }

    /** CAVER's tunnel_profiles.csv: the X/Y/Z/R rows for one cluster. */
    private static List<Vector4f> readProfile(File csv, int cluster) throws IOException {
        Map<String, double[]> rows = new HashMap<>();
        for (String line : Files.readAllLines(csv.toPath(), StandardCharsets.UTF_8)) {
            String[] parts = line.split(",");
            if (parts.length < 14 || !parts[1].trim().equals(String.valueOf(cluster))) {
                continue;
            }
            String axis = parts[12].trim();
            if (!axis.equals("X") && !axis.equals("Y") && !axis.equals("Z") && !axis.equals("R")) {
                continue;
            }
            List<Double> vals = new ArrayList<>();
            for (int i = 13; i < parts.length; i++) {
                String v = parts[i].trim();
                if (!v.isEmpty() && !v.equals("-")) {
                    vals.add(Double.parseDouble(v));
                }
            }
            double[] arr = new double[vals.size()];
            for (int i = 0; i < arr.length; i++) {
                arr[i] = vals.get(i);
            }
            rows.put(axis, arr);
        }
        double[] x = rows.get("X");
        double[] y = rows.get("Y");
        double[] z = rows.get("Z");
        double[] r = rows.get("R");
        assertNotNull("profile X row", x);
        List<Vector4f> out = new ArrayList<>(x.length);
        for (int i = 0; i < x.length; i++) {
            out.add(new Vector4f((float) x[i], (float) y[i], (float) z[i], (float) r[i]));
        }
        return out;
    }

    // --------------------------------------------------------- the oracle

    /** One row of gate_scan_table.json, plus the provenance values this test checks. */
    private static final class OracleRow {

        String key;
        boolean cleanInWindow;
        double peakCoeff;
        double gateRadius;
        double openingPct;
        String constraintAtom;
        int gateSphereIndex;
        double refBaseR;
    }

    /**
     * A deliberately small reader for the oracle file.
     *
     * <p>Field-scoped regexes rather than a JSON parser: the production JSON
     * reader was removed with the import path it served, and reinstating one as a
     * production class to serve a test would put the dead surface back. The file
     * is machine-written by one script with a stable shape, and everything read
     * here is asserted against independently, so a mis-parse shows up as a
     * failure rather than as a silent pass.</p>
     */
    private static Map<String, OracleRow> readOracle(File file) throws IOException {
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);

        int gateSphereIndex = (int) numberField(text, "gate_sphere_index");
        double refBase = numberField(text, "ref_base_r");

        Map<String, OracleRow> out = new LinkedHashMap<>();
        int rowsAt = text.indexOf("\"combinations\"");
        assertTrue("combinations array present", rowsAt > 0);
        Matcher m = Pattern.compile("\\{[^{}]*\"key\"[^{}]*\\}", Pattern.DOTALL)
                .matcher(text.substring(rowsAt));
        while (m.find()) {
            String block = m.group();
            OracleRow row = new OracleRow();
            row.key = stringField(block, "key");
            row.cleanInWindow = "true".equals(rawField(block, "clean_in_window"));
            row.gateSphereIndex = gateSphereIndex;
            row.refBaseR = refBase;
            if (row.cleanInWindow) {
                row.peakCoeff = numberField(block, "peak_coeff");
                row.gateRadius = numberField(block, "gate_radius");
                row.openingPct = numberField(block, "opening_pct");
                row.constraintAtom = stringField(block, "constraint_atom");
            }
            out.put(row.key, row);
        }
        return out;
    }

    private static String rawField(String block, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*([^,\\n}]+)").matcher(block);
        return m.find() ? m.group(1).trim() : null;
    }

    private static double numberField(String block, String name) {
        String raw = rawField(block, name);
        assertNotNull("field " + name, raw);
        return Double.parseDouble(raw);
    }

    private static String stringField(String block, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]*)\"").matcher(block);
        assertTrue("string field " + name, m.find());
        return m.group(1);
    }

    /** Guards the reader itself: a mis-parse must not read as agreement. */
    @Test
    public void theOracleReaderReadsTheKnownRows() {
        OracleRow winner = oracle.get("comb_p11_p33_p36_m61_p63_p69");
        assertNotNull(winner);
        assertEquals(-12.5, winner.peakCoeff, 0.0);
        assertEquals(1.6927, winner.gateRadius, 1e-9);
        assertEquals("HIS176:CB", winner.constraintAtom);
        assertEquals(50, winner.gateSphereIndex);

        OracleRow runD = oracle.get("comb_p11_p33_p36_p61_m63_m69");
        assertEquals(12.5, runD.peakCoeff, 0.0);
        assertEquals("LYS67:O", runD.constraintAtom);

        int nulls = 0;
        for (OracleRow r : oracle.values()) {
            if (!r.cleanInWindow) {
                nulls++;
                assertNull(r.constraintAtom);
            }
        }
        assertEquals(2, nulls);
    }
}
