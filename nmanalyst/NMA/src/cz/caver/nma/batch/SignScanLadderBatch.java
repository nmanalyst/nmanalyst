package cz.caver.nma.batch;

import cz.caver.nma.batch.SignScanVerificationBatch.Run;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Four sweeps that densify the Calpha-RMSD ladder where the earlier sweeps could not
 * resolve the window.
 *
 * <p><b>WHAT THE EARLIER SWEEPS COULD NOT SEE.</b> The verification triple produced seven
 * levels — 0.25, 0.50, 0.75, 1.00, 1.50, 2.25, 3.00 — and every quantity that
 * matters landed in one of its two gaps. {@code a_lin} fell in (1.00, 1.50] with
 * nothing measured inside it. {@code a_geom} fell at 0.16 A, BELOW the lowest
 * measured level, so it rested entirely on interpolating from the undeformed
 * baseline. The curvature turnover, the Kendall-tau decay and the RMS bond
 * deviation crossing all pointed near 1 A, and the ranking winner flipped
 * somewhere between 0.75 and 1.00 — again with nothing in between. Four
 * indicators, none of them measured where it mattered.</p>
 *
 * <p><b>WHY THESE FOUR TARGETS.</b> A target T lays down levels at T/4, T/2, 3T/4
 * and T. Chosen so that the union fills both gaps: 0.5 reaches below the previous
 * floor, 0.9 and 1.2 bracket the flip and the turnover, and 1.6 puts a point
 * inside (1.00, 1.50] and another just past it.</p>
 *
 * <p><b>THE DUPLICATED LEVELS ARE NOT REDUNDANT.</b> 0.90 arrives twice (t0.9
 * frame 9, t1.2 frame 8) and so does 1.20 (t1.2 frame 9, t1.6 frame 8). Two runs
 * at different amplitudes landing on the same coefficient must produce the same
 * geometry; the verification triple got exactly that check for free at the shared 0.75 level and
 * it agreed to 0.000000 A. Removing the duplication as waste would remove the only
 * internal consistency check the ladder has.</p>
 *
 * <p>Nothing here computes anything. It supplies four targets to
 * {@link SignScanVerificationBatch#runSequence}, which the triple also uses.</p>
 *
 * @author pierreb
 */
public final class SignScanLadderBatch {

    private static final Logger LOG = Logger.getLogger("NMAnalyst.SignScan");

    /**
     * The four runs, in increasing target order. Directory name carries the target
     * so a folder cannot be mistaken for a sweep at some other setting.
     */
    static final Run[] RUNS = {
        new Run("wp7_t0.5", 0.5),
        new Run("wp7_t0.9", 0.9),
        new Run("wp7_t1.2", 1.2),
        new Run("wp7_t1.6", 1.6)
    };

    /** The trajectory's fixed frame fractions, forward half, excluding zero. */
    private static final double[] FRACTIONS = {0.25, 0.5, 0.75, 1.0};

    private SignScanLadderBatch() {
    }

    /** Every distinct non-zero Calpha-RMSD level this run set produces, ascending. */
    static List<Double> distinctLevels() {
        Set<Double> s = new LinkedHashSet<>();
        for (Run r : RUNS) {
            for (double f : FRACTIONS) {
                s.add(round4(r.target * f));
            }
        }
        List<Double> out = new ArrayList<>(s);
        Collections.sort(out);
        return Collections.unmodifiableList(out);
    }

    /** Levels produced by more than one run: the free cross-check. */
    static List<Double> duplicateLevels() {
        List<Double> all = new ArrayList<>();
        for (Run r : RUNS) {
            for (double f : FRACTIONS) {
                all.add(round4(r.target * f));
            }
        }
        Set<Double> seen = new LinkedHashSet<>();
        Set<Double> dup = new LinkedHashSet<>();
        for (Double d : all) {
            if (!seen.add(d)) {
                dup.add(d);
            }
        }
        List<Double> out = new ArrayList<>(dup);
        Collections.sort(out);
        return Collections.unmodifiableList(out);
    }

    private static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    static String preflight() {
        return SignScanVerificationBatch.preflight();
    }

    static String describeDirectoryRefusal(File parent) {
        return SignScanVerificationBatch.describeDirectoryRefusal(parent, RUNS);
    }

    static List<String> runDirectoryNames() {
        return SignScanVerificationBatch.runDirectoryNames(RUNS);
    }

    /**
     * Runs the four sweeps back to back on the single sweep worker and writes the
     * manifest. Returns immediately; the work happens off the calling thread.
     */
    public static void submit(final File parent) {
        final SignScanBatch.BatchRun run = SignScanBatch.BatchRun.withBar("WP7 ladder");
        SignScanBatch.postToWorker(new Runnable() {
            @Override
            public void run() {
                try {
                    SignScanVerificationBatch.runSequence(parent, RUNS, "WP7LADDER",
                            "wp7_ladder_manifest.json",
                            "4 targeted sweeps densifying the Calpha-RMSD ladder",
                            "WP7 ladder. Written by cz.caver.nma.batch.SignScanLadderBatch."
                            + " Four targeted sweeps whose levels fill the two gaps round 16"
                            + " could not resolve: below 0.25 A, where a_geom sits, and"
                            + " between 1.00 and 1.50 A, where a_lin sits. Levels 0.90 and"
                            + " 1.20 are each produced by two runs; that duplication is a"
                            + " deliberate cross-check, not waste.",
                            levelFields(), run);
                } catch (Exception ex) {
                    LOG.log(Level.SEVERE, "WP7LADDER aborted", ex);
                } finally {
                    run.finishBar();
                }
            }
        });
    }

    /** The computed level set, as manifest JSON lines ready to splice in. */
    static String levelFields() {
        StringBuilder sb = new StringBuilder();
        sb.append("  \"frame_fractions\": ").append(Arrays.toString(FRACTIONS)).append(",\n");
        sb.append("  \"distinct_levels\": [");
        List<Double> lv = distinctLevels();
        for (int i = 0; i < lv.size(); i++) {
            sb.append(String.format(Locale.US, "%.4f", lv.get(i)));
            if (i + 1 < lv.size()) {
                sb.append(", ");
            }
        }
        sb.append("],\n");
        sb.append("  \"duplicate_levels\": [");
        List<Double> dp = duplicateLevels();
        for (int i = 0; i < dp.size(); i++) {
            sb.append(String.format(Locale.US, "%.4f", dp.get(i)));
            if (i + 1 < dp.size()) {
                sb.append(", ");
            }
        }
        sb.append("],\n");
        sb.append("  \"_levels_note\": ")
                .append(SignScanVerificationBatch.json(
                        "distinct_levels is the union over all four runs of target *"
                        + " {0.25, 0.5, 0.75, 1.0}; duplicate_levels are produced by more"
                        + " than one run and exist so the two measurements of the same"
                        + " coefficient can be compared"))
                .append(",\n");
        return sb.toString();
    }

    static {
        // The ladder's OWN invariant. The triple asserts a 1:3 target ratio because
        // that is what makes its geometry identity hold; that assertion stays
        // exactly as it is. The ladder's targets are not in any fixed ratio, so a
        // different property has to be guarded: they must be strictly increasing
        // and positive, and the set must still produce duplicate levels, because
        // the duplicates are the only internal cross-check the ladder carries.
        for (Run r : RUNS) {
            if (r.target == null || r.target <= 0d || r.target.isNaN()
                    || r.target.isInfinite()) {
                throw new IllegalStateException("WP7 ladder targets must all be finite"
                        + " and positive; there is no fixed-amplitude control here.");
            }
        }
        for (int i = 1; i < RUNS.length; i++) {
            if (RUNS[i].target <= RUNS[i - 1].target) {
                throw new IllegalStateException("WP7 ladder targets must be strictly"
                        + " increasing, so the run order matches the ladder order: "
                        + RUNS[i - 1].target + " then " + RUNS[i].target);
            }
        }
        if (duplicateLevels().size() < 2) {
            throw new IllegalStateException("WP7 ladder must produce at least two"
                    + " duplicate levels -- they are the only internal cross-check the"
                    + " ladder has. Produced: " + duplicateLevels());
        }
    }
}
