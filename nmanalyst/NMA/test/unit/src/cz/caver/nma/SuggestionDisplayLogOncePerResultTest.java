package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.caversoft.log.LogController;
import com.caversoft.log.SeverityLevel;
import com.caversoft.sites.Site;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * {@link NMAController#getReturnSortedMapByStruct} is an accessor. The chart code calls it once per column
 * comparison when it sorts the ~100 mode columns (NMADataset.getColumnKeys, comparator), so one chart render
 * makes about a thousand calls, and each one wrote a DEBUG line "Displaying suggestion results for tunnel: ...".
 * That was 70% to 93% of every log of 28 and 29 September (6702 of 9627, 15113 of 18292, 44448 of 47620 lines).
 * <p>
 * The line is kept, but written when the displayed result changes (another tunnel, or another computation
 * time), not on every call. Pure controller state: the log messages are captured, no widget is touched.
 */
public class SuggestionDisplayLogOncePerResultTest {

    private static final String MARK = "Displaying suggestion results for tunnel";

    /** Keeps every message instead of writing a file; built without its constructor (it needs the platform). */
    public static class CapturingLog extends LogController {

        public List<String> lines;

        @Override
        public void log(String source, SeverityLevel level, String msg) {
            lines.add(level + "|" + msg);
        }
    }

    private static NMAController controller;
    private static CapturingLog capture;
    private static Object previousLogController;
    private static Field logControllerField;
    private static sun.misc.Unsafe unsafe;

    @BeforeClass
    public static void installControllersAndCaptureLog() throws Exception {
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        unsafe = (sun.misc.Unsafe) uf.get(null);

        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-suggestion-log-test").toString());

        controller = new NMAController();

        // Log resolves its LogController once, statically, and drops messages when there is none (the platform
        // is absent here). Put a capturing one in, and take it out again afterwards.
        capture = (CapturingLog) unsafe.allocateInstance(CapturingLog.class);
        capture.lines = new ArrayList<>();
        logControllerField = Log.class.getDeclaredField("logController");
        logControllerField.setAccessible(true);
        previousLogController = logControllerField.get(null);
        logControllerField.set(null, capture);
    }

    @AfterClass
    public static void restoreLog() throws Exception {
        logControllerField.set(null, previousLogController);
    }

    @Before
    public void clearCapturedLines() {
        capture.lines.clear();
    }

    // ---- fixture: a structure with an active tunnel that has a stored suggestion result --------------------

    private static Tunnel tunnelOf(Structure structure, String name) throws Exception {
        Site site = (Site) unsafe.allocateInstance(Site.class);
        Field sf = Site.class.getDeclaredField("structure");
        sf.setAccessible(true);
        sf.set(site, structure);
        TunnelResult result = new TunnelResult();
        Field bf = TunnelResult.class.getDeclaredField("bindingSite");
        bf.setAccessible(true);
        bf.set(result, site);
        Tunnel tunnel = new Tunnel(1);
        tunnel.setName(name);
        tunnel.setTunnelResult(result);
        return tunnel;
    }

    @SuppressWarnings("unchecked")
    private static void showResult(Structure structure, Tunnel tunnel, long computedAt) throws Exception {
        SuggestionResult result = new SuggestionResult.Builder()
                .structure(structure)
                .tunnelInternalId(tunnel.getInternalId())
                .tunnelName(tunnel.getName())
                .rankedModes(new LinkedHashMap<>())
                .computationTimestamp(computedAt)
                .build();

        Field active = NMAController.class.getDeclaredField("activeTunnelByStruct");
        active.setAccessible(true);
        ((Map<Structure, Tunnel>) active.get(controller)).put(structure, tunnel);

        Field results = NMAController.class.getDeclaredField("suggestionResultsByStructAndTunnel");
        results.setAccessible(true);
        Map<Structure, Map<Integer, SuggestionResult>> byStruct
                = (Map<Structure, Map<Integer, SuggestionResult>>) results.get(controller);
        byStruct.computeIfAbsent(structure, k -> new ConcurrentHashMap<>()).put(tunnel.getInternalId(), result);
    }

    private static Structure structureWithId(int id) {
        Structure structure = new Structure();
        structure.setId(id);
        return structure;
    }

    private int displayLines() {
        int n = 0;
        for (String line : capture.lines) {
            if (line.contains(MARK)) {
                n++;
            }
        }
        return n;
    }

    // ---- the tests ----------------------------------------------------------------------------------------

    @Test
    public void aThousandCallsForTheSameResultWriteOneLine() throws Exception {
        Structure structure = structureWithId(9301);
        Tunnel tunnel = tunnelOf(structure, "tun_cl_025_1");
        showResult(structure, tunnel, 1_000L);

        for (int i = 0; i < 1000; i++) {
            controller.getReturnSortedMapByStruct(structure);
        }

        assertEquals("one render sorts ~100 columns, about a thousand calls; the line must not repeat for the same result",
                1, displayLines());
    }

    @Test
    public void theLineStillNamesTheTunnelAndTheAge() throws Exception {
        Structure structure = structureWithId(9302);
        Tunnel tunnel = tunnelOf(structure, "tun_cl_025_1");
        showResult(structure, tunnel, System.currentTimeMillis() - 5_000L);

        controller.getReturnSortedMapByStruct(structure);

        String line = null;
        for (String l : capture.lines) {
            if (l.contains(MARK)) {
                line = l;
            }
        }
        assertNotNull("the first call for a result must still be logged", line);
        assertTrue(line, line.startsWith("DEBUG|"));
        assertTrue(line, line.contains("tun_cl_025_1"));
        assertTrue(line, line.contains("(computed ") && line.contains("ms ago)"));
    }

    @Test
    public void anotherTunnelOrAnotherComputationIsLoggedAgain() throws Exception {
        Structure structure = structureWithId(9303);
        Tunnel first = tunnelOf(structure, "tun_cl_001_1");
        Tunnel second = tunnelOf(structure, "tun_cl_002_1");

        showResult(structure, first, 1_000L);
        controller.getReturnSortedMapByStruct(structure);
        controller.getReturnSortedMapByStruct(structure);
        assertEquals(1, displayLines());

        showResult(structure, second, 1_000L);          // the active tunnel changed
        controller.getReturnSortedMapByStruct(structure);
        controller.getReturnSortedMapByStruct(structure);
        assertEquals(2, displayLines());

        showResult(structure, second, 2_000L);          // the same tunnel was recomputed
        controller.getReturnSortedMapByStruct(structure);
        assertEquals(3, displayLines());
    }
}
