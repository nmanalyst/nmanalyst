package cz.caver.nma.computation;

/**
 * Decides how {@code NMAController.setActiveTunnel} should treat a tunnel's
 * structure once the structure has already been confirmed to exist in the
 * application (the "TIER 1" check). This is the "TIER 2" decision, isolated
 * here as pure logic so it can be unit-tested without the controller, the
 * registry, or a NetBeans runtime.
 *
 * <p>Background: structures are registered in {@code ComputationRegistry} only
 * along the workspace-restore paths. A structure opened interactively (open
 * PDB → compute tunnels/NMA) is therefore live but unregistered. The previous
 * logic skipped such structures as "stale references", which broke SNMV/CNMV
 * sphere-chart computation with "No active tunnel found." Because TIER 1 has
 * already proven the structure is live, the correct response is to register it
 * and proceed.</p>
 */
public final class TunnelActivationPolicy {

    /**
     * The action {@code setActiveTunnel} should take for the structure.
     */
    public enum Decision {
        /** Structure is registered in the current generation — process normally. */
        PROCEED,
        /** Live but unregistered (interactive load) — register it, then process. */
        REGISTER_THEN_PROCEED,
        /**
         * Unregistered while a workspace is loading — a timing gap, not a stale
         * reference; record the tunnel in the map only and let
         * {@code onWorkspaceLoadFinished()} complete processing.
         */
        MAP_ONLY_DURING_LOAD
    }

    private TunnelActivationPolicy() {
    }

    /**
     * @param structureRegistered whether the structure is registered in the
     *        current workspace generation ({@code ComputationRegistry.isStructureValid})
     * @param workspaceLoading whether a workspace restore is in progress
     * @return the action to take; callers must have already confirmed the
     *         structure exists in the application (TIER 1)
     */
    public static Decision decide(boolean structureRegistered, boolean workspaceLoading) {
        if (structureRegistered) {
            return Decision.PROCEED;
        }
        return workspaceLoading ? Decision.MAP_ONLY_DURING_LOAD : Decision.REGISTER_THEN_PROCEED;
    }
}
