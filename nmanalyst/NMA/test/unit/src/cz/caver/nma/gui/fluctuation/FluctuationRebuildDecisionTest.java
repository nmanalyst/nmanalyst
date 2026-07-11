package cz.caver.nma.gui.fluctuation;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Pins the pure build-vs-blank/defer decisions behind the post-load fluctuation-rebuild fix.
 * The async ordering itself is not unit-testable; these helpers pin the decisions the rebuild
 * path relies on:
 * <ul>
 *   <li>{@link FluctuationPanel#shouldDeferLoadRebuild} — is the bounded re-defer window still open.</li>
 *   <li>{@link FluctuationPanel#anyActiveModeNumberMissing} — does any active mode NUMBER lack a fluctuation entry.</li>
 *   <li>{@link FluctuationPanel#fluctuationsNotReady} — is the active structure's completion flag not-ready.</li>
 * </ul>
 */
public class FluctuationRebuildDecisionTest {

    // ---- shouldDeferLoadRebuild (bounded re-defer window) ----

    @Test
    public void openWindowDefers() {
        assertTrue(FluctuationPanel.shouldDeferLoadRebuild(1));
        assertTrue(FluctuationPanel.shouldDeferLoadRebuild(40));
    }

    @Test
    public void closedWindowDoesNotDefer() {
        assertFalse(FluctuationPanel.shouldDeferLoadRebuild(0));
        assertFalse(FluctuationPanel.shouldDeferLoadRebuild(-1));
    }

    // ---- anyActiveModeNumberMissing (build-vs-blank, matched by mode NUMBER not NMA identity) ----

    @Test
    public void allActiveModeNumbersPresentMeansBuild() {
        Set<Integer> active = new HashSet<>(Arrays.asList(10, 21, 22));
        Set<Integer> available = new HashSet<>(Arrays.asList(7, 10, 21, 22, 33));
        assertFalse(FluctuationPanel.anyActiveModeNumberMissing(active, available));
    }

    @Test
    public void oneMissingActiveModeNumberMeansIncomplete() {
        Set<Integer> active = new HashSet<>(Arrays.asList(10, 21, 22));
        Set<Integer> available = new HashSet<>(Arrays.asList(10, 21));
        assertTrue(FluctuationPanel.anyActiveModeNumberMissing(active, available));
    }

    @Test
    public void emptyOrNullActiveIsNeverMissing() {
        assertFalse(FluctuationPanel.anyActiveModeNumberMissing(
                Collections.<Integer>emptySet(), new HashSet<Integer>()));
        assertFalse(FluctuationPanel.anyActiveModeNumberMissing(
                (Set<Integer>) null, new HashSet<Integer>()));
    }

    @Test
    public void nullAvailableWithActiveModesIsMissing() {
        Set<Integer> active = new HashSet<>(Arrays.asList(10));
        assertTrue(FluctuationPanel.anyActiveModeNumberMissing(active, (Set<Integer>) null));
    }

    // ---- fluctuationsNotReady (active-structure completion flag) ----

    @Test
    public void nullOrFalseCompletionIsNotReady() {
        assertTrue(FluctuationPanel.fluctuationsNotReady(null));
        assertTrue(FluctuationPanel.fluctuationsNotReady(Boolean.FALSE));
    }

    @Test
    public void trueCompletionIsReady() {
        assertFalse(FluctuationPanel.fluctuationsNotReady(Boolean.TRUE));
    }
}
