package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.computation.CancellationToken;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.LongSupplier;
import org.junit.AfterClass;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * NMA's user-reason lines in a release's session log. A release's log settings (log.properties, with
 * log.cz.caver.nma=OFF as RELEASING.md requires) keep no line of NMA's own loggers; the lines that tell the user why
 * something was not done or not shown are logged under the name NMAnalyst, which those settings keep. With the
 * release's settings: a debug line, or a warning, of NMA's own logger does not reach the session log; every level of
 * NMAnalyst does; and each reason line the test reaches (the four helpers most of them go through) reaches it under
 * NMAnalyst.
 *
 * <p>The session log is the platform's own log controller, which reads log.properties and writes the session's log
 * file (in the test home); a test JVM has none (its constructor needs the NetBeans user folder, set here for it), so
 * every logger of a test JVM keeps every level. log.cz.caver.nma=OFF is set as a launch option would set it, since a
 * developer's copy of the file may say ALL. Loggers take their level when they are made, so the test's NMA controller
 * and its classes are made first, before the platform's log controller, as other tests make them; the release's
 * settings apply to the loggers the test makes after. Everything is put back after.</p>
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class ReasonLogReleaseTest {

    private static final String NMANALYST = "[NMAnalyst]";
    private static final String KEY = "log.cz.caver.nma";

    /** The session log's lines, as the platform's log controller gives them to its listeners. */
    private static final List<String> SESSION = new CopyOnWriteArrayList<>();
    private static Object controllerBefore;
    private static String keyBefore;
    private static String userBefore;
    private static File sessionFile;
    private static NMAController nma;
    private static LongSupplier heapBefore;
    private static Runnable collectBefore;

    @BeforeClass
    public static void install() throws Exception {
        // the controller and its classes first, with no log controller installed, as other tests make them; the colour
        // controllers before it, with a colours folder (see StructureLockStepsTest)
        MockServices.setServices(Configuration.class, StructureController.class, TunnelController.class);
        File home = Files.createTempDirectory("nma-reason-log-test").toFile();
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        configuration.introduceParameter("CAVER_COLORS_DIR", new File(home, "colors").toString());
        StructureColorController.getDefault();
        TunnelColorController.getDefault();
        nma = new NMAController();
        Class.forName(CancellationToken.class.getName(), true, ReasonLogReleaseTest.class.getClassLoader());
        // then the release's settings: the platform's log controller, which reads log.properties
        userBefore = System.getProperty("netbeans.user");
        System.setProperty("netbeans.user", new File(home, "userdir").getPath());
        MockServices.setServices(Configuration.class, LogController.class, StructureController.class,
                TunnelController.class);
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
        LogController platform = Lookup.getDefault().lookup(LogController.class);
        assertNotNull("the platform's log controller did not install", platform);
        File[] files = new File(home, "log").listFiles((d, n) -> n.startsWith("log_"));
        sessionFile = files != null && files.length == 1 ? files[0] : null;
        String fileValue = platform.getLogProperties().getProperty(KEY);
        String nmanalystValue = platform.getLogProperties().getProperty("log.NMAnalyst");
        keyBefore = System.getProperty(KEY);
        System.setProperty(KEY, "OFF");
        record("release settings: log.properties says " + KEY + "=" + fileValue + ", log.NMAnalyst=" + nmanalystValue
                + "; the test runs with " + KEY + "=OFF");
        assertEquals("log.properties has no key for NMAnalyst: its level is the default, every level", null,
                nmanalystValue);
        // the session log: every line the loggers give the platform's log controller (it was looked up when the
        // first logger of the JVM was made, and none was there)
        platform.addLogListener((message, level) -> SESSION.add(message));
        Field logController = Log.class.getDeclaredField("logController");
        logController.setAccessible(true);
        controllerBefore = logController.get(null);
        logController.set(null, platform);
        heapBefore = CorrelationMemoryEstimate.availableHeap;
        collectBefore = CorrelationMemoryEstimate.collectGarbage;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        CorrelationMemoryEstimate.availableHeap = heapBefore;
        CorrelationMemoryEstimate.collectGarbage = collectBefore;
        if (keyBefore == null) {
            System.clearProperty(KEY);
        } else {
            System.setProperty(KEY, keyBefore);
        }
        if (userBefore == null) {
            System.clearProperty("netbeans.user");
        } else {
            System.setProperty("netbeans.user", userBefore);
        }
        Field logController = Log.class.getDeclaredField("logController");
        logController.setAccessible(true);
        logController.set(null, controllerBefore);
        MockServices.setServices();
    }

    @Test
    public void aNoLineOfNMAsOwnLoggersReachesTheSessionLog() {
        int before = SESSION.size();
        Log own = new Log(NMAController.class);
        own.debug("Sample debug line of NMA");
        own.info("Sample information line of NMA");
        own.warn("Sample warning of NMA");
        new Log("cz.caver.nma.gui.NMATopComponent").debug("Sample debug line of the window");
        List<String> reached = SESSION.subList(before, SESSION.size());
        record("NMA's own loggers with the release's settings: " + reached.size() + " of 4 lines reach the log");
        assertEquals("no line of NMA's own loggers, a debug line included: " + reached, 0, reached.size());
    }

    @Test
    public void bEveryLevelOfNMAnalystReachesTheSessionLog() {
        int before = SESSION.size();
        Log reasons = new Log("NMAnalyst");
        reasons.info("Sample information under NMAnalyst");
        reasons.warn("Sample warning under NMAnalyst");
        reasons.error("Sample error under NMAnalyst");
        List<String> reached = SESSION.subList(before, SESSION.size());
        record("NMAnalyst with the release's settings: " + reached.size() + " of 3 lines reach the log");
        assertEquals("information, warning and error under NMAnalyst: " + reached, 3, reached.size());
    }

    @Test
    public void cEachReasonLineReachesTheSessionLogUnderNMAnalyst() throws Exception {
        Structure s = new Structure();
        s.setId(35_000_000);
        s.setName("reason_t30");
        // a trajectory not shown on reopen
        call("notShownOnReopen", new Class<?>[]{Structure.class, String.class}, s, "its saved frames cannot be read");
        // its rebuild not shown
        call("rebuildNotShown", new Class<?>[]{Structure.class, String.class}, s, "its rebuild failed");
        // a computation stopped
        Constructor<CancellationToken> make = CancellationToken.class.getDeclaredConstructor(long.class,
                LongSupplier.class, String.class);
        make.setAccessible(true);
        CancellationToken token = make.newInstance(0L, (LongSupplier) () -> 0L, "sample");
        token.cancel("stopped by the user");
        call("logStopped", new Class<?>[]{String.class, Structure.class, CancellationToken.class}, "the trajectory",
                s, token);
        // a correlation matrix refused for memory
        CorrelationMemoryEstimate.availableHeap = () -> -1L;
        CorrelationMemoryEstimate.collectGarbage = () -> {
        };
        String refusal = nma.memoryRefusalForComputation(s, Collections.singletonList("A"));
        assertNotNull("the memory check refuses", refusal);

        String notShown = reached("Trajectory of reason_t30 not shown on reopen: its saved frames cannot be read");
        String rebuild = reached("Trajectory of reason_t30 not shown on reopen: its rebuild failed");
        String stopped = reached("Stopped the trajectory of reason_t30: stopped by the user");
        String memory = reached("The correlations of reason_t30");
        record("reason lines: not shown on reopen [" + notShown + "], rebuild not shown [" + rebuild + "], stopped ["
                + stopped + "], memory [" + memory + "]");
        assertTrue("not shown on reopen, under NMAnalyst: " + notShown, notShown.contains("[WARN]" + NMANALYST + ": "));
        assertTrue("rebuild not shown, under NMAnalyst: " + rebuild, rebuild.contains("[WARN]" + NMANALYST + ": "));
        assertTrue("stopped, under NMAnalyst: " + stopped, stopped.contains("[INFO]" + NMANALYST + ": "));
        assertTrue("memory refused, under NMAnalyst: " + memory, memory.contains("[WARN]" + NMANALYST + ": "));
        String file = sessionFile == null ? "" : new String(Files.readAllBytes(sessionFile.toPath()), "UTF-8");
        boolean inFile = file.contains("not shown on reopen: its saved frames") && file.contains("its rebuild failed")
                && file.contains("stopped by the user") && file.contains("The correlations of reason_t30");
        record("the session's log file (" + (sessionFile == null ? "none" : sessionFile.getName()) + ") holds the four: "
                + inFile);
        assertTrue("the session's log file holds the four reason lines", inFile);
    }

    private static void call(String name, Class<?>[] types, Object... args) throws Exception {
        Method method = NMAController.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        method.invoke(nma, args);
    }

    /** The session log's line holding the fragment, or "none". */
    private static String reached(String fragment) {
        for (String line : SESSION) {
            if (line.contains(fragment)) {
                return line.length() > 160 ? line.substring(0, 160) + "..." : line;
            }
        }
        return "none";
    }

    private static void record(String line) {
        System.out.println("REASONS|" + line);
    }
}
