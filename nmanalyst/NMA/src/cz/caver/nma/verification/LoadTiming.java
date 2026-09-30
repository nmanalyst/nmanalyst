package cz.caver.nma.verification;

/**
 * When a workspace load's C-alpha base fill ran against the trajectory's store swap (round BZ apply 16). The load fills
 * the base (NMAController.getInitialPositionMapByStruct, right after its log line "Starting to load Single NMA file")
 * on one thread while, when the workspace carries a mode trajectory, applyTrajectoryDataBatchedOptimized replaces the
 * structure's position store on another ("Successfully applied trajectory data"); a fill still running at the swap
 * reads the atoms after it from the trajectory's frame 0. The times are those at which the session's log observer
 * received the two lines (it is called as the line is logged). Since 712e3a930 the loader also fills the base from the
 * loaded positions just before the swap, without a log line: a trajectory load without an SNMV file logs only the swap.
 */
final class LoadTiming {

    private LoadTiming() {
    }

    /**
     * @param fillStartMillis when the base fill started (the SNMV file's load), or null when the load logged none
     * @param swapMillis      when the store swap was logged, or null when the load restored no trajectory
     */
    static String describe(Long fillStartMillis, Long swapMillis) {
        if (fillStartMillis == null) {
            return swapMillis == null ? "no base fill logged at this load"
                    : "no SNMV file: the loader filled the base before the store swap, without a log line";
        }
        if (swapMillis == null) {
            return "no trajectory store swap at this load";
        }
        long d = swapMillis - fillStartMillis;
        return d >= 0 ? "base fill started " + d + " ms before the store swap"
                : "base fill started " + (-d) + " ms after the store swap";
    }
}
