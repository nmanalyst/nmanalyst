package cz.caver.nma;

import com.caversoft.log.Log;

/**
 * The lines that tell the user why something was not done or not shown (T30): a trajectory not shown on reopen, a
 * computation stopped, a correlation matrix refused for memory or not saved, a snapshot not loaded, saved frames that
 * fail their check. They are logged under the name NMAnalyst, as the build line is (BuildInfo), not under cz.caver.nma,
 * whose log a release turns off (log.cz.caver.nma=OFF), so that a release's session log keeps them. Every other line
 * of NMA stays on NMA's own loggers.
 */
public final class ReasonLog {

    /** The loggers' name: log.properties has no key for it, so every level is kept, in a release too. */
    public static final String LOGGER = "NMAnalyst";
    private static final Log LOG = new Log(LOGGER);

    private ReasonLog() {
    }

    /** A reason given as information: a computation the user stopped. */
    public static void info(String reason) {
        LOG.info(reason);
    }

    /** A reason something was not done or not shown. */
    public static void warn(String reason) {
        LOG.warn(reason);
    }

    /** A reason given as an error: data that failed its check. */
    public static void error(String reason) {
        LOG.error(reason);
    }
}
