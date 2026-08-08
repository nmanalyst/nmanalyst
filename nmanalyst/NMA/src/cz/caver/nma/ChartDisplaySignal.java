package cz.caver.nma;

/**
 * The rule deciding whether a finished chart draw ends the display progress
 * indicator, expressed as a pure function of four references.
 *
 * <p>WHY IT LIVES HERE RATHER THAN ON NMAController. The rule is the subtle part
 * of the display-indicator mechanism and is worth having under test, but loading
 * NMAController outside the running application drags in the platform: its static
 * initialiser builds a RequestProcessor and a Log, and the Log pulls
 * com.caversoft.log.LogController through MetaInfServicesLookup, which fails and
 * prints a seventeen-line stack trace into a PASSING test run. A green suite that
 * prints stack traces is how people learn to stop reading test output. This class
 * has no dependencies at all, so
 * {@code cz.caver.nma.ChartDisplaySignalDecisionTest} loads nothing but itself.</p>
 *
 * <p>WHAT THE RULE IS FOR. The indicator covers the stretch between "the
 * computation bar disappears" and "the new columns are on screen". It used to end
 * on the FIRST draw that completed after it started, and on the compute path that
 * draw is a repaint of the OUTGOING chart: the indicator starts at the entry to
 * {@code NMAController.createAndDisplaySNMVDataset} and the new dataset is not
 * built until many seconds later. Measured at mode range 327, 20,544 items, the
 * bar was up for 1966 ms of a 31 second wait, then died while the user carried on
 * waiting for 24 more seconds of dataset building. Keying on the identity of the
 * dataset actually handed to the plot is what fixed it: measured again on the same
 * chart, 30170 ms of bar over a 30 second wait.</p>
 *
 * @author pierreb
 */
final class ChartDisplaySignal {

    /**
     * What a finished draw means for the display indicator. See
     * {@link #judgeFinishedDraw}.
     */
    enum DrawFinishedVerdict {
        /** No indicator is showing; the signal is a no-op. */
        NO_DISPLAY_IN_FLIGHT,
        /**
         * The indicator is up but nothing has been handed to the plot yet, so this
         * is a repaint of the OUTGOING chart. THE CASE THE WHOLE MECHANISM EXISTS
         * FOR: ending here is what killed the bar 1966 ms into a 31 second wait.
         */
        AWAITING_HANDOFF,
        /** The draw the indicator was waiting for. End it. */
        AWAITED_DRAW_DONE,
        /** The awaited dataset was replaced before it drew, so its draw is never coming. End it. */
        AWAITED_SUPERSEDED,
        /** Some other draw while the awaited one is still current and still pending. Ignore. */
        UNRELATED_DRAW
    }

    /**
     * The completion rule. Deliberately takes {@code Object}: the rule is about
     * reference identity and nothing else.
     *
     * @param displayInFlight whether an indicator is currently showing
     * @param awaited the dataset whose draw ends the indicator, or null before the handoff
     * @param drawn the dataset the finished draw rendered, or null
     * @param current the dataset now installed on the SNMV chart, or null
     * @return what the caller should do
     */
    static DrawFinishedVerdict judgeFinishedDraw(boolean displayInFlight, Object awaited,
            Object drawn, Object current) {
        if (!displayInFlight) {
            return DrawFinishedVerdict.NO_DISPLAY_IN_FLIGHT;
        }
        if (awaited == null) {
            return DrawFinishedVerdict.AWAITING_HANDOFF;
        }
        if (drawn == awaited) {
            return DrawFinishedVerdict.AWAITED_DRAW_DONE;
        }
        if (current != awaited) {
            return DrawFinishedVerdict.AWAITED_SUPERSEDED;
        }
        return DrawFinishedVerdict.UNRELATED_DRAW;
    }

    private ChartDisplaySignal() {
    }
}
