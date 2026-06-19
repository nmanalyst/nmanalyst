package cz.caver.nma.computation;

import cz.caver.nma.computation.TunnelActivationPolicy.Decision;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * Unit tests for {@link TunnelActivationPolicy}, the TIER-2 decision in
 * {@code NMAController.setActiveTunnel} that runs <em>after</em> the structure
 * has been confirmed to exist in the application (TIER 1).
 *
 * <p>Regression context: a structure loaded interactively (open PDB → compute
 * tunnels/NMA, no workspace restore) is never registered in
 * {@code ComputationRegistry}, so {@code isStructureValid} is false. The old
 * code then treated it as a stale reference and skipped tunnel activation,
 * causing "No active tunnel found." when computing the SNMV/CNMV sphere chart.
 * A live (TIER-1-passed) but unregistered structure must instead be registered
 * and processed.</p>
 */
public class TunnelActivationPolicyTest {

    @Test
    public void registeredStructureProceedsRegardlessOfLoading() {
        assertEquals(Decision.PROCEED, TunnelActivationPolicy.decide(true, false));
        assertEquals(Decision.PROCEED, TunnelActivationPolicy.decide(true, true));
    }

    @Test
    public void unregisteredDuringWorkspaceLoadIsMapOnly() {
        // During workspace restore the registry is populated asynchronously, so
        // an as-yet-unregistered structure is a timing gap, not a stale ref:
        // record it in the map only and let onWorkspaceLoadFinished() finish.
        assertEquals(Decision.MAP_ONLY_DURING_LOAD,
                TunnelActivationPolicy.decide(false, true));
    }

    @Test
    public void unregisteredLiveStructureRegistersThenProceeds() {
        // The bug fix / regression guard: not loading a workspace + not yet
        // registered, but the structure is live (TIER 1 passed) — register it
        // and proceed, never skip.
        assertEquals(Decision.REGISTER_THEN_PROCEED,
                TunnelActivationPolicy.decide(false, false));
    }
}
