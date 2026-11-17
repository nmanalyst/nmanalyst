package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.util.MemoryMonitor;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.event.ChangeListener;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;

/**
 * The chart cache removes no chart when the heap reads over its mark at a put: it says so instead, in one WARN log line
 * and one status line, once, and again only after the heap has read under the mark. The heap reading is the test's
 * (the cache's memory monitor replaced by one that returns it). On outp, two tunnels each get an SNMV and a CNMV chart
 * (four charts: the former prune returned while the cache held two entries or fewer), a save, a reopen. Lines start
 * with "LOWMEM|".
 */
public class ChartCacheKeepsChartsTest {

    private static final Pattern LINE = Pattern.compile("Memory is low \\((\\d+) of (\\d+) MB in use\\)\\. No chart was"
            + " removed\\. Save the workspace and restart NMAnalyst to free memory\\.");
    private static final float OVER = 0.80f;
    private static final float UNDER = 0.50f;

    static volatile float reading = UNDER;
    private static NMAController nma;
    private static TunnelController tunnels;
    private static Object cacheManager;
    private static Object monitorBefore;
    private static final List<String> statusLines = new CopyOnWriteArrayList<>();
    private static final ChangeListener STATUS = e -> statusLines.add(String.valueOf(StatusDisplayer.getDefault().getStatusText()));

    /** The test's heap reading in place of the JVM's; the mark is the application's (0.75). */
    static final class SetReading extends MemoryMonitor {

        SetReading() {
            super(0.75f);
        }

        @Override
        public float getCurrentMemoryUsage() {
            return reading;
        }
    }

    static Field monitorField() throws Exception {
        Field f = cacheManager.getClass().getDeclaredField("memoryMonitor");
        f.setAccessible(true);
        return f;
    }

    @BeforeClass
    public static void install() throws Exception {
        TunnelSetsSharingCaverIdTest.install();
        nma = NetworkFixture.nma;
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
        cacheManager = TunnelSetsSharingCaverIdTest.field(nma, "chartCacheManager");
        monitorBefore = monitorField().get(cacheManager);
        monitorField().set(cacheManager, new SetReading());
        StatusDisplayer.getDefault().addChangeListener(STATUS);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        StatusDisplayer.getDefault().removeChangeListener(STATUS);
        if (cacheManager != null) {
            monitorField().set(cacheManager, monitorBefore);
            // the low-memory line's state as the test found it: not said (the test's readings set it)
            Field said = cacheManager.getClass().getDeclaredField("memoryLowSaid");
            said.setAccessible(true);
            said.set(cacheManager, false);
        }
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        TunnelSetsSharingCaverIdTest.forgetTheTunnels();
        tunnels.clearActiveTunnels();
        RoundTrip.clearSession();
        TunnelSetsSharingCaverIdTest.uninstall();
    }

    static void snmv(Structure s, NMAResult result, Tunnel t, float amplitude) throws Exception {
        nma.setActiveTunnel(t, true);
        nma.setAmplitude2SliderValue(amplitude);
        nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        nma.testModeExploration(s, false);
        ChartStopTest.settle(nma.computeLocalSpheresChart(result, t, false, false, false, false, false));
    }

    static void cnmv(Structure s, NMAResult result, Tunnel t) throws Exception {
        nma.setActiveTunnel(t, true);
        nma.setCnmvChartAmplitude(ChartStopTest.CNMV_AMPLITUDE);
        nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        nma.testModeExploration(s, true);
        ChartStopTest.settle(nma.computeCompositionChart_2(result, t));
    }

