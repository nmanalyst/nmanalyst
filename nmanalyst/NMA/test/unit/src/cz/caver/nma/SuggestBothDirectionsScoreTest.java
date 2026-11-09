package cz.caver.nma;

import com.caversoft.structure.primary.Atom;
import cz.caver.nma.computation.OverlapComputationContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The Suggest ranking scores each mode in both directions and stores half the difference,
 * {@code (s(+A) - s(-A)) / 2}, with its sign.
 *
 * <p>WHY. The wall atoms of a mode are rebuilt before they are scored, and the rebuild rotates the side chains, so a
 * mode's score at plus the amplitude and at minus the amplitude are not opposite numbers. The sign an eigensolver
 * gives an eigenvector is arbitrary, so a ranking by the score at plus the amplitude alone can change order with the
 * solver. Half the difference of the two directions cancels every part of the score that is even in the amplitude and
 * keeps the part that changes sign with the mode: reversing a mode reverses the stored score and keeps its size.</p>
 *
 * <p>Hand fixtures only: three wall atoms, three spheres (one of them empty), and rebuilds written here as functions
 * of the signed amplitude. No controller, no structure, no platform.</p>
 *
 * @author pierreb
 */
public class SuggestBothDirectionsScoreTest {

    private static final float AMPLITUDE = 2.0f;
    private static final List<Float> COEFFICIENTS = Collections.singletonList(AMPLITUDE);

    /** The pattern the two tracked readers of the dump use: s5_mode_ranking.py and tunnel_gating_benchmark.py. */
    private static final Pattern SCRIPT_ROW = Pattern.compile("RANK_DUMP rank=(\\d+) mode=(\\d+) score=(\\S+)");

    private final List<Atom> atoms = atoms(3);

    /** Reference positions of the three atoms, chosen so that every position used below is an exact float. */
    private final float[][] reference = {{1f, 0f, 0f}, {0f, 2f, 0f}, {0f, 0f, 4f}};

    /** The part of each atom's motion that is linear in the signed amplitude. */
    private final float[][] linear = {{0.5f, 0.25f, 0f}, {-0.25f, 0.5f, 0.125f}, {0.75f, 0f, -0.5f}};

    /** The part that is even in the signed amplitude, which is what rotating a side chain adds. */
    private final float[][] even = {{0.125f, 0f, 0f}, {0f, -0.0625f, 0.25f}, {0.03125f, 0.5f, 0f}};

    /**
     * Sphere 0 holds atoms 0 and 1, sphere 1 holds atoms 1 and 2, sphere 2 holds none. Radial directions are unit
     * axes, so each atom contributes one coordinate of its displacement.
     */
    private final OverlapComputationContext context = new OverlapComputationContext.Builder()
            .spheres(Arrays.asList(new Vector4f(0f, 0f, 0f, 1f), new Vector4f(0f, 0f, 1f, 1f), new Vector4f(0f, 0f, 2f, 1f)))
            .allTunnelAtoms(atoms)
            .atomToGlobalIndex(indexOf(atoms))
            .originalPositions(new double[]{1, 0, 0, 0, 2, 0, 0, 0, 4})
            .sphereAtomGlobalIndices(new int[][]{{0, 1}, {1, 2}, {}})
            .sphereAtomIsCAlpha(new boolean[][]{{false, false}, {false, false}, {}})
            .sphereAtomCounts(new int[]{2, 2, 0})
            .sphereRadialDirections(new double[][]{{1, 0, 0, 0, 1, 0}, {0, 0, 1, 1, 0, 0}, {}})
            .snapshotId(0)
            .build();

    /**
     * The property the change is for. A mode whose rebuild has an even part scores differently in size in its two
     * directions, so a ranking by one direction depends on the mode's sign; the stored score does not.
     */
    @Test
    public void aModeAndItsNegativeGetEqualAndOppositeStoredScores() throws Exception {
        NMAController.WallRebuild mode = coefficients -> rebuilt(coefficients.get(0), true);
        // the same mode with its vector reversed: every product of coefficient and vector changes sign
        NMAController.WallRebuild negative = coefficients -> rebuilt(-coefficients.get(0), true);

        double modePlus = NMAController.scoreModeAtSignedAmplitude(context, mode, COEFFICIENTS, NMAController.DIRECTION_PLUS);
        double modeMinus = NMAController.scoreModeAtSignedAmplitude(context, mode, COEFFICIENTS, NMAController.DIRECTION_MINUS);
        double negativePlus = NMAController.scoreModeAtSignedAmplitude(context, negative, COEFFICIENTS, NMAController.DIRECTION_PLUS);
        double negativeMinus = NMAController.scoreModeAtSignedAmplitude(context, negative, COEFFICIENTS, NMAController.DIRECTION_MINUS);

        assertNotEquals("the fixture must have an even part, or this test shows nothing",
                Math.abs(modePlus), Math.abs(negativePlus), 1e-3);

        double stored = NMAController.bothDirectionsScore(modePlus, modeMinus);
        double storedNegative = NMAController.bothDirectionsScore(negativePlus, negativeMinus);
        assertTrue("the stored score must not vanish", Math.abs(stored) > 1e-3);
        assertEquals("reversing the mode reverses the stored score exactly", -stored, storedNegative, 0.0);
    }

