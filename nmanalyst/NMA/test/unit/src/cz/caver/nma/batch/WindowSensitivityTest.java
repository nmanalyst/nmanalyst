package cz.caver.nma.batch;

import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The harmonic window as a parameter: what moving it from 1.5 A actually changes.
 *
 * <p>WHY THE SENSITIVITY RE-READ EXISTS. The 1.5 A Cα-RMSD window is a modelling
 * choice, not a measurement — it is where the harmonic approximation is declared
 * to stop being trustworthy. Every published gate opening is the maximum over the
 * frames that choice admits, so a reader is entitled to know whether the winner
 * and the leading order survive moving it. These tests pin the mechanism that
 * answers that question, on synthetic series where the right answer is known by
 * construction rather than measured.</p>
 *
 * <p>The estimator's geometry is not re-verified here — that is the oracle
 * harness's job. What is verified is the window gate: which frame a given cutoff
 * admits, which of the admitted frames wins, and whether the window-edge flag
 * tracks the cutoff rather than a literal.</p>
 *
 * @author pierreb
 */
public class WindowSensitivityTest {

    /** 4TPO's reference gate radius, so the opening percents read like the real ones. */
    private static final double REF_BASE_R = 0.5578;

    // =====================================================================
    // The window changes the answer — the whole point of the re-read
    // =====================================================================
    /**
     * A series whose largest gate sits at 1.8 A RMSD: inside a 2.0 A window,
     * outside a 1.5 A one. The peak, the coefficient and the opening percent all
     * move with the cutoff. If this passed identically at every window the
     * sensitivity block would be dead plumbing.
     */
    @Test
    public void aFrameOutsideTheTighterWindowChangesThePeak() {
        List<AllAtomGateEstimator.FrameValue> series = new ArrayList<>();
        series.add(frame(1, -12.50, 1.80, 1.6900));   // biggest gate, widest RMSD
        series.add(frame(2, -6.25, 1.20, 1.1000));    // inside 1.5
        series.add(frame(3, 0.00, 0.00, 0.9000));     // reference, never a peak
        series.add(frame(4, 6.25, 0.90, 0.8000));
        series.add(frame(5, 12.50, 1.60, 1.4000));    // inside 2.0, outside 1.5

        AllAtomGateEstimator.PeakSelection at20
                = AllAtomGateEstimator.selectPeak(series, 2.0, REF_BASE_R);
        assertTrue(at20.cleanInWindow);
        assertEquals(-12.50, at20.peak.coeff, 0.0);
        assertEquals(1.6900, at20.peak.gateRadius, 0.0);

        AllAtomGateEstimator.PeakSelection at15
                = AllAtomGateEstimator.selectPeak(series, AllAtomGateEstimator.RMSD_WINDOW, REF_BASE_R);
        assertTrue(at15.cleanInWindow);
        assertEquals("1.80 and 1.60 A are both excluded at 1.5",
                -6.25, at15.peak.coeff, 0.0);
        assertEquals(1.1000, at15.peak.gateRadius, 0.0);

        AllAtomGateEstimator.PeakSelection at10
                = AllAtomGateEstimator.selectPeak(series, 1.0, REF_BASE_R);
        assertTrue(at10.cleanInWindow);
        assertEquals("only the 0.90 A frame survives at 1.0",
                6.25, at10.peak.coeff, 0.0);
        assertEquals(0.8000, at10.peak.gateRadius, 0.0);

        // ... and the headline number moves with it, which is what gets published
        assertEquals(100.0 * (1.6900 - REF_BASE_R) / REF_BASE_R, at20.openingPct, 1e-12);
        assertEquals(100.0 * (1.1000 - REF_BASE_R) / REF_BASE_R, at15.openingPct, 1e-12);
        assertEquals(100.0 * (0.8000 - REF_BASE_R) / REF_BASE_R, at10.openingPct, 1e-12);
    }

    /**
     * The edge flag is derived from the widest |coefficient| the window admits,
     * not from a literal 12.50. Narrow the window and the edge moves inward.
     */
    @Test
    public void theWindowEdgeFlagTracksTheCutoffNotALiteral() {
        List<AllAtomGateEstimator.FrameValue> series = new ArrayList<>();
        series.add(frame(1, -12.50, 1.80, 2.0000));
        series.add(frame(2, -6.25, 1.20, 1.5000));
        series.add(frame(3, 6.25, 0.90, 0.7000));

        // At 2.0 the widest admitted |coeff| is 12.50, and that frame wins.
        AllAtomGateEstimator.PeakSelection at20
                = AllAtomGateEstimator.selectPeak(series, 2.0, REF_BASE_R);
        assertEquals(-12.50, at20.peak.coeff, 0.0);
        assertTrue("peak sits at the widest admitted coefficient", at20.windowEdge);

        // At 1.5 the widest admitted |coeff| is 6.25, and the winner is that frame.
        AllAtomGateEstimator.PeakSelection at15
                = AllAtomGateEstimator.selectPeak(series, AllAtomGateEstimator.RMSD_WINDOW, REF_BASE_R);
        assertEquals(-6.25, at15.peak.coeff, 0.0);
        assertTrue(at15.windowEdge);
    }

