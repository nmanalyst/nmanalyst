package cz.caver.nma.gui;

/**
 * Whether the visualisation controls of the Normal Mode Analysis window -- the Fluctuations, Mode Vectors and
 * Correlations toggles and the two correlation thresholds -- stay available at the end of a refresh of the window.
 *
 * <p>WHY THIS EXISTS. {@code NMATopComponent.refresh} ended by switching the whole window off unless exactly ONE
 * structure was active. That is right with no structure, and it dates from when the window worked on one structure
 * at a time. The visualisation controls now act on every active structure, so with two structures active any refresh
 * -- ticking "Advanced" is one -- left the Fluctuations toggle switched off although it showed on, until the
 * structures were selected again and a change of the active modes switched the controls back on.</p>
 *
 * <p>Pure: a count and a flag in, a boolean out. Pinned by {@code VisualisationControlsScopeTest}.</p>
 */
final class VisualisationControlsScope {

    private VisualisationControlsScope() {
    }

    /**
     * @param activeStructureCount the number of structures active now
     * @param windowBusy           whether a computation holds the window; its completion hands the controls back, a
     *                             refresh in the middle of it must not
     * @return whether the visualisation controls take back the state their own conditions give them: at least one
     *         structure is active and the window is not busy
     */
    static boolean stayAvailable(int activeStructureCount, boolean windowBusy) {
        return activeStructureCount > 0 && !windowBusy;
    }
}
