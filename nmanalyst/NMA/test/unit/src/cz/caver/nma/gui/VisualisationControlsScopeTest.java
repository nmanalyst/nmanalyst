package cz.caver.nma.gui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Whether the visualisation controls of the Normal Mode Analysis window -- the Fluctuations, Mode Vectors and
 * Correlations toggles and the two correlation thresholds -- stay available at the end of a refresh of the window.
 *
 * <p>WHY THIS CLASS EXISTS. A refresh ended by switching the whole window off unless exactly ONE structure was active.
 * That is right with no structure, and it was written when the window worked on one structure at a time. The
 * visualisation controls now act on every active structure, so with two structures active any refresh -- ticking
 * "Advanced" is one -- left the Fluctuations toggle switched off: it still showed on, since it follows the colouring,
 * but a click did nothing, until the structures were selected again and a change of the active modes switched the
 * controls back on. The menu-bar toggle, which no refresh touches, went on working.</p>
 */
public class VisualisationControlsScopeTest {

    /** THE CASE THIS CLASS WAS WRITTEN FOR. */
    @Test
    public void withSeveralStructuresActiveTheControlsStayAvailable() {
        assertTrue(VisualisationControlsScope.stayAvailable(2, false));
        assertTrue(VisualisationControlsScope.stayAvailable(5, false));
    }

    @Test
    public void withOneStructureActiveTheControlsStayAvailable() {
        assertTrue(VisualisationControlsScope.stayAvailable(1, false));
    }

    /** With nothing to act on, the window stays switched off as before. */
    @Test
    public void withNoStructureActiveTheControlsAreSwitchedOff() {
        assertFalse(VisualisationControlsScope.stayAvailable(0, false));
        assertFalse(VisualisationControlsScope.stayAvailable(-1, false));
    }

    /**
     * While a computation holds the window, nothing is switched back on: the completion of the computation does that.
     * A refresh in the middle of it must not hand the toggles back early.
     */
    @Test
    public void whileTheWindowIsBusyTheControlsAreNotSwitchedBackOn() {
        assertFalse(VisualisationControlsScope.stayAvailable(2, true));
        assertFalse(VisualisationControlsScope.stayAvailable(1, true));
        assertFalse(VisualisationControlsScope.stayAvailable(0, true));
    }
}