    /** An interior maximum is not flagged, at any window. */
    @Test
    public void anInteriorMaximumIsNotFlaggedAsWindowEdge() {
        List<AllAtomGateEstimator.FrameValue> series = new ArrayList<>();
        series.add(frame(1, -12.50, 1.40, 0.4000));
        series.add(frame(2, -6.25, 0.80, 1.9000));   // biggest, and not the widest coeff
        series.add(frame(3, 12.50, 1.40, 0.5000));

        AllAtomGateEstimator.PeakSelection sel
                = AllAtomGateEstimator.selectPeak(series, AllAtomGateEstimator.RMSD_WINDOW, REF_BASE_R);
        assertEquals(-6.25, sel.peak.coeff, 0.0);
        assertFalse("12.50 is admitted, so 6.25 is interior", sel.windowEdge);
    }

    // =====================================================================
    // What is never a peak
    // =====================================================================
    /**
     * A closed gate is a real measurement — the aperture is gone — but it is not
     * an opening, so it can never win however wide the window is opened.
     */
    @Test
    public void aClosedGateIsNeverThePeak() {
        List<AllAtomGateEstimator.FrameValue> series = new ArrayList<>();
        series.add(frame(1, -12.50, 0.50, 0.0000));   // closed
        series.add(frame(2, 6.25, 0.60, 0.3000));

        AllAtomGateEstimator.PeakSelection sel
                = AllAtomGateEstimator.selectPeak(series, 2.0, REF_BASE_R);
        assertEquals(6.25, sel.peak.coeff, 0.0);
    }

    /** The reference frame is excluded by coefficient, not by its RMSD of zero. */
    @Test
    public void theZeroCoefficientFrameIsNeverThePeak() {
        List<AllAtomGateEstimator.FrameValue> series = new ArrayList<>();
        series.add(frame(1, 0.00, 0.00, 9.9999));     // absurdly wide, still excluded
        series.add(frame(2, 6.25, 0.60, 0.3000));

        AllAtomGateEstimator.PeakSelection sel
                = AllAtomGateEstimator.selectPeak(series, 2.0, REF_BASE_R);
        assertEquals(6.25, sel.peak.coeff, 0.0);
        assertFalse(AllAtomGateEstimator.isInWindow(0.0, 0.0, 2.0));
    }

    /** NaN RMSD means the frame could not be compared, so it is not admitted. */
    @Test
    public void aNaNRmsdFrameIsNotAdmitted() {
        assertFalse(AllAtomGateEstimator.isInWindow(6.25, Double.NaN, 2.0));

        List<AllAtomGateEstimator.FrameValue> series = new ArrayList<>();
        series.add(frame(1, -12.50, Double.NaN, 5.0000));
        series.add(frame(2, 6.25, 0.60, 0.3000));
        assertEquals(6.25,
                AllAtomGateEstimator.selectPeak(series, 2.0, REF_BASE_R).peak.coeff, 0.0);
    }

    /**
     * Everything outside the window, or nothing measured at all: no peak, and the
     * opening percent is NaN rather than a misleading zero.
     */
    @Test
    public void noAdmissibleFrameYieldsNoPeak() {
        List<AllAtomGateEstimator.FrameValue> series = new ArrayList<>();
        series.add(frame(1, -12.50, 3.00, 2.0000));
        series.add(frame(2, 12.50, 3.10, 2.1000));

        AllAtomGateEstimator.PeakSelection sel
                = AllAtomGateEstimator.selectPeak(series, AllAtomGateEstimator.RMSD_WINDOW, REF_BASE_R);
        assertFalse(sel.cleanInWindow);
        assertNull(sel.peak);
        assertTrue(Double.isNaN(sel.openingPct));
        assertFalse(sel.windowEdge);

        AllAtomGateEstimator.PeakSelection empty
                = AllAtomGateEstimator.selectPeak(new ArrayList<AllAtomGateEstimator.FrameValue>(),
                        AllAtomGateEstimator.RMSD_WINDOW, REF_BASE_R);
        assertFalse(empty.cleanInWindow);
        assertNull(empty.peak);
    }

    /**
     * The boundary is inclusive, matching {@code rmsd <= window}. A frame exactly
     * at the cutoff is inside it — which is why 12.50 is 4TPO's edge rather than
     * the coefficient below it.
     */
    @Test
    public void theWindowBoundaryIsInclusive() {
        assertTrue(AllAtomGateEstimator.isInWindow(12.50, 1.5, AllAtomGateEstimator.RMSD_WINDOW));
        assertFalse(AllAtomGateEstimator.isInWindow(12.50, 1.5000001, AllAtomGateEstimator.RMSD_WINDOW));
    }

    private static AllAtomGateEstimator.FrameValue frame(
            int index, double coeff, double rmsd, double gate) {
        return new AllAtomGateEstimator.FrameValue(index, coeff, rmsd,
                AllAtomGateEstimator.isInWindow(coeff, rmsd, AllAtomGateEstimator.RMSD_WINDOW),
                gate, "PHE68:CD1", null);
    }
}
