package cz.caver.nma;

import cz.caver.nma.ChartDisplaySignal.DrawFinishedVerdict;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * Unit test for {@link ChartDisplaySignal#judgeFinishedDraw}, the rule deciding whether
 * a finished chart draw ends the display progress indicator.
 *
 * <p>WHY THIS RULE EXISTS. The indicator covers the stretch between "the
 * computation bar disappears" and "the new columns are on screen". It used to end
 * on the FIRST draw that completed after it started, and on the compute path that
 * draw is a repaint of the OUTGOING chart: the indicator starts at the entry to
 * createAndDisplaySNMVDataset and the new dataset is not built until many seconds
 * later. Measured at mode range 327, 20,544 items: the bar was up for 1966 ms of a
 * 31 second wait, then died while the user carried on waiting for 24 more seconds
 * of dataset building. The rule below is what makes it wait for the draw of the
 * dataset the user is actually waiting to see.</p>
 *
 * <p>Four references in, a verdict out: no controller state, no progress handle,
 * no Swing, no platform. Identity is the whole relation being tested, so the
 * objects are bare Objects.</p>
 *
 * @author pierreb
 */
public class ChartDisplaySignalDecisionTest {

    /** Stands for the dataset the user is waiting to see. */
    private static final Object NEW_DATASET = new Object();

    /** Stands for the chart already on screen when the computation finished. */
    private static final Object OUTGOING_DATASET = new Object();

    /** Nothing showing: the signal fires on every ordinary hover and resize repaint. */
    @Test
    public void noIndicatorShowingIsANoOp() {
        assertEquals(DrawFinishedVerdict.NO_DISPLAY_IN_FLIGHT,
                ChartDisplaySignal.judgeFinishedDraw(false, null, OUTGOING_DATASET, OUTGOING_DATASET));
        assertEquals(DrawFinishedVerdict.NO_DISPLAY_IN_FLIGHT,
                ChartDisplaySignal.judgeFinishedDraw(false, NEW_DATASET, NEW_DATASET, NEW_DATASET));
    }

    /**
     * THE DEFECT THIS RULE FIXES. The indicator is up, the dataset is still being
     * built, and the outgoing chart repaints. That draw must not end the bar.
     */
    @Test
    public void outgoingChartRepaintBeforeTheHandoffDoesNotEndTheIndicator() {
        assertEquals(DrawFinishedVerdict.AWAITING_HANDOFF,
                ChartDisplaySignal.judgeFinishedDraw(true, null, OUTGOING_DATASET, OUTGOING_DATASET));
    }

    /** The signal the whole mechanism is waiting for. */
    @Test
    public void drawOfTheAwaitedDatasetEndsTheIndicator() {
        assertEquals(DrawFinishedVerdict.AWAITED_DRAW_DONE,
                ChartDisplaySignal.judgeFinishedDraw(true, NEW_DATASET, NEW_DATASET, NEW_DATASET));
    }

    /**
     * An empty result is still a result: the empty-dataset path hands a real
     * NMADataset over, the plot draws its "no data" message, and that draw is the
     * one being waited for.
     */
    @Test
    public void drawOfTheAwaitedDatasetEndsItEvenIfNothingElseIsInstalledYet() {
        assertEquals(DrawFinishedVerdict.AWAITED_DRAW_DONE,
                ChartDisplaySignal.judgeFinishedDraw(true, NEW_DATASET, NEW_DATASET, null));
    }

    /**
     * A second display replaced the dataset before the first one ever painted, so
     * the awaited draw is never coming. End now rather than after the watchdog.
     */
    @Test
    public void awaitedDatasetSupersededEndsTheIndicatorWithoutWaitingForTheWatchdog() {
        assertEquals(DrawFinishedVerdict.AWAITED_SUPERSEDED,
                ChartDisplaySignal.judgeFinishedDraw(true, NEW_DATASET, OUTGOING_DATASET, OUTGOING_DATASET));
    }

    /** A clear counts as a supersede: nothing will ever draw the awaited dataset. */
    @Test
    public void chartClearedToNullCountsAsSuperseded() {
        assertEquals(DrawFinishedVerdict.AWAITED_SUPERSEDED,
                ChartDisplaySignal.judgeFinishedDraw(true, NEW_DATASET, null, null));
    }

    /**
     * The awaited dataset is installed and still pending, but this particular draw
     * rendered something else. Keep waiting; the watchdog still guards the case
     * where its draw never arrives.
     */
    @Test
    public void unrelatedDrawWhileTheAwaitedDatasetIsStillCurrentIsIgnored() {
        assertEquals(DrawFinishedVerdict.UNRELATED_DRAW,
                ChartDisplaySignal.judgeFinishedDraw(true, NEW_DATASET, OUTGOING_DATASET, NEW_DATASET));
        assertEquals(DrawFinishedVerdict.UNRELATED_DRAW,
                ChartDisplaySignal.judgeFinishedDraw(true, NEW_DATASET, null, NEW_DATASET));
    }
}
