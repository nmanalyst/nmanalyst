package cz.caver.nma.verify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import org.junit.Test;

/**
 * The tier runner's watchdog says how long the test JVM did not run: when one of its checks comes more than 30 s after
 * its time, it prints one line with the time and the seconds. A whole-process stop (a paused JVM, a machine short of
 * memory) then names its own length, where the watchdog's dump, written after it, cannot.
 * <p>
 * build-nma.sh compiles the runner (NMA/test/unit/runner/TierRunner.java, in the default package) with the tests, so
 * it is on this class's class path but can only be reached by reflection.
 */
public class WatchdogLateCheckTest {

    private static final long S = 1000000000L;
    /** The watchdog's step at the gate's 5 minutes: min(10 s, limit / 6000). */
    private static final long STEP_MS = 10000L;

    private static String line(long checked, long now, Date at) throws Exception {
        Method m = Class.forName("TierRunner$Watchdog").getDeclaredMethod("lateLine", long.class, long.class,
                long.class, Date.class);
        m.setAccessible(true);
        return (String) m.invoke(null, checked, now, STEP_MS, at);
    }

    @Test
    public void aCheckOnTimeOrAtMost30SecondsLatePrintsNothing() throws Exception {
        long t = 5000 * S;
        assertNull(line(t, t + 10 * S, new Date()));
        assertNull(line(t, t + 10 * S + S / 5, new Date()));
        assertNull("30 s late is not more than 30 s", line(t, t + 40 * S, new Date()));
    }

    @Test
    public void aCheckMoreThan30SecondsLateGivesTheTimeAndTheSeconds() throws Exception {
        long t = 5000 * S;
        Date at = new Date(1795000000000L);
        String l = line(t, t + 41 * S, at);
        assertEquals("Watchdog " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(at)
                + ": a check came 31 s after its time; the test JVM did not run for 31 to 41 s", l);
        assertFalse("one line", l.contains("\n"));
    }

    @Test
    public void aStopInsideASleepLiesInTheRangeGiven() throws Exception {
        // the JVM stopped 4.5 s into a 10 s sleep and ran again 330 s later: the check came 324.5 s after its time
        for (long t : new long[] {5000 * S, -7000 * S}) {
            String l = line(t, t + 4 * S + S / 2 + 330 * S, new Date());
            assertTrue(l, l.endsWith("the test JVM did not run for 324 to 335 s"));
        }
    }
}