    /**
     * Where the rebuild is exactly linear in the amplitude, as a C-alpha is, the two directions are already opposite
     * and the stored score is the score at plus the amplitude: the rule changes nothing it should not.
     */
    @Test
    public void forDisplacementsLinearInTheAmplitudeTheStoredScoreIsTheScoreAtPlusA() throws Exception {
        NMAController.WallRebuild mode = coefficients -> rebuilt(coefficients.get(0), false);

        double plus = NMAController.scoreModeAtSignedAmplitude(context, mode, COEFFICIENTS, NMAController.DIRECTION_PLUS);
        double minus = NMAController.scoreModeAtSignedAmplitude(context, mode, COEFFICIENTS, NMAController.DIRECTION_MINUS);

        assertTrue(Math.abs(plus) > 1e-3);
        assertEquals("the two directions are opposite", -plus, minus, 0.0);
        assertEquals(plus, NMAController.bothDirectionsScore(plus, minus), 0.0);
    }

    /**
     * The score at one signed amplitude, by hand: the mean over the non-empty spheres of the mean, over a sphere's
     * wall atoms, of the displacement along the sphere's outward direction. Sphere 2 is empty and is not counted.
     */
    @Test
    public void theScoreIsTheMeanOverNonEmptySpheresOfTheMeanRadialDisplacement() throws Exception {
        NMAController.WallRebuild mode = coefficients -> rebuilt(coefficients.get(0), false);

        // displacement = AMPLITUDE * linear: atom 0 (1.0, 0.5, 0), atom 1 (-0.5, 1.0, 0.25), atom 2 (1.5, 0, -1.0)
        // sphere 0: atom 0 along x = 1.0, atom 1 along y = 1.0, mean 1.0
        // sphere 1: atom 1 along z = 0.25, atom 2 along x = 1.5, mean 0.875
        double expected = (1.0 + 0.875) / 2.0;
        assertEquals(expected,
                NMAController.scoreModeAtSignedAmplitude(context, mode, COEFFICIENTS, NMAController.DIRECTION_PLUS), 0.0);
    }

    /** An atom the rebuild does not return is left out of its sphere's mean, as before the loop moved. */
    @Test
    public void anAtomTheRebuildDoesNotReturnIsLeftOutOfItsSpheresMean() throws Exception {
        NMAController.WallRebuild withoutAtomOne = coefficients -> {
            Map<Atom, Vector3f> positions = rebuilt(coefficients.get(0), false);
            positions.remove(atoms.get(1));
            return positions;
        };

        // sphere 0: atom 0 alone, 1.0; sphere 1: atom 2 alone, 1.5
        assertEquals((1.0 + 1.5) / 2.0,
                NMAController.scoreModeAtSignedAmplitude(context, withoutAtomOne, COEFFICIENTS, NMAController.DIRECTION_PLUS), 0.0);
    }

    /** A rebuild that returns nothing scores zero rather than dividing by zero. */
    @Test
    public void aRebuildThatReturnsNothingScoresZero() throws Exception {
        NMAController.WallRebuild nothing = coefficients -> new HashMap<>();
        assertEquals(0.0,
                NMAController.scoreModeAtSignedAmplitude(context, nothing, COEFFICIENTS, NMAController.DIRECTION_PLUS), 0.0);
    }

    /** The direction multiplies every amplitude coefficient the rebuild receives, and nothing else. */
    @Test
    public void theSignedAmplitudeReachesTheRebuild() throws Exception {
        List<List<Float>> received = new ArrayList<>();
        NMAController.WallRebuild recording = coefficients -> {
            received.add(new ArrayList<>(coefficients));
            return new HashMap<>();
        };
        List<Float> two = Arrays.asList(2.0f, -0.5f);

        NMAController.scoreModeAtSignedAmplitude(context, recording, two, NMAController.DIRECTION_PLUS);
        NMAController.scoreModeAtSignedAmplitude(context, recording, two, NMAController.DIRECTION_MINUS);

        assertEquals(Arrays.asList(Arrays.asList(2.0f, -0.5f), Arrays.asList(-2.0f, 0.5f)), received);
        assertEquals("the caller's list is left as it was", Arrays.asList(2.0f, -0.5f), two);
    }

