package cz.caver.nma;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * The file compAlign gives Mustang for a structure (round BZ apply 18; Pierre's decision of 30 September 2026: Mustang
 * aligns the input structure).
 * <p>
 * A mode sweep (ModeTrajectory.compTrajectoryUnified) keeps the structure's sources and appends, for each forward
 * coefficient, the input file's path followed by the coefficient, then for the mirrored half the same with "_2_"
 * before it; nothing is removed, so a second sweep appends 17 more. None of those names is a file: the input file is
 * source 0, and snapshot i of the first sweep is source i + 1. compAlign took the source at the structure reference, so
 * at reference 4 (every trajectory load since 712e3a930) it handed Mustang a name such as "...pdb-2.5" that does not
 * exist. A multi-file structure (MD or imported) has one real file per snapshot, and its frame keeps its own file.
 */
public class MustangAlignmentFileTest {

    private static final File INPUT = new File("/data/import/20260930/output(1)_4tpo-2-2.pdb");

    /** The names a sweep of amplitude a appends, as ModeTrajectory builds them (-a to a in 8 steps, then mirrored). */
    private static void sweep(List<File> sources, double a) {
        List<Double> coeffs = new ArrayList<>();
        for (int i = 0; i <= 8; i++) {
            coeffs.add(-a + i * a / 4);
        }
        File base = sources.get(0);
        for (Double coeff : coeffs) {
            sources.add(new File(base.getAbsolutePath() + coeff));
        }
        for (int i = coeffs.size() - 2; i >= 0; i--) {
            sources.add(new File(base.getAbsolutePath() + "_2_" + coeffs.get(i)));
        }
    }

    private static List<File> afterSweeps(double... amplitudes) {
        List<File> sources = new ArrayList<>();
        sources.add(INPUT);
        for (double a : amplitudes) {
            sweep(sources, a);
        }
        return sources;
    }

    @Test
    public void afterOneSweepTheInputFileIsAlignedAtReferenceZeroAndFour() {
        List<File> sources = afterSweeps(10.0);
        assertEquals(18, sources.size());
        assertEquals("the source at reference 4 is a coefficient name", INPUT.getAbsolutePath() + "-2.5",
                sources.get(4).getAbsolutePath());

        assertEquals(INPUT, NMAController.alignmentFile(sources, 0));
        assertEquals(INPUT, NMAController.alignmentFile(sources, 4));
    }

    @Test
    public void afterTwoSweepsTheInputFileIsAlignedAtReferenceZeroAndFour() {
        List<File> sources = afterSweeps(10.0, 5.0);
        assertEquals(35, sources.size());

        assertEquals(INPUT, NMAController.alignmentFile(sources, 0));
        assertEquals(INPUT, NMAController.alignmentFile(sources, 4));
        // every name of both sweeps, the mirrored "_2_" half included, is the input file
        for (int i = 1; i < sources.size(); i++) {
            assertEquals("source " + i, INPUT, NMAController.alignmentFile(sources, i));
        }
    }

    @Test
    public void aSingleSourceIsAlignedAsItIs() {
        List<File> sources = new ArrayList<>();
        sources.add(INPUT);

        assertEquals(INPUT, NMAController.alignmentFile(sources, 0));
    }

    @Test
    public void aMultiFileStructureAlignsTheFramesOwnFile() {
        List<File> sources = new ArrayList<>();
        for (int i = 0; i < 17; i++) {
            sources.add(new File("/data/md/run1/frame_" + i + ".pdb"));
        }

        assertEquals(new File("/data/md/run1/frame_0.pdb"), NMAController.alignmentFile(sources, 0));
        assertEquals(new File("/data/md/run1/frame_4.pdb"), NMAController.alignmentFile(sources, 4));
    }

    @Test
    public void aFrameFileWhoseNameEndsInADecimalIsItsOwnFile() {
        // the old rule stripped any trailing decimal; a real frame file that happens to end in one keeps its name
        List<File> sources = new ArrayList<>();
        sources.add(new File("/data/md/t0.0"));
        sources.add(new File("/data/md/t2.5"));

        assertEquals(new File("/data/md/t2.5"), NMAController.alignmentFile(sources, 1));
    }
}