    /** The low-memory lines in the application's log since the index, and the status lines that are one. */
    static List<String> warned(int from) {
        List<String> out = new ArrayList<>();
        for (String l : new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()))) {
            if (l.contains("Memory is low")) {
                out.add(l);
            }
        }
        return out;
    }

    static int statusSaid() {
        int n = 0;
        for (String l : statusLines) {
            n += l.contains("Memory is low") ? 1 : 0;
        }
        return n;
    }

    /** The chart lines of one kind present before and missing after ("<kind> chart of id .. not back"). */
    static List<String> missing(String kind, List<String> before, List<String> after) {
        List<String> out = new ArrayList<>();
        for (String b : before) {
            String tunnelPart = b.substring(b.indexOf(" id "), b.indexOf(" -> "));
            String values = b.substring(b.indexOf(" -> "));
            boolean found = false;
            for (String a : after) {
                found |= a.contains(tunnelPart) && a.endsWith(values);
            }
            if (!found) {
                out.add(kind + " chart of" + tunnelPart + " not back");
            }
        }
        return out;
    }

    @Test
    public void overTheMarkNoChartLeavesAndTheUserIsToldOnce() throws Exception {
        List<String> faults = new ArrayList<>();
        int from = RoundTrip.log.lines.size();
        statusLines.clear();
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "outp");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        NMAResult result = NetworkFixture.modes(s);
        nma.getInitialPositionMapByStruct(s, 0);
        RoundTrip.structures.setActiveStructure(s);
        nma.addModeInActiveCombinationOrCreate(s, TunnelSetsSharingCaverIdTest.six(result));
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel one = AllStructureTunnelsTrajectoryTest.tunnelOf(60, "tun_cl_025_1", study);
        Tunnel two = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", new ArrayList<>(study.subList(0, 20)));
        TunnelResult set = AllStructureTunnelsTrajectoryTest.setOf(s, 1, one, two);
        set.setName("SET#1");
        tunnels.addTunnelResult(s, set);
        tunnels.addActiveTunnelResult(set);

        // the first put under the mark (whatever an earlier class left), then over it for the three others; each tunnel's
        // SNMV chart then its CNMV chart, as the application computes them
        reading = UNDER;
        snmv(s, result, one, ChartStopTest.SNMV_AMPLITUDE);
        reading = OVER;
        cnmv(s, result, one);
        snmv(s, result, two, ChartStopTest.SNMV_AMPLITUDE);
        cnmv(s, result, two);
        tunnels.addActiveTunnel(two);
        List<String> snmvBefore = TunnelSetsSharingCaverIdTest.charts(s, false);
        List<String> cnmvBefore = TunnelSetsSharingCaverIdTest.charts(s, true);
        List<String> first = warned(from);
        int statusFirst = statusSaid();
        System.out.println("LOWMEM|over the mark: SNMV in the cache " + snmvBefore.size() + " " + snmvBefore);
        System.out.println("LOWMEM|over the mark: CNMV in the cache " + cnmvBefore.size() + " " + cnmvBefore);
        System.out.println("LOWMEM|over the mark: low-memory log lines " + first + "; status lines " + statusFirst);
        if (snmvBefore.size() != 2 || cnmvBefore.size() != 2) {
            faults.add("charts left the cache at a put: SNMV " + snmvBefore.size() + " of 2, CNMV " + cnmvBefore.size() + " of 2");
        }
        if (first.size() != 1 || !first.get(0).startsWith("WARN|") || statusFirst != 1) {
            faults.add("over the mark, not one WARN line and one status line: log " + first + ", status " + statusFirst);
        } else {
            Matcher m = LINE.matcher(first.get(0).substring("WARN|".length()));
            long max = java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getMax() >> 20;
            if (!m.matches() || Long.parseLong(m.group(2)) != max || Long.parseLong(m.group(1)) != Math.round(OVER * max)) {
                faults.add("the line is not as written in the brief, or not " + Math.round(OVER * max) + " of " + max + ": " + first.get(0));
            }
        }

        // under the mark at a put, then over it again: the line once more (new SNMV charts at another amplitude, each a
        // put: a chart already cached is not put again)
        reading = UNDER;
        snmv(s, result, one, 2f);
        reading = OVER;
        snmv(s, result, two, 2f);
        List<String> second = warned(from);
        System.out.println("LOWMEM|under then over again: low-memory log lines " + second.size() + "; status lines " + statusSaid());
        if (second.size() != 2 || statusSaid() != 2) {
            faults.add("under then over again, not the line once more: log " + second.size() + ", status " + statusSaid());
        }
        // the first amplitude shown again for each tunnel (the cached charts, no put): the save writes each tunnel's
        // current charts, the first four; the two new ones stay in the cache with them
        snmv(s, result, one, ChartStopTest.SNMV_AMPLITUDE);
        snmv(s, result, two, ChartStopTest.SNMV_AMPLITUDE);
        List<String> snmvAll = TunnelSetsSharingCaverIdTest.charts(s, false);
        List<String> cnmvAll = TunnelSetsSharingCaverIdTest.charts(s, true);
        System.out.println("LOWMEM|before the save: SNMV " + snmvAll.size() + " " + snmvAll + "; CNMV " + cnmvAll.size() + " " + cnmvAll);
        if (snmvAll.size() != 4 || cnmvAll.size() != 2 || !snmvAll.containsAll(snmvBefore) || !cnmvAll.containsAll(cnmvBefore)) {
            faults.add("charts left the cache at the new puts: SNMV " + snmvAll.size() + " of 4, CNMV " + cnmvAll.size() + " of 2");
        }

        File cws = new File(RoundTrip.folder("lowmem"), "lowmem.cws");
        int atSave = RoundTrip.log.lines.size();
        boolean saved = TunnelSetsSharingCaverIdTest.withMembers(() -> RoundTrip.workspace.save(cws, true, true));
        List<String> saveLines = TunnelSetsSharingCaverIdTest.linesSince(atSave, "Saving SingleNMAChart for tunnel",
                "Saving CombineNMAChart for tunnel");
        System.out.println("LOWMEM|saved " + saved + "; chart save lines " + saveLines.size() + " " + saveLines);
        if (!saved || saveLines.size() != 4) {
            faults.add("not every chart in the file: saved " + saved + ", chart save lines " + saveLines.size() + " of 4");
        }

        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        TunnelSetsSharingCaverIdTest.forgetTheTunnels();
        tunnels.clearActiveTunnels();
        RoundTrip.clearSession();
        int nmaLoaded = TunnelSetsSharingCaverIdTest.lines("(NMA load part) completed successfully");
        boolean loaded = TunnelSetsSharingCaverIdTest.withMembers(() -> {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        });
        long end = System.currentTimeMillis() + 240_000;
        while (System.currentTimeMillis() < end
                && TunnelSetsSharingCaverIdTest.lines("(NMA load part) completed successfully") < nmaLoaded + 1) {
            Thread.sleep(50);
        }
        ChartStopTest.waitForCharts();
        Thread.sleep(2000);
        ChartStopTest.waitForCharts();
        Structure r = RoundTrip.structure("outp");
        List<String> snmvAfter = r == null ? new ArrayList<>() : TunnelSetsSharingCaverIdTest.charts(r, false);
        List<String> cnmvAfter = r == null ? new ArrayList<>() : TunnelSetsSharingCaverIdTest.charts(r, true);
        List<String> notBack = missing("SNMV", snmvBefore, snmvAfter);
        notBack.addAll(missing("CNMV", cnmvBefore, cnmvAfter));
        List<String> afterReopen = warned(from);
        System.out.println("LOWMEM|after the reopen: SNMV " + snmvAfter + "; CNMV " + cnmvAfter);
        System.out.println("LOWMEM|reopened " + loaded + " (structure back " + (r != null) + "); SNMV back " + snmvAfter.size()
                + ", CNMV back " + cnmvAfter.size() + "; not back " + notBack);
        System.out.println("LOWMEM|after the reopen (heap still over the mark): low-memory log lines " + afterReopen.size()
                + "; status lines " + statusSaid());
        if (!loaded || r == null || snmvAfter.size() != 2 || cnmvAfter.size() != 2 || !notBack.isEmpty()) {
            faults.add("not every chart back after the reopen: reopened " + loaded + ", SNMV " + snmvAfter.size() + ", CNMV "
                    + cnmvAfter.size() + ", " + notBack);
        }
        if (afterReopen.size() != 2 || statusSaid() != 2) {
            faults.add("the reopen's puts over the mark wrote the line again: log " + afterReopen.size() + ", status " + statusSaid());
        }
        System.out.println("LOWMEM|faults " + faults.size() + " " + faults);
        assertEquals("faults: " + faults, 0, faults.size());
    }
}