    /** Half the difference, with its sign: the definition, on numbers chosen to be exact. */
    @Test
    public void theStoredScoreIsHalfTheDifferenceOfTheTwoDirections() {
        assertEquals(0.5, NMAController.bothDirectionsScore(0.75, -0.25), 0.0);
        assertEquals(-0.5, NMAController.bothDirectionsScore(-0.75, 0.25), 0.0);
        assertEquals("both directions of one sign: the common part cancels", 0.25, NMAController.bothDirectionsScore(0.75, 0.25), 0.0);
        assertEquals(0.0, NMAController.bothDirectionsScore(0.5, 0.5), 0.0);
    }

    /**
     * A row with the two directional scores is still read by the scripts: they search for rank, mode and score, and
     * the score ends at the next blank.
     */
    @Test
    public void aRankDumpRowWithBothDirectionsIsStillReadByTheScripts() {
        String row = NMAController.rankDumpRow(3, 12, 0.125, new double[]{0.25, -0.0625});

        Matcher m = SCRIPT_ROW.matcher("[12:00:00][INFO][NMAnalyst.RankDump]: " + row);
        assertTrue(m.find());
        assertEquals("3", m.group(1));
        assertEquals("12", m.group(2));
        assertEquals(0.125, Double.parseDouble(m.group(3).replace(',', '.')), 0.0);
        assertTrue(row, row.matches("RANK_DUMP rank=3 mode=12 score=\\S+ plusA=\\S+ minusA=\\S+"));
        String[] fields = row.split(" ");
        assertEquals(0.25, Double.parseDouble(fields[4].substring("plusA=".length()).replace(',', '.')), 0.0);
        assertEquals(-0.0625, Double.parseDouble(fields[5].substring("minusA=".length()).replace(',', '.')), 0.0);
    }

    /** Without directional scores (a C-alpha ranking has none) the row is the one written before. */
    @Test
    public void aRankDumpRowWithoutDirectionsIsTheRowWrittenBefore() {
        assertEquals(String.format(java.util.Locale.ROOT, "RANK_DUMP rank=%d mode=%d score=%.6e", 3, 12, 0.125),
                NMAController.rankDumpRow(3, 12, 0.125, null));
    }

    /**
     * The header names the rule in one more field. Both scripts find the header by its first words; the benchmark
     * script then splits it on bars and each field at its first equals sign, so the new field holds no bar.
     */
    @Test
    public void theRankDumpHeaderNamesTheRuleInAFieldTheScriptsCanSplit() {
        String full = NMAController.rankDumpScoreRule(SuggestionResult.Tier.FULL_SC);
        String calpha = NMAController.rankDumpScoreRule(SuggestionResult.Tier.CALPHA_ONLY);

        assertTrue(full, full.contains("(s(+A)-s(-A))/2"));
        assertFalse(full.contains("|"));
        assertFalse(calpha.contains("|"));
        assertNotEquals(full, calpha);
        assertFalse("a C-alpha ranking is not scored in two directions", calpha.contains("s(-A)"));
    }

    // =====================================================================
    // Fixture
    // =====================================================================

    /**
     * The wall atoms at one signed amplitude {@code c}: reference + c * linear, and with {@code bent} also
     * + c * c * even. A mode and its negative differ only in the sign of {@code c}.
     */
    private Map<Atom, Vector3f> rebuilt(float c, boolean bent) {
        Map<Atom, Vector3f> positions = new HashMap<>();
        for (int i = 0; i < atoms.size(); i++) {
            float[] p = new float[3];
            for (int k = 0; k < 3; k++) {
                p[k] = reference[i][k] + c * linear[i][k] + (bent ? c * c * even[i][k] : 0f);
            }
            positions.put(atoms.get(i), new Vector3f(p));
        }
        return positions;
    }

    /** Atom.equals compares the id and hashCode mixes serial number and name, so each atom gets its own. */
    private static List<Atom> atoms(int count) {
        List<Atom> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Atom atom = new Atom();
            atom.setId(i + 1);
            atom.setSerialNumber(i + 1);
            atom.setName("W" + i);
            list.add(atom);
        }
        return list;
    }

    private static Map<Atom, Integer> indexOf(List<Atom> list) {
        Map<Atom, Integer> index = new HashMap<>();
        for (int i = 0; i < list.size(); i++) {
            index.put(list.get(i), i);
        }
        return index;
    }
}
